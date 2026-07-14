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
 * 职位列表实体
 * <p>
 * 对应数据库 job_listings 表，存储从各招聘平台抓取的职位信息。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "job_listings")
public class JobListing {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 36位UUID，全局唯一标识 */
    @Column(unique = true, length = 36)
    private String uuid;

    /** 来源平台 */
    @Column(length = 50, nullable = false)
    private String platform;

    /** 公司名称 */
    @Column(length = 200, nullable = false)
    private String company;

    /** 职位名称 */
    @Column(length = 200, nullable = false)
    private String position;

    /** 职位类别 */
    @Column(length = 50)
    private String category;

    /** 工作地点 */
    @Column(length = 100)
    private String location;

    /** 最低薪资 */
    @Column(name = "salary_min")
    private Integer salaryMin;

    /** 最高薪资 */
    @Column(name = "salary_max")
    private Integer salaryMax;

    /** 经验要求 */
    @Column(length = 50, name = "experience_req")
    private String experienceReq;

    /** 学历要求 */
    @Column(length = 50, name = "education_req")
    private String educationReq;

    /** 公司规模 */
    @Column(length = 50, name = "company_size")
    private String companySize;

    /** 公司融资阶段 */
    @Column(length = 50, name = "company_stage")
    private String companyStage;

    /** 职位描述 */
    @Column(columnDefinition = "TEXT", name = "job_description")
    private String jobDescription;

    /** 职位链接 */
    @Column(length = 1000, name = "job_url")
    private String jobUrl;

    /** HR 是否活跃 */
    @Column(name = "hr_active")
    private Boolean hrActive = false;

    /** 发布时间 */
    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    /** 抓取时间 */
    @CreationTimestamp
    @Column(name = "crawled_at")
    private LocalDateTime crawledAt;

    /** 是否被过滤 */
    @Column(name = "is_filtered")
    private Boolean isFiltered = false;

    /** 过滤原因 */
    @Column(length = 200, name = "filter_reason")
    private String filterReason;
}
