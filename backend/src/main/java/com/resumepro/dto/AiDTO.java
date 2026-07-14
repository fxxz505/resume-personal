package com.resumepro.dto;

import lombok.Data;

/**
 * AI 相关 DTO
 * <p>
 * 包含 AI 分析、建议应用、重写等数据传输对象。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public class AiDTO {

    /**
     * AI 分析请求
     */
    @Data
    public static class AnalyzeRequest {
        /** 简历ID */
        private Long resumeId;
    }

    /**
     * 应用 AI 建议请求
     */
    @Data
    public static class SuggestionRequest {
        /** 建议ID */
        private String suggestionId;
        /** 简历ID */
        private Long resumeId;
        /** 允许修改的简历字段路径 */
        private String section;
        /** 用户确认后要写入的建议文本 */
        private String suggested;
    }

    /**
     * AI 重写请求
     */
    @Data
    public static class RewriteRequest {
        /** 简历ID */
        private Long resumeId;
        /** 段落名称 */
        private String section;
        /** 段落内容 */
        private String content;
        /** 重写指令 */
        private String instruction;
    }

    /**
     * AI 处理结果
     */
    @Data
    public static class AiResult {
        /** 原始内容 */
        private String original;
        /** 重写后内容 */
        private String rewritten;
        /** 消耗的 Token 数 */
        private Integer tokensUsed;
        /** 使用的模型名称 */
        private String modelUsed;
    }
}
