package com.resumepro.service;

import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.ApiKeyDTO;
import com.resumepro.entity.ApiKey;
import com.resumepro.repository.ApiKeyRepository;
import com.resumepro.security.AesEncryptionService;
import com.resumepro.security.DataMaskUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * API 密钥服务
 * <p>
 * 提供用户 API 密钥的增删查改、设置默认、测试等业务逻辑。
 * 密钥采用 AES 加密存储，并生成指纹用于掩码展示。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApiKeyService {

    /** API 密钥仓库 */
    private final ApiKeyRepository apiKeyRepository;

    /** AES 加密服务 */
    private final AesEncryptionService aesEncryptionService;
    private final ModelConfigService modelConfigService;
    private final LlmGatewayService llmGatewayService;

    /**
     * 查询用户的所有 API 密钥
     *
     * @param userId 用户ID
     * @return 密钥列表（默认密钥优先）
     */
    public List<ApiKey> list(Long userId) {
        return apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId);
    }

    /** Returns display-safe metadata without the encrypted key column. */
    public List<ApiKeyDTO.KeyResponse> listSafe(Long userId) {
        return list(userId).stream().map(this::toResponse).toList();
    }

    /** Decrypts only the current user's default key for a short-lived provider request. */
    public String defaultKey(Long userId, String provider) {
        Optional<ApiKey> defaultKey = apiKeyRepository.findByUserIdAndIsDefaultTrue(userId)
                .filter(key -> key.getProvider().equalsIgnoreCase(provider));
        if (defaultKey.isEmpty()) {
            defaultKey = apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).stream()
                    .filter(key -> key.getProvider().equalsIgnoreCase(provider))
                    .findFirst();
        }
        ApiKey key = defaultKey.orElseThrow(() -> new BusinessException(ErrorCode.API_KEY_INVALID, "请先配置可用的默认 API Key"));
        key.setLastUsedAt(java.time.LocalDateTime.now());
        apiKeyRepository.save(key);
        return aesEncryptionService.decrypt(key.getEncryptedKey());
    }

    public ApiKeyDTO.KeyResponse toResponse(ApiKey key) {
        ApiKeyDTO.KeyResponse response = new ApiKeyDTO.KeyResponse();
        response.setId(key.getId());
        response.setProvider(key.getProvider());
        response.setKeyFingerprint(key.getKeyFingerprint());
        response.setIsDefault(key.getIsDefault());
        response.setStatus(key.getStatus());
        response.setLastUsedAt(key.getLastUsedAt());
        response.setCreatedAt(key.getCreatedAt());
        return response;
    }

    /**
     * 添加 API 密钥
     * <p>
     * AES 加密 key，生成 fingerprint（maskApiKey），如果是第一个 key 则设为默认。
     *
     * @param userId 用户ID
     * @param req    添加请求
     * @return 保存后的密钥实体
     */
    @Transactional
    public ApiKey add(Long userId, ApiKeyDTO.AddRequest req) {
        ApiKey apiKey = new ApiKey();
        apiKey.setUserId(userId);
        apiKey.setProvider(req.getProvider());
        // AES 加密 key
        apiKey.setEncryptedKey(aesEncryptionService.encrypt(req.getKey()));
        // 生成指纹（掩码展示）
        apiKey.setKeyFingerprint(DataMaskUtil.maskApiKey(req.getKey()));

        // 如果是第一个 key，设为默认
        List<ApiKey> existing = apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId);
        if (existing.isEmpty()) {
            apiKey.setIsDefault(true);
        } else {
            apiKey.setIsDefault(false);
        }

        ApiKey saved = apiKeyRepository.save(apiKey);
        log.info("API 密钥添加成功: userId={}, provider={}, fingerprint={}",
                userId, req.getProvider(), saved.getKeyFingerprint());
        return saved;
    }

    /**
     * 删除 API 密钥
     *
     * @param id     密钥ID
     * @param userId 用户ID
     */
    @Transactional
    public void delete(Long id, Long userId) {
        ApiKey apiKey = apiKeyRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "API 密钥不存在或不属于当前用户"));

        // 如果删除的是默认密钥，且还有其他密钥，则将第一个设为默认
        if (Boolean.TRUE.equals(apiKey.getIsDefault())) {
            List<ApiKey> remaining = apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId);
            // 排除当前要删除的
            remaining.stream()
                    .filter(k -> !k.getId().equals(id))
                    .findFirst()
                    .ifPresent(k -> {
                        k.setIsDefault(true);
                        apiKeyRepository.save(k);
                    });
        }

        apiKeyRepository.delete(apiKey);
        log.info("API 密钥删除成功: id={}, userId={}", id, userId);
    }

    /**
     * 设置默认 API 密钥
     * <p>
     * 先取消其他默认，再设置当前为默认。
     *
     * @param id     密钥ID
     * @param userId 用户ID
     * @return 更新后的密钥实体
     */
    @Transactional
    public ApiKey setDefault(Long id, Long userId) {
        ApiKey apiKey = apiKeyRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "API 密钥不存在或不属于当前用户"));

        // 先取消其他默认
        List<ApiKey> allKeys = apiKeyRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId);
        for (ApiKey k : allKeys) {
            if (Boolean.TRUE.equals(k.getIsDefault()) && !k.getId().equals(id)) {
                k.setIsDefault(false);
                apiKeyRepository.save(k);
            }
        }

        // 设置当前为默认
        apiKey.setIsDefault(true);
        ApiKey saved = apiKeyRepository.save(apiKey);
        log.info("设置默认 API 密钥成功: id={}, userId={}", id, userId);
        return saved;
    }

    /**
     * 测试 API 密钥
     * <p>
     * 模拟测试，返回 success=true 和随机余额。
     *
     * @param id     密钥ID
     * @param userId 用户ID
     * @return 测试结果
     */
    public ApiKeyDTO.TestResult test(Long id, Long userId) {
        ApiKey apiKey = apiKeyRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "API 密钥不存在或不属于当前用户"));

        LlmGatewayService.ProbeResult probe = llmGatewayService.probe(
                modelConfigService.get(userId), aesEncryptionService.decrypt(apiKey.getEncryptedKey()));
        ApiKeyDTO.TestResult result = new ApiKeyDTO.TestResult();
        result.setSuccess(true);
        result.setValid(true);
        result.setMessage("API 密钥测试成功");
        result.setLatency(probe.latencyMillis());
        log.info("API 密钥测试成功: id={}, userId={}, latency={}ms", id, userId, result.getLatency());
        return result;
    }
}
