package com.resumepro.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.entity.ApiKey;
import com.resumepro.entity.ModelConfig;
import com.resumepro.repository.ApiKeyRepository;
import com.resumepro.repository.ModelConfigRepository;
import com.resumepro.security.AesEncryptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/** Calls a user-selected LLM without exposing the provider key to the browser. */
@Service
@RequiredArgsConstructor
public class LlmGatewayService {

    private final ModelConfigRepository modelConfigRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final AesEncryptionService aesEncryptionService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    public String complete(Long userId, String instruction, String content) {
        ModelConfig config = modelConfigRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MODEL_CONFIG_ERROR, "请先保存模型配置"));
        ApiKey apiKey = apiKeyRepository.findByUserIdAndIsDefaultTrue(userId)
                .filter(key -> key.getProvider().equalsIgnoreCase(config.getProvider()))
                .orElseGet(() -> apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).stream()
                        .filter(key -> key.getProvider().equalsIgnoreCase(config.getProvider()))
                        .findFirst()
                        .orElseThrow(() -> new BusinessException(ErrorCode.API_KEY_INVALID, "请先配置当前模型提供商的 API Key")));
        apiKey.setLastUsedAt(java.time.LocalDateTime.now());
        apiKeyRepository.save(apiKey);
        return complete(config, aesEncryptionService.decrypt(apiKey.getEncryptedKey()), instruction, content);
    }

    public ProbeResult probe(ModelConfig config, String apiKey) {
        long startedAt = System.nanoTime();
        complete(config, apiKey, "Reply with the single word OK.", "");
        return new ProbeResult(System.nanoTime() - startedAt);
    }

    public ProbeResult probe(Long userId) {
        ModelConfig config = modelConfigRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MODEL_CONFIG_ERROR, "请先保存模型配置"));
        ApiKey apiKey = apiKeyRepository.findByUserIdAndIsDefaultTrue(userId)
                .filter(key -> key.getProvider().equalsIgnoreCase(config.getProvider()))
                .orElseGet(() -> apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).stream()
                        .filter(key -> key.getProvider().equalsIgnoreCase(config.getProvider()))
                        .findFirst()
                        .orElseThrow(() -> new BusinessException(ErrorCode.API_KEY_INVALID, "请先配置当前模型提供商的 API Key")));
        return probe(config, aesEncryptionService.decrypt(apiKey.getEncryptedKey()));
    }

    public String complete(ModelConfig config, String key, String instruction, String content) {
        String endpoint = endpoint(config);
        try {
            String requestBody = objectMapper.writeValueAsString(Map.of(
                    "model", config.getModelName(),
                    "temperature", config.getTemperature(),
                    "max_tokens", config.getMaxTokens(),
                    "messages", new Object[]{
                            Map.of("role", "system", "content", safeSystemPrompt(config)),
                            Map.of("role", "user", "content", instruction + "\n\n原文：\n" + content)
                    }
            ));
            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + key)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401) throw new BusinessException(ErrorCode.API_KEY_INVALID, "模型服务拒绝了 API Key");
            if (response.statusCode() == 429) throw new BusinessException(ErrorCode.AI_QUOTA_EXCEEDED, "模型服务请求过于频繁或配额不足");
            if (response.statusCode() >= 500) throw new BusinessException(ErrorCode.AI_UNAVAILABLE, "模型服务暂时不可用");
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException(ErrorCode.AI_UNAVAILABLE, "模型服务请求失败（HTTP " + response.statusCode() + "）");
            }
            JsonNode root = objectMapper.readTree(response.body());
            String result = root.path("choices").path(0).path("message").path("content").asText();
            if (result.isBlank()) throw new BusinessException(ErrorCode.AI_UNAVAILABLE, "模型服务未返回可用文本");
            return result.trim();
        } catch (BusinessException ex) {
            throw ex;
        } catch (java.net.http.HttpTimeoutException ex) {
            throw new BusinessException(ErrorCode.AI_TIMEOUT, "模型服务响应超时");
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.AI_UNAVAILABLE, "无法连接模型服务，请检查模型地址和网络");
        }
    }

    private String endpoint(ModelConfig config) {
        String base = config.getCustomEndpoint();
        if (base == null || base.isBlank()) {
            base = "openai".equalsIgnoreCase(config.getProvider()) ? "https://api.openai.com/v1" : null;
        }
        if (base == null || base.isBlank()) throw new BusinessException(ErrorCode.MODEL_CONFIG_ERROR, "请配置模型 API 地址");
        return base.replaceAll("/+$", "") + "/chat/completions";
    }

    private String safeSystemPrompt(ModelConfig config) {
        return config.getSystemPrompt() == null || config.getSystemPrompt().isBlank()
                ? "你是一位专业的简历优化助手。只返回用户要求的正文，不解释处理过程。"
                : config.getSystemPrompt();
    }

    public record ProbeResult(long elapsedNanos) {
        public long latencyMillis() {
            return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(elapsedNanos);
        }
    }
}
