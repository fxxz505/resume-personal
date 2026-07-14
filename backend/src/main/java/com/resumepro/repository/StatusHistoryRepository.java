package com.resumepro.repository;

import com.resumepro.entity.StatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 状态变更历史仓库接口
 * <p>
 * 提供状态变更历史的持久化操作，支持按投递记录查询变更轨迹。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface StatusHistoryRepository extends JpaRepository<StatusHistory, Long> {

    /**
     * 根据投递记录ID查询状态变更历史，按变更时间倒序排列
     *
     * @param applicationId 投递记录ID
     * @return 状态变更历史列表
     */
    List<StatusHistory> findByApplicationIdOrderByChangedAtDesc(Long applicationId);
}
