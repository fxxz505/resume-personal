package com.resumepro.dto;

import lombok.Data;

/**
 * API 密钥相关 DTO
 * <p>
 * 包含 API 密钥添加请求和测试结果数据传输对象。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public class ApiKeyDTO {

    /** Safe API key metadata. Encrypted material must never leave the server. */
    @Data
    public static class KeyResponse {
        private Long id;
        private String provider;
        private String keyFingerprint;
        private Boolean isDefault;
        private String status;
        private java.time.LocalDateTime lastUsedAt;
        private java.time.LocalDateTime createdAt;
    }

    /**
     * 添加 API 密钥请求
     */
    @Data
    public static class AddRequest {
        /** 模型提供商：openai / anthropic / qwen / custom */
        private String provider;
        /** API 密钥（明文，由前端传入） */
        private String key;
    }

    /**
     * API 密钥测试结果
     */
    @Data
    public static class TestResult {
        /** 是否成功 */
        private Boolean success;
        private Boolean valid;
        /** 提示信息 */
        private String message;
        /** 真实探测延迟 */
        private Long latency;
    }
}
