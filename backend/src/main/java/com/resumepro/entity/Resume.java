package com.resumepro.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 简历实体
 * <p>
 * 对应数据库 resumes 表，存储用户简历的结构化内容（JSON 字符串）及元信息。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "resumes", indexes = {
        @Index(name = "idx_resumes_user_id", columnList = "user_id")
})
public class Resume {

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

    /** 简历标题 */
    @Column(length = 200, nullable = false)
    private String title;

    /** 简历结构化内容（JSON 字符串） */
    @Column(columnDefinition = "TEXT")
    private String content;

    /** 原始文件URL */
    @Column(length = 500, name = "raw_file_url")
    private String rawFileUrl;

    /** 目标行业 */
    @Column(length = 50, name = "target_industry")
    private String targetIndustry;

    /** 目标职位 */
    @Column(length = 200, name = "target_position")
    private String targetPosition;

    /** 模板ID */
    @Column(length = 50, name = "template_id")
    private String templateId = "tpl_modern_01";

    /** 综合评分 */
    @Column(name = "overall_score")
    private Integer overallScore;

    /** 来源：upload（上传）/ qa_created（问答生成） */
    @Column(length = 20)
    private String source = "upload";

    /** 创建时间 */
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /** 更新时间 */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
