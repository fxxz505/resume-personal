package com.resumepro.repository;

import com.resumepro.entity.ApplicationReminder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ApplicationReminderRepository extends JpaRepository<ApplicationReminder, Long> {
    List<ApplicationReminder> findByUserIdOrderByRemindAtAsc(Long userId);

    List<ApplicationReminder> findByUserIdAndRemindAtBetweenOrderByRemindAtAsc(
            Long userId, LocalDateTime from, LocalDateTime to);

    Optional<ApplicationReminder> findByIdAndUserId(Long id, Long userId);

    List<ApplicationReminder> findByUserIdAndStatusAndRemindAtLessThanEqualOrderByRemindAtAsc(
            Long userId, String status, LocalDateTime remindAt);

    void deleteByApplicationId(Long applicationId);
}
