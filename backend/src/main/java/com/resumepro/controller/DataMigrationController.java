package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.MigrationDTO;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.DataMigrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/personal/data")
@RequiredArgsConstructor
public class DataMigrationController {
    private final DataMigrationService migrationService;

    @PostMapping("/migrate-local")
    public Result<Map<String, Object>> migrate(@Valid @RequestBody MigrationDTO.ImportRequest request) {
        return Result.success(migrationService.migrate(SecurityUtils.getCurrentUserId(), request));
    }
}
