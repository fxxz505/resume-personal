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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 投递记录实体
 * <p>
 * 对应数据库 applications 表，记录用户的职位投递信息及当前状态。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "applications")
public class Application {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 36位UUID，全局唯一标识 */
    @Column(unique = true, length = 36)
    private String uuid;

    /** 用户ID */
    @Column(name = "user_id", nullable = false)
    private Long userId;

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

    /** 薪资范围 */
    @Column(length = 50, name = "salary_range")
    private String salaryRange;

    /** 投递日期 */
    @Column(name = "applied_date", nullable = false)
    private LocalDate appliedDate;

    /** 投递渠道：boss / lagou / liepin / zhilian / referral / manual */
    @Column(length = 50)
    private String channel;

    /** 职位链接 */
    @Column(length = 1000, name = "job_url")
    private String jobUrl;

    /** 职位描述 */
    @Column(columnDefinition = "TEXT", name = "job_description")
    private String jobDescription;

    /** 关联简历ID */
    @Column(name = "resume_id")
    private Long resumeId;

    /** 当前状态：pending / applied / viewed / interviewing / offer / rejected */
    @Column(length = 30, name = "current_status")
    private String currentStatus = "applied";

    /** 匹配分数 */
    @Column(name = "match_score")
    private Double matchScore;

    /** 联系人姓名 */
    @Column(length = 100, name = "contact_name")
    private String contactName;

    /** 联系方式 */
    @Column(length = 200, name = "contact_info")
    private String contactInfo;

    /** 面试时间 */
    @Column(name = "interview_date")
    private LocalDateTime interviewDate;

    /** 备注 */
    @Column(columnDefinition = "TEXT")
    private String notes;

    /** 创建时间 */
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /** 更新时间 */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
