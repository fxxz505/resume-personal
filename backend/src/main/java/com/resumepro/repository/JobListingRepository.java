package com.resumepro.repository;

import com.resumepro.entity.JobListing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 职位列表仓库接口
 * <p>
 * 提供职位列表的持久化操作，支持按类别、地点查询职位。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface JobListingRepository extends JpaRepository<JobListing, Long> {

    /**
     * 根据职位类别查询职位列表，按发布时间倒序排列
     *
     * @param category 职位类别
     * @return 职位列表
     */
    List<JobListing> findByCategoryOrderByPublishedAtDesc(String category);

    /**
     * 根据工作地点模糊查询职位列表，按发布时间倒序排列
     *
     * @param location 工作地点关键词
     * @return 职位列表
     */
    List<JobListing> findByLocationContainingOrderByPublishedAtDesc(String location);
}
