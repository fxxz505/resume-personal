package com.resumepro.dto;

import lombok.Data;

/**
 * 简历相关 DTO
 * <p>
 * 包含简历创建、更新、上传响应等数据传输对象。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public class ResumeDTO {

    /**
     * 创建简历请求
     */
    @Data
    public static class CreateRequest {
        /** 简历标题 */
        private String title;
        /** 目标职位 */
        private String targetPosition;
        /** 目标行业 */
        private String targetIndustry;
        /** 简历结构化内容（JSON 字符串） */
        private String content;
    }

    /**
     * 更新简历请求
     */
    @Data
    public static class UpdateRequest {
        /** 简历标题 */
        private String title;
        /** 简历结构化内容（JSON 字符串） */
        private String content;
        /** 目标职位 */
        private String targetPosition;
        /** 目标行业 */
        private String targetIndustry;
        /** 综合评分 */
        private Integer overallScore;
    }

    /**
     * 上传简历响应
     */
    @Data
    public static class UploadResponse {
        /** 简历ID */
        private Long id;
        /** 简历 UUID */
        private String uuid;
        /** 简历标题 */
        private String title;
        /** 提示信息 */
        private String message;
    }
}
