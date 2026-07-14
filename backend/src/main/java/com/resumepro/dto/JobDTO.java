package com.resumepro.dto;

import com.resumepro.entity.JobListing;
import lombok.Data;

import java.util.List;

/**
 * 职位相关 DTO
 * <p>
 * 包含职位搜索请求和推荐响应数据传输对象。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public class JobDTO {

    /**
     * 职位搜索请求
     */
    @Data
    public static class SearchRequest {
        /** 工作地点 */
        private String location;
        /** 最低薪资 */
        private Integer salaryMin;
        /** 经验要求 */
        private String experience;
        /** HR 是否活跃 */
        private Boolean hrActive;
        /** 职位类别 */
        private String category;
        /** 排序字段 */
        private String sortBy;
    }

    /**
     * 职位推荐响应
     */
    @Data
    public static class RecommendResponse {
        /** 推荐总数 */
        private Integer total;
        /** 职位列表 */
        private List<JobListing> list;
    }
}
