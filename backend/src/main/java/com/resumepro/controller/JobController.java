package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.JobDTO;
import com.resumepro.entity.JobFavorite;
import com.resumepro.entity.JobListing;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.JobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 职位筛选控制器（个人版）
 * <p>
 * 提供职位推荐、搜索、收藏等接口。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/personal/jobs")
@RequiredArgsConstructor
@Tag(name = "职位筛选(个人版)", description = "职位推荐、搜索、收藏等接口")
public class JobController {

    /** 职位服务 */
    private final JobService jobService;

    /**
     * 推荐职位
     *
     * @return 推荐职位列表（按发布时间倒序）
     */
    @GetMapping("/recommend")
    @Operation(summary = "推荐职位", description = "返回推荐职位列表，按发布时间倒序")
    public Result<List<JobListing>> recommend() {
        Long userId = SecurityUtils.getCurrentUserId();
        List<JobListing> data = jobService.recommend(userId);
        return Result.success(data);
    }

    /**
     * 搜索职位
     *
     * @param req 搜索请求（支持地点、薪资、经验、HR活跃、类别等过滤）
     * @return 搜索结果列表
     */
    @GetMapping("/search")
    @Operation(summary = "搜索职位", description = "按地点、薪资、经验、HR活跃、类别等条件搜索职位")
    public Result<List<JobListing>> search(@ModelAttribute JobDTO.SearchRequest req) {
        List<JobListing> data = jobService.search(req);
        return Result.success(data);
    }

    /**
     * 收藏职位
     *
     * @param id 职位ID
     * @return 收藏记录
     */
    @PostMapping("/{id}/favorite")
    @Operation(summary = "收藏职位", description = "收藏指定职位，已收藏则返回已有记录")
    public Result<JobFavorite> favorite(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        JobFavorite data = jobService.favorite(userId, id);
        return Result.success(data);
    }

    /**
     * 查询当前用户收藏的职位列表
     *
     * @return 收藏记录列表
     */
    @GetMapping("/favorites")
    @Operation(summary = "查询收藏职位列表", description = "返回当前用户收藏的职位列表")
    public Result<List<JobFavorite>> favorites() {
        Long userId = SecurityUtils.getCurrentUserId();
        List<JobFavorite> data = jobService.favorites(userId);
        return Result.success(data);
    }
}
