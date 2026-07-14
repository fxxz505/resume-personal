package com.resumepro.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AES 加密服务单元测试
 * <p>
 * 验证 AES-256-GCM 加解密的正确性、一致性和哈希函数的确定性。
 *
 * @author ResumePro Team
 */
@DisplayName("AES 加密服务测试")
class AesEncryptionServiceTest {

    private AesEncryptionService service;

    @BeforeEach
    void setUp() {
        service = new AesEncryptionService();
        // 注入测试密钥（Base64 编码）
        ReflectionTestUtils.setField(service, "aesKey", "dGVzdC1hZXMta2V5LWZvci11bml0LWFuZC1pbnRlZ3JhdGlvbi10ZXN0cw==");
    }

    @Test
    @DisplayName("加密后解密应还原原文")
    void encryptThenDecrypt_shouldReturnOriginal() {
        String plaintext = "demo@resumepro.com";
        String encrypted = service.encrypt(plaintext);
        String decrypted = service.decrypt(encrypted);

        assertEquals(plaintext, decrypted, "解密后应与原文一致");
    }

    @Test
    @DisplayName("相同明文每次加密结果不同（随机 IV）")
    void encrypt_samePlaintext_shouldProduceDifferentCiphertext() {
        String plaintext = "13800138000";
        String enc1 = service.encrypt(plaintext);
        String enc2 = service.encrypt(plaintext);

        assertNotEquals(enc1, enc2, "AES-GCM 使用随机 IV，相同明文加密结果应不同");
    }

    @Test
    @DisplayName("支持中文加密")
    void encrypt_chineseText_shouldDecryptCorrectly() {
        String plaintext = "张三的邮箱是 zhangsan@example.com";
        String encrypted = service.encrypt(plaintext);
        String decrypted = service.decrypt(encrypted);

        assertEquals(plaintext, decrypted, "中文内容加解密应正确");
    }

    @Test
    @DisplayName("哈希函数应具有确定性（相同输入相同输出）")
    void hash_sameInput_shouldReturnSameHash() {
        String input = "demo@resumepro.com";
        String hash1 = service.hash(input);
        String hash2 = service.hash(input);

        assertEquals(hash1, hash2, "相同输入的哈希值应相同（确定性）");
    }

    @Test
    @DisplayName("不同输入的哈希值应不同")
    void hash_differentInput_shouldReturnDifferentHash() {
        String hash1 = service.hash("demo@resumepro.com");
        String hash2 = service.hash("personal@resumepro.com");

        assertNotEquals(hash1, hash2, "不同输入的哈希值应不同");
    }

    @Test
    @DisplayName("哈希值长度应为 64 字符（HMAC-SHA256 十六进制）")
    void hash_shouldReturn64CharHex() {
        String hash = service.hash("test");
        assertEquals(64, hash.length(), "HMAC-SHA256 十六进制编码应为 64 字符");
        assertTrue(hash.matches("[0-9a-f]{64}"), "应为十六进制字符串");
    }
}
