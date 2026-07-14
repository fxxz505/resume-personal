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
 * 用户实体
 * <p>
 * 对应数据库 users 表，存储用户基本信息。
 * email 与 phone 字段在业务层使用 AES 加密后存储；
 * password 字段使用 BCrypt + Pepper 哈希存储。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "users")
public class User {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 36位UUID，全局唯一标识 */
    @Column(unique = true, length = 36)
    private String uuid;

    /** 用户名 */
    @Column(length = 100, nullable = false)
    private String username;

    /** 邮箱（AES加密存储） */
    @Column(length = 255, unique = true)
    private String email;

    /** 邮箱哈希（HMAC-SHA256，用于等值查询索引） */
    @Column(name = "email_hash", length = 64, unique = true)
    private String emailHash;

    /** 手机号（AES加密存储，加密后约52字符） */
    @Column(length = 255, unique = true)
    private String phone;

    /** 手机号哈希（HMAC-SHA256，用于等值查询索引） */
    @Column(name = "phone_hash", length = 64)
    private String phoneHash;

    /** 密码哈希（BCrypt + Pepper） */
    @Column(length = 255, name = "password_hash")
    private String password;

    /** 头像URL */
    @Column(length = 500)
    private String avatarUrl;

    /** 个人版角色。 */
    @Column(length = 30)
    private String role = "ROLE_PERSONAL_USER";

    /** 固定为个人版。 */
    @Column(length = 20)
    private String edition = "personal";

    /** 状态：active / disabled / locked */
    @Column(length = 20)
    private String status = "active";

    /** 最后登录时间 */
    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    /** 最后登录IP */
    @Column(length = 45, name = "last_login_ip")
    private String lastLoginIp;

    /** 创建时间 */
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /** 更新时间 */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
