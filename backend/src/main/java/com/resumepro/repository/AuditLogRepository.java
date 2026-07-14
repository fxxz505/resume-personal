package com.resumepro.repository;

import com.resumepro.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 审计日志仓库接口
 * <p>
 * 提供审计日志的持久化操作，支持按用户查询操作日志。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /**
     * 根据用户ID查询审计日志，按创建时间倒序排列
     *
     * @param userId 用户ID
     * @return 审计日志列表
     */
    List<AuditLog> findByUserIdOrderByCreatedAtDesc(Long userId);
}
