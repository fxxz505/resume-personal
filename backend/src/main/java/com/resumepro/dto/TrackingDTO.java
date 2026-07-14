package com.resumepro.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 投递追踪相关 DTO
 * <p>
 * 包含投递记录创建、更新、仪表盘统计等数据传输对象。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public class TrackingDTO {

    /**
     * 创建投递记录请求
     */
    @Data
    public static class CreateRequest {
        /** 公司名称 */
        private String company;
        /** 职位名称 */
        private String position;
        /** 职位类别 */
        private String category;
        /** 工作地点 */
        private String location;
        /** 薪资范围 */
        private String salaryRange;
        /** 投递渠道 */
        private String channel;
        /** 职位链接 */
        private String jobUrl;
        /** 职位描述 */
        private String jobDescription;
        /** 关联简历ID */
        private Long resumeId;
    }

    /**
     * 更新投递记录请求
     */
    @Data
    public static class UpdateRequest {
        /** 当前状态 */
        private String currentStatus;
        /** 备注 */
        private String notes;
        /** 面试时间 */
        private LocalDateTime interviewDate;
        /** 联系人姓名 */
        private String contactName;
        /** 联系方式 */
        private String contactInfo;
    }

    @Data
    public static class ReminderRequest {
        private String title;
        private String note;
        private LocalDateTime remindAt;
        private String status;
    }

    /**
     * 仪表盘响应
     */
    @Data
    public static class DashboardResponse {
        /** 汇总信息 */
        private Summary summary;
        /** 状态分布列表 */
        private List<StatusDistribution> statusDistribution;
        /** 渠道效果列表 */
        private List<ChannelEffectiveness> channelEffectiveness;
        /** 周趋势列表 */
        private List<WeeklyTrend> weeklyTrend;

        /**
         * 汇总信息
         */
        @Data
        public static class Summary {
            /** 投递总数 */
            private Long totalApplications;
            /** 面试总数 */
            private Long totalInterviews;
            /** Offer 总数 */
            private Long totalOffers;
            /** 转化率 */
            private ConversionRate conversionRate;
        }

        /**
         * 转化率
         */
        @Data
        public static class ConversionRate {
            /** 面试转化率（投递→面试） */
            private Double interviewRate;
            /** Offer 转化率（投递→Offer） */
            private Double offerRate;
        }

        /**
         * 状态分布
         */
        @Data
        public static class StatusDistribution {
            /** 状态 */
            private String status;
            /** 数量 */
            private Long count;
        }

        /**
         * 渠道效果
         */
        @Data
        public static class ChannelEffectiveness {
            /** 渠道 */
            private String channel;
            /** 投递数 */
            private Long count;
            /** 面试数 */
            private Long interviews;
            /** Offer 数 */
            private Long offers;
        }

        /**
         * 周趋势
         */
        @Data
        public static class WeeklyTrend {
            /** 周次（如 2026-W25） */
            private String week;
            /** 投递数 */
            private Long count;
        }
    }
}
