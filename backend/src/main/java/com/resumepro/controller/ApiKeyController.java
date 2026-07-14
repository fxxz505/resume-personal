package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.ApiKeyDTO;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.ApiKeyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API 密钥管理控制器（个人版）
 * <p>
 * 提供个人版用户的第三方模型 API 密钥增删查改、设置默认、测试等接口。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/personal/api-keys")
@RequiredArgsConstructor
@Tag(name = "API密钥管理(个人版)", description = "个人版用户的第三方模型 API 密钥增删查改、设置默认、测试等接口")
public class ApiKeyController {

    /** API 密钥服务 */
    private final ApiKeyService apiKeyService;

    /**
     * 查询当前用户的所有 API 密钥
     *
     * @return 密钥列表（默认密钥优先）
     */
    @GetMapping
    @Operation(summary = "查询 API 密钥列表", description = "返回当前用户的所有 API 密钥，默认密钥优先")
    public Result<List<ApiKeyDTO.KeyResponse>> list() {
        Long userId = SecurityUtils.getCurrentUserId();
        List<ApiKeyDTO.KeyResponse> data = apiKeyService.listSafe(userId);
        return Result.success(data);
    }

    /**
     * 添加 API 密钥
     *
     * @param req 添加请求
     * @return 保存后的密钥实体
     */
    @PostMapping
    @Operation(summary = "添加 API 密钥", description = "添加新的 API 密钥，首个密钥自动设为默认")
    public Result<ApiKeyDTO.KeyResponse> add(@Valid @RequestBody ApiKeyDTO.AddRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        ApiKeyDTO.KeyResponse data = apiKeyService.toResponse(apiKeyService.add(userId, req));
        return Result.success(data);
    }

    /**
     * 删除 API 密钥
     *
     * @param id 密钥ID
     * @return 空响应
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除 API 密钥", description = "根据密钥ID删除 API 密钥")
    public Result<Void> delete(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        apiKeyService.delete(id, userId);
        return Result.success();
    }

    /**
     * 设置默认 API 密钥
     *
     * @param id 密钥ID
     * @return 更新后的密钥实体
     */
    @PutMapping("/{id}/default")
    @Operation(summary = "设置默认 API 密钥", description = "将指定 API 密钥设为默认")
    public Result<ApiKeyDTO.KeyResponse> setDefault(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        ApiKeyDTO.KeyResponse data = apiKeyService.toResponse(apiKeyService.setDefault(id, userId));
        return Result.success(data);
    }

    /**
     * 测试 API 密钥
     *
     * @param id 密钥ID
     * @return 测试结果
     */
    @PostMapping("/{id}/test")
    @Operation(summary = "测试 API 密钥", description = "测试指定 API 密钥是否可用，返回余额估算")
    public Result<ApiKeyDTO.TestResult> test(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        ApiKeyDTO.TestResult data = apiKeyService.test(id, userId);
        return Result.success(data);
    }
}
