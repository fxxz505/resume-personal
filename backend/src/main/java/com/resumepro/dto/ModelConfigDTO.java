package com.resumepro.dto;

import lombok.Data;

/**
 * 模型配置相关 DTO
 * <p>
 * 包含模型配置更新请求和测试结果数据传输对象。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public class ModelConfigDTO {

    /**
     * 模型配置更新请求
     */
    @Data
    public static class UpdateRequest {
        /** 模型提供商：openai / anthropic / qwen / custom */
        private String provider;
        /** 模型名称 */
        private String modelName;
        /** 兜底模型名称 */
        private String fallbackModel;
        /** 温度参数 */
        private Double temperature;
        /** 最大 token 数 */
        private Integer maxTokens;
        /** top_p 参数 */
        private Double topP;
        /** 频率惩罚 */
        private Double frequencyPenalty;
        /** 是否流式输出 */
        private Boolean streamOutput;
        /** 是否启用上下文记忆 */
        private Boolean contextMemory;
        /** 记忆轮数 */
        private Integer memoryRounds;
        /** 是否自动重试 */
        private Boolean autoRetry;
        /** 重试次数 */
        private Integer retryCount;
        /** 系统提示词 */
        private String systemPrompt;
        /** 自定义接口地址 */
        private String customEndpoint;
    }

    /** Safe configuration payload for browser use. It intentionally has no API key field. */
    @Data
    public static class ConfigResponse {
        private String provider;
        private String modelName;
        private String fallbackModel;
        private Double temperature;
        private Integer maxTokens;
        private Double topP;
        private Double frequencyPenalty;
        private Boolean streamOutput;
        private Boolean contextMemory;
        private Integer memoryRounds;
        private Boolean autoRetry;
        private Integer retryCount;
        private String systemPrompt;
        private String customEndpoint;
        private boolean hasApiKey;
    }

    /**
     * 模型配置测试结果
     */
    @Data
    public static class TestResult {
        /** 是否成功 */
        private Boolean success;
        /** 提示信息 */
        private String message;
        /** 响应延迟（毫秒） */
        private Long latency;
    }
}
