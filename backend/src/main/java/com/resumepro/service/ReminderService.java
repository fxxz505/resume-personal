package com.resumepro.service;

import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.TrackingDTO;
import com.resumepro.entity.ApplicationReminder;
import com.resumepro.repository.ApplicationReminderRepository;
import com.resumepro.repository.ApplicationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Manages only user-created reminders; it never syncs external platform state. */
@Service
@RequiredArgsConstructor
public class ReminderService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationReminderRepository reminderRepository;

    @Transactional
    public ApplicationReminder create(Long userId, Long applicationId, TrackingDTO.ReminderRequest request) {
        applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "投递记录不存在或不属于当前用户"));
        if (request.getTitle() == null || request.getTitle().isBlank() || request.getRemindAt() == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "提醒标题和时间不能为空");
        }

        ApplicationReminder reminder = new ApplicationReminder();
        reminder.setUuid(UUID.randomUUID().toString());
        reminder.setUserId(userId);
        reminder.setApplicationId(applicationId);
        reminder.setTitle(request.getTitle().trim());
        reminder.setNote(request.getNote());
        reminder.setRemindAt(request.getRemindAt());
        return reminderRepository.save(reminder);
    }

    public List<ApplicationReminder> list(Long userId, LocalDateTime from, LocalDateTime to) {
        if (from != null && to != null) {
            return reminderRepository.findByUserIdAndRemindAtBetweenOrderByRemindAtAsc(userId, from, to);
        }
        return reminderRepository.findByUserIdOrderByRemindAtAsc(userId);
    }

    /** Returns only manually-created pending reminders that are due now or overdue. */
    public List<ApplicationReminder> due(Long userId) {
        return reminderRepository.findByUserIdAndStatusAndRemindAtLessThanEqualOrderByRemindAtAsc(
                userId, "pending", LocalDateTime.now());
    }

    @Transactional
    public ApplicationReminder update(Long userId, Long reminderId, TrackingDTO.ReminderRequest request) {
        ApplicationReminder reminder = reminderRepository.findByIdAndUserId(reminderId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "提醒不存在或不属于当前用户"));
        if (request.getTitle() != null && !request.getTitle().isBlank()) reminder.setTitle(request.getTitle().trim());
        if (request.getNote() != null) reminder.setNote(request.getNote());
        if (request.getRemindAt() != null) reminder.setRemindAt(request.getRemindAt());
        if (request.getStatus() != null) {
            if (!List.of("pending", "completed", "cancelled").contains(request.getStatus())) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "无效的提醒状态");
            }
            reminder.setStatus(request.getStatus());
            reminder.setCompletedAt("completed".equals(request.getStatus()) ? LocalDateTime.now() : null);
        }
        return reminderRepository.save(reminder);
    }

    @Transactional
    public void delete(Long userId, Long reminderId) {
        ApplicationReminder reminder = reminderRepository.findByIdAndUserId(reminderId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "提醒不存在或不属于当前用户"));
        reminderRepository.delete(reminder);
    }

    @Transactional
    public void deleteForApplication(Long applicationId) {
        reminderRepository.deleteByApplicationId(applicationId);
    }
}
