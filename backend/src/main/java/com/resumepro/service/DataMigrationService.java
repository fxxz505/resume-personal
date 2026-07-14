package com.resumepro.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.MigrationDTO;
import com.resumepro.dto.ResumeDTO;
import com.resumepro.dto.TrackingDTO;
import com.resumepro.entity.LocalDataMigration;
import com.resumepro.repository.LocalDataMigrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DataMigrationService {
    private static final int MAX_RECORDS_PER_DOMAIN = 500;

    private final LocalDataMigrationRepository migrationRepository;
    private final ResumeService resumeService;
    private final TrackingService trackingService;
    private final ObjectMapper objectMapper;

    @Transactional
    public Map<String, Object> migrate(Long userId, MigrationDTO.ImportRequest request) {
        LocalDataMigration existing = migrationRepository.findByUserIdAndMigrationId(userId, request.getMigrationId()).orElse(null);
        if (existing != null) {
            try {
                return objectMapper.readValue(existing.getReportJson(), Map.class);
            } catch (Exception ignored) {
                throw new BusinessException(ErrorCode.INTERNAL_ERROR, "无法读取历史迁移报告");
            }
        }
        Map<String, Object> data = request.getData() == null ? Map.of() : request.getData();
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("resumes", importResumes(userId, records(data.get("resumes"))));
        report.put("applications", importApplications(userId, records(data.get("applications"))));
        report.put("excluded", List.of("apiKeys", "modelConfig"));

        LocalDataMigration migration = new LocalDataMigration();
        migration.setUserId(userId);
        migration.setMigrationId(request.getMigrationId());
        try {
            migration.setReportJson(objectMapper.writeValueAsString(report));
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "无法保存迁移报告");
        }
        migrationRepository.save(migration);
        return report;
    }

    private int importResumes(Long userId, List<Map<String, Object>> records) {
        for (Map<String, Object> raw : records) {
            ResumeDTO.CreateRequest request = new ResumeDTO.CreateRequest();
            request.setTitle(string(raw.get("title"), "导入简历"));
            request.setTargetIndustry(string(raw.get("targetIndustry"), ""));
            request.setTargetPosition(string(raw.get("targetPosition"), ""));
            try {
                request.setContent(objectMapper.writeValueAsString(raw.getOrDefault("content", Map.of())));
            } catch (Exception exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "简历导入内容无效");
            }
            resumeService.create(userId, request);
        }
        return records.size();
    }

    private int importApplications(Long userId, List<Map<String, Object>> records) {
        for (Map<String, Object> raw : records) {
            TrackingDTO.CreateRequest request = new TrackingDTO.CreateRequest();
            request.setCompany(string(raw.get("company"), "未填写公司"));
            request.setPosition(string(raw.get("position"), "未填写职位"));
            request.setCategory(string(raw.get("category"), ""));
            request.setLocation(string(raw.get("location"), ""));
            request.setSalaryRange(string(raw.get("salaryRange"), ""));
            request.setChannel("manual");
            request.setJobUrl(string(raw.get("jobUrl"), null));
            request.setJobDescription(string(raw.get("jobDescription"), null));
            trackingService.createApplication(userId, request);
        }
        return records.size();
    }

    private List<Map<String, Object>> records(Object value) {
        if (value == null) return List.of();
        if (!(value instanceof List<?> list) || list.size() > MAX_RECORDS_PER_DOMAIN) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "迁移数据格式错误或单个分类超过 500 条");
        }
        List<Map<String, Object>> records = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> raw)) throw new BusinessException(ErrorCode.PARAM_INVALID, "迁移记录格式错误");
            Map<String, Object> mapped = new LinkedHashMap<>();
            raw.forEach((key, itemValue) -> mapped.put(String.valueOf(key), itemValue));
            records.add(mapped);
        }
        return records;
    }

    private String string(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value).trim();
    }
}
