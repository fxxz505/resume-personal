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
 * 状态变更历史实体
 * <p>
 * 对应数据库 status_histories 表，记录投递记录每次状态变更的轨迹。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Entity
@Table(name = "status_histories")
public class StatusHistory {

    /** 主键ID */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 投递记录ID */
    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    /** 变更前状态 */
    @Column(length = 30, name = "from_status")
    private String fromStatus;

    /** 变更后状态 */
    @Column(length = 30, nullable = false, name = "to_status")
    private String toStatus;

    /** 变更来源：manual（手动）/ auto（自动） */
    @Column(length = 20, name = "change_source")
    private String changeSource = "manual";

    /** 备注 */
    @Column(length = 500)
    private String note;

    /** 变更时间 */
    @CreationTimestamp
    @Column(name = "changed_at")
    private LocalDateTime changedAt;
}
