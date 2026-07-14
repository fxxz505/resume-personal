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
 * 职位收藏实体
 * <p>
 * 对应数据库 job_favorites 表，记录用户收藏的职位信息。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "job_favorites")
public class JobFavorite {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 用户ID */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    /** 职位ID */
    @Column(name = "job_id", nullable = false)
    private Long jobId;

    /** 匹配分数 */
    @Column(name = "match_score")
    private Double matchScore;

    /** 状态：favorited（已收藏）/ applied（已投递）/ ignored（已忽略） */
    @Column(length = 20)
    private String status = "favorited";

    /** 备注 */
    @Column(length = 500)
    private String note;

    /** 创建时间 */
    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
