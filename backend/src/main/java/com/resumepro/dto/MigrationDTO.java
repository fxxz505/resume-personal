package com.resumepro.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Map;

public class MigrationDTO {
    @Data
    public static class ImportRequest {
        @NotBlank
        private String migrationId;
        private Map<String, Object> data;
    }
}
