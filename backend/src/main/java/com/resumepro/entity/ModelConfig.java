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
 * 个人版模型配置实体
 * <p>
 * 对应数据库 personal_model_configs 表，存储个人版用户的 LLM 模型调用配置。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "personal_model_configs")
public class ModelConfig {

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

    /** 模型名称 */
    @Column(length = 100, nullable = false, name = "model_name")
    private String modelName;

    /** 兜底模型名称 */
    @Column(length = 100, name = "fallback_model")
    private String fallbackModel;

    /** 温度参数 */
    @Column
    private Double temperature = 0.30;

    /** 最大 token 数 */
    @Column(name = "max_tokens")
    private Integer maxTokens = 2000;

    /** top_p 参数 */
    @Column(name = "top_p")
    private Double topP = 0.90;

    /** 频率惩罚 */
    @Column(name = "frequency_penalty")
    private Double frequencyPenalty = 0.00;

    /** 是否流式输出 */
    @Column(name = "stream_output")
    private Boolean streamOutput = true;

    /** 是否启用上下文记忆 */
    @Column(name = "context_memory")
    private Boolean contextMemory = true;

    /** 记忆轮数 */
    @Column(name = "memory_rounds")
    private Integer memoryRounds = 3;

    /** 是否自动重试 */
    @Column(name = "auto_retry")
    private Boolean autoRetry = true;

    /** 重试次数 */
    @Column(name = "retry_count")
    private Integer retryCount = 2;

    /** 系统提示词 */
    @Column(columnDefinition = "TEXT", name = "system_prompt")
    private String systemPrompt;

    /** 自定义接口地址 */
    @Column(length = 500, name = "custom_endpoint")
    private String customEndpoint;

    /** 是否启用 */
    @Column(name = "is_active")
    private Boolean isActive = true;

    /** 创建时间 */
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /** 更新时间 */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
