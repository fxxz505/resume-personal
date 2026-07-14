package com.resumepro.service;

import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.CoverLetterDTO;
import com.resumepro.entity.CoverLetter;
import com.resumepro.entity.ModelConfig;
import com.resumepro.entity.Resume;
import com.resumepro.repository.CoverLetterRepository;
import com.resumepro.repository.ModelConfigRepository;
import com.resumepro.repository.ResumeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Keeps cover-letter data and AI calls inside the authenticated server boundary. */
@Service
@RequiredArgsConstructor
public class CoverLetterService {

    private static final Set<String> ALLOWED_TONES = Set.of("professional", "enthusiastic", "concise", "creative");

    private final CoverLetterRepository coverLetterRepository;
    private final ResumeRepository resumeRepository;
    private final ModelConfigRepository modelConfigRepository;
    private final LlmGatewayService llmGatewayService;

    public List<CoverLetter> list(Long userId) {
        return coverLetterRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    public CoverLetter get(Long id, Long userId) {
        return coverLetterRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "求职信不存在或不属于当前用户"));
    }

    @Transactional
    public CoverLetter generate(Long userId, CoverLetterDTO.GenerateRequest request) {
        if (!ALLOWED_TONES.contains(request.getTone())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "不支持的求职信语气");
        }
        Resume resume = resumeRepository.findByIdAndUserId(request.getResumeId(), userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));
        ModelConfig config = modelConfigRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MODEL_CONFIG_ERROR, "请先保存模型配置"));

        String instruction = """
                请根据候选人简历为目标岗位撰写一封中文求职信。仅返回正文，不要 Markdown、标题或解释。
                语气：%s。
                目标公司：%s。
                目标岗位：%s。
                岗位描述：%s。
                要求：300 至 500 字；只能基于简历中已有信息，不能编造经历、数字或技能；突出最相关的经验；结尾表达沟通意愿。
                """.formatted(toneLabel(request.getTone()), request.getCompanyName().trim(), request.getPosition().trim(),
                request.getJobDescription() == null ? "未提供" : request.getJobDescription().trim());
        String content = llmGatewayService.complete(userId, instruction, resume.getContent() == null ? "{}" : resume.getContent());
        if (content.isBlank() || content.length() > 20000) {
            throw new BusinessException(ErrorCode.AI_RESPONSE_INVALID, "模型返回的求职信内容无效");
        }

        CoverLetter letter = new CoverLetter();
        letter.setUuid(UUID.randomUUID().toString());
        letter.setUserId(userId);
        letter.setResumeId(resume.getId());
        letter.setTitle(request.getCompanyName().trim() + "-" + request.getPosition().trim() + "-求职信");
        letter.setCompanyName(request.getCompanyName().trim());
        letter.setPosition(request.getPosition().trim());
        letter.setJobDescription(blankToNull(request.getJobDescription()));
        letter.setTone(request.getTone());
        letter.setContent(content.trim());
        letter.setProvider(config.getProvider());
        letter.setModelName(config.getModelName());
        return coverLetterRepository.save(letter);
    }

    @Transactional
    public CoverLetter update(Long id, Long userId, CoverLetterDTO.UpdateRequest request) {
        CoverLetter letter = get(id, userId);
        if (request.getTitle() != null && !request.getTitle().isBlank()) letter.setTitle(request.getTitle().trim());
        if (request.getJobDescription() != null) letter.setJobDescription(blankToNull(request.getJobDescription()));
        if (request.getContent() != null) letter.setContent(request.getContent().trim());
        return coverLetterRepository.save(letter);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        coverLetterRepository.delete(get(id, userId));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String toneLabel(String tone) {
        return switch (tone) {
            case "enthusiastic" -> "热情积极";
            case "concise" -> "简洁直接";
            case "creative" -> "富有创意";
            default -> "专业严谨";
        };
    }
}
