package com.resumepro.repository;

import com.resumepro.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 投递记录仓库接口
 * <p>
 * 提供投递记录的持久化操作，支持按用户、状态维度查询及统计。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface ApplicationRepository extends JpaRepository<Application, Long> {

    /**
     * 根据用户ID查询投递记录，按投递日期倒序排列
     *
     * @param userId 用户ID
     * @return 投递记录列表
     */
    List<Application> findByUserIdOrderByAppliedDateDesc(Long userId);

    /**
     * 根据投递记录ID和用户ID查询（用于归属校验）
     *
     * @param id     投递记录ID
     * @param userId 用户ID
     * @return 投递记录 Optional
     */
    Optional<Application> findByIdAndUserId(Long id, Long userId);

    /**
     * 根据用户ID和当前状态查询投递记录
     *
     * @param userId 用户ID
     * @param status 当前状态
     * @return 投递记录列表
     */
    List<Application> findByUserIdAndCurrentStatus(Long userId, String status);

    /**
     * 统计用户的投递记录总数
     *
     * @param userId 用户ID
     * @return 投递记录总数
     */
    long countByUserId(Long userId);

    /**
     * 统计用户指定状态的投递记录数
     *
     * @param userId 用户ID
     * @param status 当前状态
     * @return 投递记录数
     */
    long countByUserIdAndCurrentStatus(Long userId, String status);
}
