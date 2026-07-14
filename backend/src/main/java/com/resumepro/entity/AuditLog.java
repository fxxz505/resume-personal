package com.resumepro.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 审计日志实体
 * <p>
 * 对应数据库 audit_logs 表，记录用户关键操作日志，用于安全审计与问题排查。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 用户ID */
    @Column(name = "user_id")
    private Long userId;

    /** 用户名 */
    @Column(length = 100)
    private String username;

    /** 操作名称 */
    @Column(length = 100, nullable = false)
    private String operation;

    /** 调用方法 */
    @Column(length = 200)
    private String method;

    /** 方法参数 */
    @Column(columnDefinition = "TEXT")
    private String args;

    /** 操作结果：SUCCESS / FAIL */
    @Column(length = 20)
    private String result;

    /** 操作IP */
    @Column(length = 45)
    private String ip;

    /** User-Agent */
    @Column(length = 500, name = "user_agent")
    private String userAgent;

    /** 耗时（毫秒） */
    @Column(name = "cost_time")
    private Long costTime;

    /** 创建时间 */
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
