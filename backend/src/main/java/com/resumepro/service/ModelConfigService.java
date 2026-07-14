package com.resumepro.service;

import com.resumepro.dto.ModelConfigDTO;
import com.resumepro.entity.ModelConfig;
import com.resumepro.repository.ModelConfigRepository;
import com.resumepro.repository.ApiKeyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


/**
 * 模型配置服务
 * <p>
 * 提供个人版用户的 LLM 模型配置查询、更新、测试等业务逻辑。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ModelConfigService {

    /** 模型配置仓库 */
    private final ModelConfigRepository modelConfigRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final LlmGatewayService llmGatewayService;

    /**
     * 获取用户模型配置
     * <p>
     * 不存在则创建默认配置。
     *
     * @param userId 用户ID
     * @return 模型配置
     */
    @Transactional
    public ModelConfig get(Long userId) {
        return modelConfigRepository.findByUserId(userId)
                .orElseGet(() -> {
                    // 创建默认配置
                    ModelConfig config = new ModelConfig();
                    config.setUserId(userId);
                    config.setProvider("openai");
                    config.setModelName("gpt-4o-mini");
                    config.setFallbackModel("gpt-3.5-turbo");
                    config.setSystemPrompt("你是一位专业的简历优化助手，请根据用户需求提供专业建议。");
                    ModelConfig saved = modelConfigRepository.save(config);
                    log.info("创建默认模型配置: userId={}", userId);
                    return saved;
                });
    }

    public ModelConfigDTO.ConfigResponse getSafe(Long userId) {
        ModelConfig config = get(userId);
        ModelConfigDTO.ConfigResponse response = new ModelConfigDTO.ConfigResponse();
        response.setProvider(config.getProvider());
        response.setModelName(config.getModelName());
        response.setFallbackModel(config.getFallbackModel());
        response.setTemperature(config.getTemperature());
        response.setMaxTokens(config.getMaxTokens());
        response.setTopP(config.getTopP());
        response.setFrequencyPenalty(config.getFrequencyPenalty());
        response.setStreamOutput(config.getStreamOutput());
        response.setContextMemory(config.getContextMemory());
        response.setMemoryRounds(config.getMemoryRounds());
        response.setAutoRetry(config.getAutoRetry());
        response.setRetryCount(config.getRetryCount());
        response.setSystemPrompt(config.getSystemPrompt());
        response.setCustomEndpoint(config.getCustomEndpoint());
        response.setHasApiKey(!apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).isEmpty());
        return response;
    }

    public ModelConfigDTO.ConfigResponse toSafe(ModelConfig config) {
        return getSafe(config.getUserId());
    }

    /**
     * 更新用户模型配置
     *
     * @param userId 用户ID
     * @param req    更新请求
     * @return 更新后的模型配置
     */
    @Transactional
    public ModelConfig update(Long userId, ModelConfigDTO.UpdateRequest req) {
        ModelConfig config = get(userId);

        if (req.getProvider() != null) {
            config.setProvider(req.getProvider());
        }
        if (req.getModelName() != null) {
            config.setModelName(req.getModelName());
        }
        if (req.getFallbackModel() != null) {
            config.setFallbackModel(req.getFallbackModel());
        }
        if (req.getTemperature() != null) {
            config.setTemperature(req.getTemperature());
        }
        if (req.getMaxTokens() != null) {
            config.setMaxTokens(req.getMaxTokens());
        }
        if (req.getTopP() != null) {
            config.setTopP(req.getTopP());
        }
        if (req.getFrequencyPenalty() != null) {
            config.setFrequencyPenalty(req.getFrequencyPenalty());
        }
        if (req.getStreamOutput() != null) {
            config.setStreamOutput(req.getStreamOutput());
        }
        if (req.getContextMemory() != null) {
            config.setContextMemory(req.getContextMemory());
        }
        if (req.getMemoryRounds() != null) {
            config.setMemoryRounds(req.getMemoryRounds());
        }
        if (req.getAutoRetry() != null) {
            config.setAutoRetry(req.getAutoRetry());
        }
        if (req.getRetryCount() != null) {
            config.setRetryCount(req.getRetryCount());
        }
        if (req.getSystemPrompt() != null) {
            config.setSystemPrompt(req.getSystemPrompt());
        }
        if (req.getCustomEndpoint() != null) {
            config.setCustomEndpoint(req.getCustomEndpoint());
        }

        ModelConfig saved = modelConfigRepository.save(config);
        log.info("模型配置更新成功: userId={}", userId);
        return saved;
    }

    /**
     * 测试模型配置连接
     * <p>
     * 模拟测试连接，返回 success=true 和随机延迟。
     *
     * @param userId 用户ID
     * @return 测试结果
     */
    public ModelConfigDTO.TestResult test(Long userId) {
        get(userId);
        LlmGatewayService.ProbeResult probe = llmGatewayService.probe(userId);
        ModelConfigDTO.TestResult result = new ModelConfigDTO.TestResult();
        result.setSuccess(true);
        result.setMessage("模型连接测试成功");
        result.setLatency(probe.latencyMillis());
        log.info("模型配置测试成功: userId={}, latency={}ms", userId, result.getLatency());
        return result;
    }
}
