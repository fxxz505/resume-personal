package com.resumepro.repository;

import com.resumepro.entity.AiConversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiConversationRepository extends JpaRepository<AiConversation, Long> {
    Optional<AiConversation> findByIdAndUserId(Long id, Long userId);
    List<AiConversation> findByUserIdOrderByUpdatedAtDesc(Long userId);
}
