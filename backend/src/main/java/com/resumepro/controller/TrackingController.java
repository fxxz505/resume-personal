package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.TrackingDTO;
import com.resumepro.entity.Application;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.TrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.time.LocalDateTime;

/**
 * 投递追踪控制器
 * <p>
 * 提供投递记录的增删改查及仪表盘统计等接口。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/tracking")
@RequiredArgsConstructor
@Tag(name = "投递追踪", description = "投递记录增删改查及仪表盘统计等接口")
public class TrackingController {

    /** 投递追踪服务 */
    private final TrackingService trackingService;

    private final com.resumepro.service.ReminderService reminderService;

    /**
     * 查询当前用户的投递记录列表
     *
     * @param status 状态过滤（可选，为空返回全部）
     * @return 投递记录列表
     */
    @GetMapping("/applications")
    @Operation(summary = "查询投递记录列表", description = "返回当前用户的投递记录，支持按状态过滤")
    public Result<List<Application>> listApplications(@RequestParam(required = false) String status) {
        Long userId = SecurityUtils.getCurrentUserId();
        List<Application> data = trackingService.listApplications(userId, status);
        return Result.success(data);
    }

    /**
     * 创建投递记录
     *
     * @param req 创建请求
     * @return 保存后的投递记录
     */
    @PostMapping("/applications")
    @Operation(summary = "创建投递记录", description = "创建新的投递记录，可关联简历")
    public Result<Application> createApplication(@Valid @RequestBody TrackingDTO.CreateRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        Application data = trackingService.createApplication(userId, req);
        return Result.success(data);
    }

    /**
     * 更新投递记录
     *
     * @param id  投递记录ID
     * @param req 更新请求
     * @return 更新后的投递记录
     */
    @PatchMapping("/applications/{id}")
    @Operation(summary = "更新投递记录", description = "更新投递记录状态、备注、面试时间等信息，状态变更会记录历史")
    public Result<Application> updateApplication(@PathVariable Long id, @Valid @RequestBody TrackingDTO.UpdateRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        Application data = trackingService.updateApplication(id, userId, req);
        return Result.success(data);
    }

    /**
     * 删除投递记录
     *
     * @param id 投递记录ID
     * @return 空响应
     */
    @DeleteMapping("/applications/{id}")
    @Operation(summary = "删除投递记录", description = "根据投递记录ID删除投递记录")
    public Result<Void> deleteApplication(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        trackingService.deleteApplication(id, userId);
        return Result.success();
    }

    @PostMapping("/applications/{id}/reminders")
    @Operation(summary = "创建手动提醒", description = "为当前用户的投递记录创建人工跟进提醒")
    public Result<com.resumepro.entity.ApplicationReminder> createReminder(
            @PathVariable Long id, @RequestBody TrackingDTO.ReminderRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(reminderService.create(userId, id, request));
    }

    @GetMapping("/reminders")
    @Operation(summary = "查询手动提醒", description = "查询当前用户创建的投递跟进提醒")
    public Result<List<com.resumepro.entity.ApplicationReminder>> listReminders(
            @RequestParam(required = false) LocalDateTime from,
            @RequestParam(required = false) LocalDateTime to) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(reminderService.list(userId, from, to));
    }

    @GetMapping("/reminders/due")
    @Operation(summary = "查询到期提醒", description = "仅返回用户手动创建且尚未完成的到期或逾期提醒")
    public Result<List<com.resumepro.entity.ApplicationReminder>> dueReminders() {
        return Result.success(reminderService.due(SecurityUtils.getCurrentUserId()));
    }

    @PatchMapping("/reminders/{id}")
    @Operation(summary = "更新手动提醒")
    public Result<com.resumepro.entity.ApplicationReminder> updateReminder(
            @PathVariable Long id, @RequestBody TrackingDTO.ReminderRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        return Result.success(reminderService.update(userId, id, request));
    }

    @DeleteMapping("/reminders/{id}")
    @Operation(summary = "删除手动提醒")
    public Result<Void> deleteReminder(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        reminderService.delete(userId, id);
        return Result.success();
    }

    /**
     * 仪表盘统计
     *
     * @return 仪表盘响应（含汇总、状态分布、渠道效果、周趋势）
     */
    @GetMapping("/dashboard")
    @Operation(summary = "仪表盘统计", description = "返回投递汇总、状态分布、渠道效果、周趋势等统计数据")
    public Result<TrackingDTO.DashboardResponse> dashboard() {
        Long userId = SecurityUtils.getCurrentUserId();
        TrackingDTO.DashboardResponse data = trackingService.dashboard(userId);
        return Result.success(data);
    }
}
