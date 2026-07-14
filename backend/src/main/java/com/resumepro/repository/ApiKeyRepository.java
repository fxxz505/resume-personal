package com.resumepro.repository;

import com.resumepro.entity.ApiKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * API 密钥仓库接口
 * <p>
 * 提供 API 密钥的持久化操作，支持按用户查询密钥列表及默认密钥。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {

    /**
     * 根据用户ID查询密钥列表，默认密钥优先，再按创建时间倒序
     *
     * @param userId 用户ID
     * @return 密钥列表
     */
    List<ApiKey> findByUserIdOrderByIsDefaultDescCreatedAtDesc(Long userId);

    /**
     * 根据密钥ID和用户ID查询密钥（用于归属校验）
     *
     * @param id     密钥ID
     * @param userId 用户ID
     * @return 密钥 Optional
     */
    Optional<ApiKey> findByIdAndUserId(Long id, Long userId);

    /**
     * 查询用户的默认密钥
     *
     * @param userId 用户ID
     * @return 默认密钥 Optional
     */
    Optional<ApiKey> findByUserIdAndIsDefaultTrue(Long userId);
}
