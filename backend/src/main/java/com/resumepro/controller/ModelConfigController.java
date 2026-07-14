package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.ModelConfigDTO;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.ModelConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 模型配置控制器（个人版）
 * <p>
 * 提供个人版用户的 LLM 模型配置查询、更新、测试等接口。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/personal/model")
@RequiredArgsConstructor
@Tag(name = "模型配置(个人版)", description = "个人版用户的 LLM 模型配置查询、更新、测试等接口")
public class ModelConfigController {

    /** 模型配置服务 */
    private final ModelConfigService modelConfigService;

    /**
     * 获取当前用户的模型配置
     *
     * @return 模型配置
     */
    @GetMapping("/config")
    @Operation(summary = "获取模型配置", description = "获取当前用户的模型配置，不存在则创建默认配置")
    public Result<ModelConfigDTO.ConfigResponse> get() {
        Long userId = SecurityUtils.getCurrentUserId();
        ModelConfigDTO.ConfigResponse data = modelConfigService.getSafe(userId);
        return Result.success(data);
    }

    /**
     * 更新当前用户的模型配置
     *
     * @param req 更新请求
     * @return 更新后的模型配置
     */
    @PutMapping("/config")
    @Operation(summary = "更新模型配置", description = "更新当前用户的模型配置")
    public Result<ModelConfigDTO.ConfigResponse> update(@Valid @RequestBody ModelConfigDTO.UpdateRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        ModelConfigDTO.ConfigResponse data = modelConfigService.toSafe(modelConfigService.update(userId, req));
        return Result.success(data);
    }

    /**
     * 测试模型配置连接
     *
     * @return 测试结果
     */
    @PostMapping("/test")
    @Operation(summary = "测试模型配置", description = "测试当前用户的模型配置连接是否可用")
    public Result<ModelConfigDTO.TestResult> test() {
        Long userId = SecurityUtils.getCurrentUserId();
        ModelConfigDTO.TestResult data = modelConfigService.test(userId);
        return Result.success(data);
    }
}
