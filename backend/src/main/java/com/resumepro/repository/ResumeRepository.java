package com.resumepro.repository;

import com.resumepro.entity.Resume;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 简历仓库接口
 * <p>
 * 提供简历实体的持久化操作，支持按用户维度查询及归属校验。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface ResumeRepository extends JpaRepository<Resume, Long> {

    /**
     * 根据用户ID查询简历列表，按更新时间倒序排列
     *
     * @param userId 用户ID
     * @return 简历列表
     */
    List<Resume> findByUserIdOrderByUpdatedAtDesc(Long userId);

    /**
     * 根据简历ID和用户ID查询简历（用于归属校验）
     *
     * @param id     简历ID
     * @param userId 用户ID
     * @return 简历 Optional
     */
    Optional<Resume> findByIdAndUserId(Long id, Long userId);

    boolean existsByIdAndUserId(Long id, Long userId);
}
