package com.resumepro.service;

import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.TrackingDTO;
import com.resumepro.entity.Application;
import com.resumepro.entity.Resume;
import com.resumepro.entity.StatusHistory;
import com.resumepro.repository.ApplicationRepository;
import com.resumepro.repository.ResumeRepository;
import com.resumepro.repository.StatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 投递追踪服务
 * <p>
 * 提供投递记录的增删改查及仪表盘统计等业务逻辑。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrackingService {

    /** 投递记录仓库 */
    private final ApplicationRepository applicationRepository;

    /** 状态变更历史仓库 */
    private final StatusHistoryRepository statusHistoryRepository;

    /** 简历仓库（用于校验简历归属） */
    private final ResumeRepository resumeRepository;

    /** User-managed follow-up reminders. */
    private final ReminderService reminderService;

    /**
     * 查询用户投递记录列表
     *
     * @param userId 用户ID
     * @param status 状态过滤（为空返回全部）
     * @return 投递记录列表
     */
    public List<Application> listApplications(Long userId, String status) {
        if (status == null || status.isEmpty()) {
            return applicationRepository.findByUserIdOrderByAppliedDateDesc(userId);
        }
        return applicationRepository.findByUserIdAndCurrentStatus(userId, status);
    }

    /**
     * 创建投递记录
     * <p>
     * 生成 UUID，设置 appliedDate=今天。
     *
     * @param userId 用户ID
     * @param req    创建请求
     * @return 保存后的投递记录
     */
    @Transactional
    public Application createApplication(Long userId, TrackingDTO.CreateRequest req) {
        // 如果指定了简历ID，校验归属
        if (req.getResumeId() != null) {
            Resume resume = resumeRepository.findByIdAndUserId(req.getResumeId(), userId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));
        }

        Application application = new Application();
        application.setUuid(UUID.randomUUID().toString());
        application.setUserId(userId);
        application.setCompany(req.getCompany());
        application.setPosition(req.getPosition());
        application.setCategory(req.getCategory());
        application.setLocation(req.getLocation());
        application.setSalaryRange(req.getSalaryRange());
        application.setAppliedDate(LocalDate.now());
        application.setChannel(req.getChannel());
        application.setJobUrl(req.getJobUrl());
        application.setJobDescription(req.getJobDescription());
        application.setResumeId(req.getResumeId());
        application.setCurrentStatus("applied");

        Application saved = applicationRepository.save(application);
        log.info("投递记录创建成功: applicationId={}, userId={}, company={}", saved.getId(), userId, req.getCompany());
        return saved;
    }

    /**
     * 更新投递记录
     * <p>
     * 如果状态变更，创建 StatusHistory 记录。
     *
     * @param id     投递记录ID
     * @param userId 用户ID
     * @param req    更新请求
     * @return 更新后的投递记录
     */
    @Transactional
    public Application updateApplication(Long id, Long userId, TrackingDTO.UpdateRequest req) {
        Application application = applicationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "投递记录不存在或不属于当前用户"));

        // 检测状态变更
        String oldStatus = application.getCurrentStatus();
        boolean statusChanged = req.getCurrentStatus() != null && !req.getCurrentStatus().equals(oldStatus);

        // 更新字段
        if (req.getCurrentStatus() != null) {
            application.setCurrentStatus(req.getCurrentStatus());
        }
        if (req.getNotes() != null) {
            application.setNotes(req.getNotes());
        }
        if (req.getInterviewDate() != null) {
            application.setInterviewDate(req.getInterviewDate());
        }
        if (req.getContactName() != null) {
            application.setContactName(req.getContactName());
        }
        if (req.getContactInfo() != null) {
            application.setContactInfo(req.getContactInfo());
        }

        Application saved = applicationRepository.save(application);

        // 状态变更时创建历史记录
        if (statusChanged) {
            StatusHistory history = new StatusHistory();
            history.setApplicationId(saved.getId());
            history.setFromStatus(oldStatus);
            history.setToStatus(req.getCurrentStatus());
            history.setChangeSource("manual");
            statusHistoryRepository.save(history);
            log.info("投递状态变更: applicationId={}, {} -> {}", id, oldStatus, req.getCurrentStatus());
        }

        log.info("投递记录更新成功: applicationId={}, userId={}", id, userId);
        return saved;
    }

    /**
     * 删除投递记录
     *
     * @param id     投递记录ID
     * @param userId 用户ID
     */
    @Transactional
    public void deleteApplication(Long id, Long userId) {
        Application application = applicationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "投递记录不存在或不属于当前用户"));
        reminderService.deleteForApplication(application.getId());
        applicationRepository.delete(application);
        log.info("投递记录删除成功: applicationId={}, userId={}", id, userId);
    }

    /**
     * 仪表盘统计
     * <p>
     * 统计总数、面试数、Offer数、转化率、状态分布、渠道效果、周趋势。
     *
     * @param userId 用户ID
     * @return 仪表盘响应
     */
    public TrackingDTO.DashboardResponse dashboard(Long userId) {
        List<Application> allApplications = applicationRepository.findByUserIdOrderByAppliedDateDesc(userId);

        // 统计总数
        long totalApplications = allApplications.size();
        long totalInterviews = allApplications.stream()
                .filter(a -> "interviewing".equalsIgnoreCase(a.getCurrentStatus()))
                .count();
        long totalOffers = allApplications.stream()
                .filter(a -> "offer".equalsIgnoreCase(a.getCurrentStatus()))
                .count();

        // 计算转化率
        TrackingDTO.DashboardResponse.ConversionRate conversionRate = new TrackingDTO.DashboardResponse.ConversionRate();
        conversionRate.setInterviewRate(totalApplications > 0 ? (double) totalInterviews / totalApplications : 0.0);
        conversionRate.setOfferRate(totalApplications > 0 ? (double) totalOffers / totalApplications : 0.0);

        // 汇总信息
        TrackingDTO.DashboardResponse.Summary summary = new TrackingDTO.DashboardResponse.Summary();
        summary.setTotalApplications(totalApplications);
        summary.setTotalInterviews(totalInterviews);
        summary.setTotalOffers(totalOffers);
        summary.setConversionRate(conversionRate);

        // 状态分布
        Map<String, Long> statusCountMap = allApplications.stream()
                .collect(Collectors.groupingBy(
                        a -> a.getCurrentStatus() != null ? a.getCurrentStatus() : "unknown",
                        Collectors.counting()));
        List<TrackingDTO.DashboardResponse.StatusDistribution> statusDistribution = new ArrayList<>();
        statusCountMap.forEach((status, count) -> {
            TrackingDTO.DashboardResponse.StatusDistribution sd = new TrackingDTO.DashboardResponse.StatusDistribution();
            sd.setStatus(status);
            sd.setCount(count);
            statusDistribution.add(sd);
        });

        // 渠道效果
        Map<String, List<Application>> channelGroup = allApplications.stream()
                .filter(a -> a.getChannel() != null)
                .collect(Collectors.groupingBy(Application::getChannel));
        List<TrackingDTO.DashboardResponse.ChannelEffectiveness> channelEffectiveness = new ArrayList<>();
        channelGroup.forEach((channel, apps) -> {
            TrackingDTO.DashboardResponse.ChannelEffectiveness ce = new TrackingDTO.DashboardResponse.ChannelEffectiveness();
            ce.setChannel(channel);
            ce.setCount((long) apps.size());
            ce.setInterviews(apps.stream().filter(a -> "interviewing".equalsIgnoreCase(a.getCurrentStatus())).count());
            ce.setOffers(apps.stream().filter(a -> "offer".equalsIgnoreCase(a.getCurrentStatus())).count());
            channelEffectiveness.add(ce);
        });

        // 周趋势
        WeekFields weekFields = WeekFields.ISO;
        Map<String, Long> weekCountMap = allApplications.stream()
                .filter(a -> a.getAppliedDate() != null)
                .collect(Collectors.groupingBy(
                        a -> {
                            LocalDate date = a.getAppliedDate();
                            int year = date.get(weekFields.weekBasedYear());
                            int week = date.get(weekFields.weekOfWeekBasedYear());
                            return String.format("%d-W%02d", year, week);
                        },
                        Collectors.counting()));
        List<TrackingDTO.DashboardResponse.WeeklyTrend> weeklyTrend = new ArrayList<>();
        weekCountMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    TrackingDTO.DashboardResponse.WeeklyTrend wt = new TrackingDTO.DashboardResponse.WeeklyTrend();
                    wt.setWeek(entry.getKey());
                    wt.setCount(entry.getValue());
                    weeklyTrend.add(wt);
                });

        // 构建响应
        TrackingDTO.DashboardResponse response = new TrackingDTO.DashboardResponse();
        response.setSummary(summary);
        response.setStatusDistribution(statusDistribution);
        response.setChannelEffectiveness(channelEffectiveness);
        response.setWeeklyTrend(weeklyTrend);

        log.info("仪表盘统计完成: userId={}, totalApplications={}", userId, totalApplications);
        return response;
    }
}
