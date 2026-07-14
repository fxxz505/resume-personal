package com.resumepro.service;

import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.ChatDTO;
import com.resumepro.entity.AiConversation;
import com.resumepro.entity.AiMessage;
import com.resumepro.repository.AiConversationRepository;
import com.resumepro.repository.AiMessageRepository;
import com.resumepro.repository.ResumeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ChatService {
    private final AiConversationRepository conversationRepository;
    private final AiMessageRepository messageRepository;
    private final ResumeRepository resumeRepository;
    private final LlmGatewayService llmGatewayService;

    @Transactional
    public ChatResponse reply(Long userId, ChatDTO.StreamRequest request) {
        AiConversation conversation = resolveConversation(userId, request);
        saveMessage(conversation.getId(), "user", request.getMessage(), "complete");
        String context = buildContext(conversation, userId);
        String response = llmGatewayService.complete(userId,
                "你是专业的中文求职助手。请根据对话给出准确、简洁的建议；不得编造用户经历。", context);
        AiMessage assistant = saveMessage(conversation.getId(), "assistant", response, "complete");
        return new ChatResponse(conversation.getId(), assistant);
    }

    @Transactional(readOnly = true)
    public List<ChatDTO.ConversationResponse> list(Long userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(conversation -> toResponse(conversation, false)).toList();
    }

    @Transactional(readOnly = true)
    public ChatDTO.ConversationResponse get(Long userId, Long id) {
        return toResponse(requireConversation(userId, id), true);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        AiConversation conversation = requireConversation(userId, id);
        messageRepository.deleteByConversationId(conversation.getId());
        conversationRepository.delete(conversation);
    }

    private AiConversation resolveConversation(Long userId, ChatDTO.StreamRequest request) {
        if (request.getConversationId() != null) {
            return requireConversation(userId, request.getConversationId());
        }
        if (request.getResumeId() != null && !resumeRepository.existsByIdAndUserId(request.getResumeId(), userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户");
        }
        AiConversation conversation = new AiConversation();
        conversation.setUserId(userId);
        conversation.setResumeId(request.getResumeId());
        conversation.setTitle(shortTitle(request.getMessage()));
        return conversationRepository.save(conversation);
    }

    private AiConversation requireConversation(Long userId, Long id) {
        return conversationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "对话不存在或不属于当前用户"));
    }

    private AiMessage saveMessage(Long conversationId, String role, String content, String status) {
        AiMessage message = new AiMessage();
        message.setConversationId(conversationId);
        message.setRole(role);
        message.setContent(content);
        message.setStatus(status);
        return messageRepository.save(message);
    }

    private String buildContext(AiConversation conversation, Long userId) {
        List<AiMessage> messages = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversation.getId());
        int start = Math.max(0, messages.size() - 12);
        StringBuilder context = new StringBuilder();
        if (conversation.getResumeId() != null) {
            resumeRepository.findByIdAndUserId(conversation.getResumeId(), userId)
                    .ifPresent(resume -> context.append("用户明确选择附带的简历内容：\n").append(resume.getContent()).append("\n\n"));
        }
        for (AiMessage message : messages.subList(start, messages.size())) {
            context.append("user".equals(message.getRole()) ? "用户：" : "助手：")
                    .append(message.getContent()).append('\n');
        }
        return context.toString();
    }

    private ChatDTO.ConversationResponse toResponse(AiConversation conversation, boolean includeMessages) {
        ChatDTO.ConversationResponse response = new ChatDTO.ConversationResponse();
        response.setId(conversation.getId());
        response.setResumeId(conversation.getResumeId());
        response.setTitle(conversation.getTitle());
        response.setUpdatedAt(conversation.getUpdatedAt());
        if (includeMessages) {
            response.setMessages(messageRepository.findByConversationIdOrderByCreatedAtAsc(conversation.getId()).stream()
                    .map(this::toMessage).toList());
        }
        return response;
    }

    private ChatDTO.MessageResponse toMessage(AiMessage message) {
        ChatDTO.MessageResponse response = new ChatDTO.MessageResponse();
        response.setId(message.getId());
        response.setRole(message.getRole());
        response.setContent(message.getContent());
        response.setStatus(message.getStatus());
        response.setCreatedAt(message.getCreatedAt());
        return response;
    }

    private String shortTitle(String message) {
        String compact = message.trim().replaceAll("\\s+", " ");
        return compact.length() <= 40 ? compact : compact.substring(0, 40) + "…";
    }

    public record ChatResponse(Long conversationId, AiMessage assistantMessage) { }
}
