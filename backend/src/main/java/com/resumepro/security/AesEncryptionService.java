package com.resumepro.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-256-GCM 加密服务
 * <p>
 * 提供对称加解密能力，用于敏感数据（如 API Key）的加密存储。
 * 采用 GCM 模式，同时保证机密性（Confidentiality）和完整性（Integrity）。
 * <ul>
 *     <li>算法：AES/GCM/NoPadding</li>
 *     <li>密钥长度：256 位（32 字节）</li>
 *     <li>IV 长度：12 字节（96 位）</li>
 *     <li>认证标签长度：128 位</li>
 * </ul>
 * <p>
 * 密文格式：Base64(IV + Ciphertext + AuthTag)
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
public class AesEncryptionService {

    /** GCM 认证标签长度（位） */
    private static final int GCM_TAG_LENGTH = 128;

    /** GCM IV 长度（字节） */
    private static final int GCM_IV_LENGTH = 12;

    /** 加密算法 */
    private static final String ALGORITHM = "AES";

    /** 转换模式 */
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";

    /** AES 密钥（Base64 编码的 32 字节） */
    @Value("${app.security.aes-key}")
    private String aesKey;

    /** 安全随机数生成器 */
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 获取 AES 密钥规范
     * <p>
     * 使用 SHA-256 派生固定 32 字节密钥，确保兼容任意长度的输入密钥。
     *
     * @return SecretKeySpec
     */
    private SecretKeySpec getKeySpec() {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(aesKey);
            // 使用 SHA-256 派生 32 字节密钥，确保 AES-256 兼容性
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] hashedKey = sha256.digest(keyBytes);
            return new SecretKeySpec(hashedKey, ALGORITHM);
        } catch (Exception e) {
            throw new RuntimeException("AES 密钥初始化失败", e);
        }
    }

    /**
     * 加密明文
     * <p>
     * 每次加密生成随机 IV，密文格式为 Base64(IV + Ciphertext + AuthTag)。
     *
     * @param plaintext 明文
     * @return Base64 编码的密文（含 IV 和 AuthTag）
     */
    public String encrypt(String plaintext) {
        try {
            // 生成随机 IV
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);

            // 初始化加密器
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, getKeySpec(), parameterSpec);

            // 加密（GCM 模式下 doFinal 输出已包含 AuthTag）
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            // 拼接 IV + Ciphertext + AuthTag
            ByteBuffer byteBuffer = ByteBuffer.allocate(iv.length + ciphertext.length);
            byteBuffer.put(iv);
            byteBuffer.put(ciphertext);

            return Base64.getEncoder().encodeToString(byteBuffer.array());
        } catch (Exception e) {
            log.error("AES 加密失败", e);
            throw new RuntimeException("AES 加密失败", e);
        }
    }

    /**
     * 解密密文
     *
     * @param encrypted Base64 编码的密文（含 IV 和 AuthTag）
     * @return 明文
     */
    public String decrypt(String encrypted) {
        try {
            byte[] decoded = Base64.getDecoder().decode(encrypted);

            // 提取 IV（前 12 字节）
            byte[] iv = new byte[GCM_IV_LENGTH];
            System.arraycopy(decoded, 0, iv, 0, GCM_IV_LENGTH);

            // 提取密文 + AuthTag（剩余字节）
            byte[] ciphertext = new byte[decoded.length - GCM_IV_LENGTH];
            System.arraycopy(decoded, GCM_IV_LENGTH, ciphertext, 0, ciphertext.length);

            // 初始化解密器
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, getKeySpec(), parameterSpec);

            // 解密
            byte[] plaintext = cipher.doFinal(ciphertext);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("AES 解密失败", e);
            throw new RuntimeException("AES 解密失败", e);
        }
    }

    /**
     * 计算确定性哈希（HMAC-SHA256）
     * <p>
     * 用于可搜索字段（email、phone）的等值查询索引。
     * AES-GCM 使用随机 IV，相同明文每次加密结果不同，无法直接用于数据库等值查询。
     * 因此额外存储 HMAC-SHA256 哈希值作为查找索引，密文仍用于展示。
     *
     * @param plaintext 明文
     * @return 十六进制编码的 HMAC-SHA256 哈希（64 字符）
     */
    public String hash(String plaintext) {
        try {
            SecretKeySpec keySpec = getKeySpec();
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(keySpec);
            byte[] hashBytes = mac.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            // 转为十六进制字符串
            StringBuilder sb = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("HMAC 哈希计算失败", e);
            throw new RuntimeException("HMAC 哈希计算失败", e);
        }
    }
}
