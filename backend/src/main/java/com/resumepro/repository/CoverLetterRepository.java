package com.resumepro.repository;

import com.resumepro.entity.CoverLetter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CoverLetterRepository extends JpaRepository<CoverLetter, Long> {
    List<CoverLetter> findByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<CoverLetter> findByIdAndUserId(Long id, Long userId);
}
