package com.resumepro.service;

import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.JobDTO;
import com.resumepro.entity.JobFavorite;
import com.resumepro.entity.JobListing;
import com.resumepro.repository.JobFavoriteRepository;
import com.resumepro.repository.JobListingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 职位服务
 * <p>
 * 提供职位推荐、搜索、收藏等业务逻辑。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobService {

    /** 职位列表仓库 */
    private final JobListingRepository jobListingRepository;

    /** 职位收藏仓库 */
    private final JobFavoriteRepository jobFavoriteRepository;

    /**
     * 推荐职位
     * <p>
     * 返回所有职位按发布时间倒序。
     *
     * @param userId 用户ID
     * @return 职位列表
     */
    public List<JobListing> recommend(Long userId) {
        List<JobListing> all = jobListingRepository.findAll();
        // 按发布时间倒序
        List<JobListing> sorted = all.stream()
                .sorted(Comparator.comparing(JobListing::getPublishedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
        log.info("职位推荐查询成功: userId={}, total={}", userId, sorted.size());
        return sorted;
    }

    /**
     * 搜索职位
     * <p>
     * 按 location/salaryMin/experience/hrActive/category 过滤。
     *
     * @param req 搜索请求
     * @return 职位列表
     */
    public List<JobListing> search(JobDTO.SearchRequest req) {
        List<JobListing> all = jobListingRepository.findAll();

        List<JobListing> filtered = all.stream()
                // 工作地点过滤（模糊匹配）
                .filter(job -> req.getLocation() == null || req.getLocation().isEmpty()
                        || (job.getLocation() != null && job.getLocation().contains(req.getLocation())))
                // 最低薪资过滤
                .filter(job -> req.getSalaryMin() == null
                        || (job.getSalaryMin() != null && job.getSalaryMin() >= req.getSalaryMin()))
                // 经验要求过滤
                .filter(job -> req.getExperience() == null || req.getExperience().isEmpty()
                        || (job.getExperienceReq() != null && job.getExperienceReq().contains(req.getExperience())))
                // HR 活跃过滤
                .filter(job -> req.getHrActive() == null
                        || (job.getHrActive() != null && job.getHrActive().equals(req.getHrActive())))
                // 职位类别过滤
                .filter(job -> req.getCategory() == null || req.getCategory().isEmpty()
                        || (job.getCategory() != null && job.getCategory().equalsIgnoreCase(req.getCategory())))
                .collect(Collectors.toList());

        // 排序
        String sortBy = req.getSortBy();
        if (sortBy == null || sortBy.isEmpty() || "publishedAt".equalsIgnoreCase(sortBy)) {
            // 默认按发布时间倒序
            filtered = filtered.stream()
                    .sorted(Comparator.comparing(JobListing::getPublishedAt,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .collect(Collectors.toList());
        } else if ("salary".equalsIgnoreCase(sortBy)) {
            // 按薪资倒序
            filtered = filtered.stream()
                    .sorted(Comparator.comparing(JobListing::getSalaryMax,
                            Comparator.nullsLast(Comparator.reverseOrder())))
                    .collect(Collectors.toList());
        }

        log.info("职位搜索成功: total={}", filtered.size());
        return filtered;
    }

    /**
     * 收藏职位
     *
     * @param userId 用户ID
     * @param jobId  职位ID
     * @return 收藏记录
     */
    @Transactional
    public JobFavorite favorite(Long userId, Long jobId) {
        // 校验职位存在
        jobListingRepository.findById(jobId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "职位不存在"));

        // 检查是否已收藏
        return jobFavoriteRepository.findByUserIdAndJobId(userId, jobId)
                .orElseGet(() -> {
                    JobFavorite favorite = new JobFavorite();
                    favorite.setUserId(userId);
                    favorite.setJobId(jobId);
                    favorite.setStatus("favorited");
                    JobFavorite saved = jobFavoriteRepository.save(favorite);
                    log.info("职位收藏成功: userId={}, jobId={}", userId, jobId);
                    return saved;
                });
    }

    /**
     * 查询用户收藏的职位列表
     *
     * @param userId 用户ID
     * @return 收藏记录列表
     */
    public List<JobFavorite> favorites(Long userId) {
        return jobFavoriteRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
}
