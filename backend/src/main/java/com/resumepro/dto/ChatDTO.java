package com.resumepro.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

public class ChatDTO {
    @Data
    public static class StreamRequest {
        private Long conversationId;
        private Long resumeId;
        @NotBlank(message = "消息不能为空")
        @Size(max = 6000, message = "消息长度不能超过 6000 字符")
        private String message;
    }

    @Data
    public static class ConversationResponse {
        private Long id;
        private Long resumeId;
        private String title;
        private LocalDateTime updatedAt;
        private List<MessageResponse> messages;
    }

    @Data
    public static class MessageResponse {
        private Long id;
        private String role;
        private String content;
        private String status;
        private LocalDateTime createdAt;
    }
}
