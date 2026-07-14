package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.AiDTO;
import com.resumepro.entity.Resume;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.AiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * AI 优化控制器
 * <p>
 * 提供简历 AI 分析、建议应用、段落重写/扩写/缩写/翻译等接口。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@Tag(name = "AI优化", description = "简历 AI 分析、建议应用、段落重写/扩写/缩写/翻译等接口")
public class AiController {

    /** AI 服务 */
    private final AiService aiService;

    /**
     * AI 分析简历
     *
     * @param req 分析请求（含简历ID）
     * @return 分析结果 Map，包含评分、建议列表、总结
     */
    @PostMapping("/analyze")
    @Operation(summary = "AI 分析简历", description = "对指定简历进行 AI 分析，返回评分、建议列表和总结")
    public Result<Map<String, Object>> analyze(@Valid @RequestBody AiDTO.AnalyzeRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        Map<String, Object> data = aiService.analyze(req.getResumeId(), userId);
        return Result.success(data);
    }

    /**
     * 应用 AI 建议
     *
     * @param req 建议应用请求（含建议ID和简历ID）
     * @return 更新后的简历实体
     */
    @PostMapping("/apply-suggestion")
    @Operation(summary = "应用 AI 建议", description = "将指定 AI 建议应用到简历中")
    public Result<Resume> applySuggestion(@Valid @RequestBody AiDTO.SuggestionRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        Resume data = aiService.applySuggestion(req, userId);
        return Result.success(data);
    }

    /**
     * AI 重写段落
     *
     * @param req 重写请求
     * @return AI 处理结果
     */
    @PostMapping("/rewrite-section")
    @Operation(summary = "AI 重写段落", description = "对简历指定段落进行 AI 重写")
    public Result<AiDTO.AiResult> rewriteSection(@Valid @RequestBody AiDTO.RewriteRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        AiDTO.AiResult data = aiService.rewriteSection(req, userId);
        return Result.success(data);
    }

    /**
     * AI 扩写段落
     *
     * @param req 扩写请求
     * @return AI 处理结果
     */
    @PostMapping("/expand-section")
    @Operation(summary = "AI 扩写段落", description = "对简历指定段落进行 AI 扩写")
    public Result<AiDTO.AiResult> expandSection(@Valid @RequestBody AiDTO.RewriteRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        AiDTO.AiResult data = aiService.expandSection(req, userId);
        return Result.success(data);
    }

    /**
     * AI 缩写段落
     *
     * @param req 缩写请求
     * @return AI 处理结果
     */
    @PostMapping("/compress-section")
    @Operation(summary = "AI 缩写段落", description = "对简历指定段落进行 AI 缩写")
    public Result<AiDTO.AiResult> compressSection(@Valid @RequestBody AiDTO.RewriteRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        AiDTO.AiResult data = aiService.compressSection(req, userId);
        return Result.success(data);
    }

    /**
     * AI 翻译段落
     *
     * @param req 翻译请求
     * @return AI 处理结果
     */
    @PostMapping("/translate")
    @Operation(summary = "AI 翻译段落", description = "对简历指定段落进行 AI 翻译")
    public Result<AiDTO.AiResult> translate(@Valid @RequestBody AiDTO.RewriteRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        AiDTO.AiResult data = aiService.translate(req, userId);
        return Result.success(data);
    }
}
