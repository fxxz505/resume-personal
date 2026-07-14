package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.ChatDTO;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class ChatController {
    private final ChatService chatService;

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatDTO.StreamRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        SseEmitter emitter = new SseEmitter(100_000L);
        try {
            ChatService.ChatResponse response = chatService.reply(userId, request);
            emitter.send(SseEmitter.event().name("meta").data(Map.of("conversationId", response.conversationId())));
            emitter.send(SseEmitter.event().name("delta").data(Map.of("content", response.assistantMessage().getContent())));
            emitter.send(SseEmitter.event().name("done").data(Map.of("messageId", response.assistantMessage().getId())));
            emitter.complete();
        } catch (Exception exception) {
            try {
                emitter.send(SseEmitter.event().name("error").data(Map.of("message", "AI 对话失败，请检查模型配置后重试")));
            } catch (IOException ignored) {
                // The client may already have disconnected.
            }
            emitter.complete();
        }
        return emitter;
    }

    @GetMapping("/conversations")
    public Result<List<ChatDTO.ConversationResponse>> list() {
        return Result.success(chatService.list(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/conversations/{id}")
    public Result<ChatDTO.ConversationResponse> get(@PathVariable Long id) {
        return Result.success(chatService.get(SecurityUtils.getCurrentUserId(), id));
    }

    @DeleteMapping("/conversations/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        chatService.delete(SecurityUtils.getCurrentUserId(), id);
        return Result.success();
    }
}
