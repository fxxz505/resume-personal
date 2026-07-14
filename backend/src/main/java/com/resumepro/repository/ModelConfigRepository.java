package com.resumepro.repository;

import com.resumepro.entity.ModelConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 个人版模型配置仓库接口
 * <p>
 * 提供模型配置的持久化操作，支持按用户查询当前生效的模型配置。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface ModelConfigRepository extends JpaRepository<ModelConfig, Long> {

    /**
     * 根据用户ID查询模型配置
     *
     * @param userId 用户ID
     * @return 模型配置 Optional
     */
    Optional<ModelConfig> findByUserId(Long userId);

    /**
     * 根据用户ID和启用状态查询模型配置
     *
     * @param userId   用户ID
     * @param isActive 是否启用
     * @return 模型配置 Optional
     */
    Optional<ModelConfig> findByUserIdAndIsActive(Long userId, Boolean isActive);
}
