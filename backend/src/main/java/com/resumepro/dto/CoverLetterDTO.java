package com.resumepro.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

public class CoverLetterDTO {

    @Data
    public static class GenerateRequest {
        @NotNull
        private Long resumeId;

        @NotBlank
        @Size(max = 200)
        private String companyName;

        @NotBlank
        @Size(max = 200)
        private String position;

        @Size(max = 12000)
        private String jobDescription;

        @NotBlank
        private String tone = "professional";
    }

    @Data
    public static class UpdateRequest {
        @Size(max = 200)
        private String title;

        @Size(max = 12000)
        private String jobDescription;

        @NotBlank
        @Size(max = 20000)
        private String content;
    }
}
