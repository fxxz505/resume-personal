package com.resumepro.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.AiDTO;
import com.resumepro.entity.Resume;
import com.resumepro.repository.ResumeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * AI 服务
 * <p>
 * 提供简历 AI 分析、建议应用、段落重写/扩写/缩写/翻译等业务逻辑。
 * 当前为模拟实现，实际生产环境应接入 LLM 服务。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiService {

    /** 简历仓库 */
    private final ResumeRepository resumeRepository;

    private final LlmGatewayService llmGatewayService;

    private final ObjectMapper objectMapper;

    /**
     * AI 分析简历
     * <p>
     * 获取简历内容并生成模拟 AI 分析结果（评分、建议列表、总结）。
     *
     * @param resumeId 简历ID
     * @param userId   用户ID
     * @return 分析结果 Map，包含 score、suggestions、summary
     */
    public Map<String, Object> analyze(Long resumeId, Long userId) {
        Resume resume = resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));

        String instruction = """
                分析下列简历。只返回一个 JSON 对象，不要 Markdown 或额外说明。
                JSON 必须符合：
                {"overallScore":0-100,"dimensions":{"completeness":{"score":0-100,"issues":[]},"expression":{"score":0-100,"issues":[]},"keywords":{"score":0-100,"issues":[]},"format":{"score":0-100,"issues":[]}},"suggestions":[{"id":"string","type":"grammar|vocabulary|structure|quantify|keyword","section":"basicInfo.summary|experience[0].bullets|skills.technical|projects[0].description","original":"string","suggested":"string","reason":"string","severity":"high|medium|low","applied":false}],"keywordMatch":{"matched":[],"missing":[],"matchRate":0.0}}
                建议最多 8 条；不得编造经历、数字或技能。
                """;
        String response = llmGatewayService.complete(userId, instruction, resume.getContent() == null ? "{}" : resume.getContent());
        Map<String, Object> result = parseAnalysis(response);
        log.info("AI 分析完成: resumeId={}, userId={}, score={}", resumeId, userId, result.get("overallScore"));
        return result;
    }

    /**
     * 应用 AI 建议
     * <p>
     * 简化实现：返回更新后的简历。
     *
     * @param suggestionId 建议ID
     * @param resumeId     简历ID
     * @param userId       用户ID
     * @return 更新后的简历
     */
    @Transactional
    public Resume applySuggestion(AiDTO.SuggestionRequest request, Long userId) {
        Resume resume = resumeRepository.findByIdAndUserId(request.getResumeId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));

        if (request.getSuggestionId() == null || request.getSuggestionId().isBlank()
                || request.getSuggested() == null || request.getSuggested().isBlank()
                || !isAllowedSection(request.getSection())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择一条可应用的建议");
        }
        try {
            ObjectNode content = (ObjectNode) objectMapper.readTree(resume.getContent() == null ? "{}" : resume.getContent());
            applyAllowedChange(content, request.getSection(), request.getSuggested().trim());
            resume.setContent(objectMapper.writeValueAsString(content));
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "简历内容格式无效，无法应用建议");
        }

        Resume saved = resumeRepository.save(resume);
        log.info("应用 AI 建议成功: suggestionId={}, resumeId={}, userId={}", request.getSuggestionId(), request.getResumeId(), userId);
        return saved;
    }

    /**
     * AI 重写段落
     * <p>
     * 模拟 AI 重写：在原文基础上添加量化数据。
     *
     * @param req    重写请求
     * @param userId 用户ID
     * @return AI 处理结果
     */
    public AiDTO.AiResult rewriteSection(AiDTO.RewriteRequest req, Long userId) {
        // 校验简历归属
        resumeRepository.findByIdAndUserId(req.getResumeId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));

        return rewrite(req, userId, "重写简历的“" + req.getSection() + "”部分，使其专业、具体、以成果为导向；保留事实，不虚构数据。只返回重写后的文本。");
    }

    /**
     * AI 扩写段落
     * <p>
     * 模拟 AI 扩写。
     *
     * @param req    重写请求
     * @param userId 用户ID
     * @return AI 处理结果
     */
    public AiDTO.AiResult expandSection(AiDTO.RewriteRequest req, Long userId) {
        resumeRepository.findByIdAndUserId(req.getResumeId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));

        return rewrite(req, userId, "扩写简历的“" + req.getSection() + "”部分，补充技术和业务背景；不得虚构项目、指标或经历。只返回扩写后的文本。");
    }

    /**
     * AI 缩写段落
     * <p>
     * 模拟 AI 缩写。
     *
     * @param req    重写请求
     * @param userId 用户ID
     * @return AI 处理结果
     */
    public AiDTO.AiResult compressSection(AiDTO.RewriteRequest req, Long userId) {
        resumeRepository.findByIdAndUserId(req.getResumeId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));

        return rewrite(req, userId, "精简简历的“" + req.getSection() + "”部分，保留可验证的核心事实与成果，控制为简洁的一段。只返回精简后的文本。");
    }

    /**
     * AI 翻译段落
     * <p>
     * 模拟翻译。
     *
     * @param req    重写请求
     * @param userId 用户ID
     * @return AI 处理结果
     */
    public AiDTO.AiResult translate(AiDTO.RewriteRequest req, Long userId) {
        resumeRepository.findByIdAndUserId(req.getResumeId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));

        return rewrite(req, userId, "将简历的“" + req.getSection() + "”部分翻译为专业英文，保留专有名词和量化信息。只返回译文。");
    }

    /**
     * 构建建议 Map
     *
     * @param id        建议 ID
     * @param priority  优先级
     * @param title     建议标题
     * @param content   建议内容
     * @return 建议 Map
     */
    private AiDTO.AiResult rewrite(AiDTO.RewriteRequest req, Long userId, String instruction) {
        String original = req.getContent() == null ? "" : req.getContent();
        String rewritten = llmGatewayService.complete(userId, instruction, original);
        AiDTO.AiResult result = new AiDTO.AiResult();
        result.setOriginal(original);
        result.setRewritten(rewritten);
        result.setModelUsed("configured-provider");
        return result;
    }

    private Map<String, Object> parseAnalysis(String response) {
        try {
            JsonNode root = objectMapper.readTree(response);
            int score = root.path("overallScore").asInt(-1);
            JsonNode dimensions = root.path("dimensions");
            JsonNode suggestions = root.path("suggestions");
            JsonNode keywordMatch = root.path("keywordMatch");
            if (score < 0 || score > 100 || !dimensions.isObject() || !suggestions.isArray() || suggestions.size() > 8
                    || !keywordMatch.isObject()) {
                throw invalidAnalysis();
            }
            for (String dimension : new String[]{"completeness", "expression", "keywords", "format"}) {
                int dimensionScore = dimensions.path(dimension).path("score").asInt(-1);
                if (dimensionScore < 0 || dimensionScore > 100 || !dimensions.path(dimension).path("issues").isArray()) {
                    throw invalidAnalysis();
                }
            }
            for (JsonNode suggestion : suggestions) {
                if (!isAllowedSection(suggestion.path("section").asText())
                        || !suggestion.path("type").asText().matches("grammar|vocabulary|structure|quantify|keyword")
                        || !suggestion.path("severity").asText().matches("high|medium|low")
                        || suggestion.path("suggested").asText().isBlank()) {
                    throw invalidAnalysis();
                }
            }
            return objectMapper.convertValue(root, new TypeReference<>() {});
        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw invalidAnalysis();
        }
    }

    private boolean isAllowedSection(String section) {
        return section.matches("basicInfo\\.summary|experience\\[[0-9]+]\\.bullets|skills\\.technical|projects\\[[0-9]+]\\.description");
    }

    private void applyAllowedChange(ObjectNode content, String section, String suggested) {
        if ("basicInfo.summary".equals(section)) {
            ObjectNode basicInfo = content.withObject("basicInfo");
            basicInfo.put("summary", suggested);
            return;
        }
        if ("skills.technical".equals(section)) {
            ArrayNode skills = content.withObject("skills").withArray("technical");
            for (String value : suggested.split("[,，\\n]+")) {
                if (!value.isBlank()) skills.add(value.trim());
            }
            return;
        }
        java.util.regex.Matcher experience = java.util.regex.Pattern.compile("experience\\[([0-9]+)]\\.bullets").matcher(section);
        java.util.regex.Matcher project = java.util.regex.Pattern.compile("projects\\[([0-9]+)]\\.description").matcher(section);
        if (experience.matches()) {
            ArrayNode entries = content.withArray("experience");
            int index = Integer.parseInt(experience.group(1));
            if (index >= entries.size() || !entries.get(index).isObject()) throw new BusinessException(ErrorCode.PARAM_INVALID, "建议目标不存在");
            ((ObjectNode) entries.get(index)).withArray("bullets").add(suggested);
        } else if (project.matches()) {
            ArrayNode entries = content.withArray("projects");
            int index = Integer.parseInt(project.group(1));
            if (index >= entries.size() || !entries.get(index).isObject()) throw new BusinessException(ErrorCode.PARAM_INVALID, "建议目标不存在");
            ((ObjectNode) entries.get(index)).put("description", suggested);
        }
    }

    private BusinessException invalidAnalysis() {
        return new BusinessException(ErrorCode.AI_RESPONSE_INVALID, "模型返回的分析结果不符合要求，请重试");
    }
}
