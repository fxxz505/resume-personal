package com.resumepro.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * API 密钥实体
 * <p>
 * 对应数据库 api_keys 表，存储用户配置的第三方模型 API 密钥。
 * encryptedKey 字段使用 AES 加密存储，keyFingerprint 用于掩码展示。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "api_keys")
public class ApiKey {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 用户ID */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 模型提供商：openai / anthropic / qwen / custom */
    @Column(length = 50, nullable = false)
    private String provider;

    /** AES 加密后的 API 密钥 */
    @Column(length = 1000, nullable = false, name = "encrypted_key")
    private String encryptedKey;

    /** 密钥指纹（掩码展示） */
    @Column(length = 50, nullable = false, name = "key_fingerprint")
    private String keyFingerprint;

    /** 是否为默认密钥 */
    @Column(name = "is_default")
    private Boolean isDefault = false;

    /** 最后使用时间 */
    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    /** 余额估算 */
    @Column(name = "balance_estimate")
    private Double balanceEstimate;

    /** 状态：active / revoked */
    @Column(length = 20)
    private String status = "active";

    /** 创建时间 */
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /** 更新时间 */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
