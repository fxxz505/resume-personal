package com.resumepro.repository;

import com.resumepro.entity.JobFavorite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 职位收藏仓库接口
 * <p>
 * 提供职位收藏的持久化操作，支持按用户查询收藏列表及判断是否已收藏。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface JobFavoriteRepository extends JpaRepository<JobFavorite, Long> {

    /**
     * 根据用户ID查询收藏列表，按创建时间倒序排列
     *
     * @param userId 用户ID
     * @return 收藏列表
     */
    List<JobFavorite> findByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * 根据用户ID和职位ID查询收藏记录（用于判断是否已收藏）
     *
     * @param userId 用户ID
     * @param jobId  职位ID
     * @return 收藏记录 Optional
     */
    Optional<JobFavorite> findByUserIdAndJobId(Long userId, Long jobId);
}
