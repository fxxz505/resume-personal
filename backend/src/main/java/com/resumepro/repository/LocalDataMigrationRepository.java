package com.resumepro.repository;

import com.resumepro.entity.LocalDataMigration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LocalDataMigrationRepository extends JpaRepository<LocalDataMigration, Long> {
    Optional<LocalDataMigration> findByUserIdAndMigrationId(Long userId, String migrationId);
}
