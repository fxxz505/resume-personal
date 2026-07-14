package com.resumepro.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.ResumeDTO;
import com.resumepro.entity.Resume;
import com.resumepro.repository.ResumeRepository;
import com.resumepro.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 简历服务
 * <p>
 * 提供简历的上传、查询、创建、更新、删除、导出等业务逻辑。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeService {

    /** 简历仓库 */
    private final ResumeRepository resumeRepository;

    /** 用户仓库（用于校验用户存在性） */
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    /**
     * 上传简历文件
     * <p>
     * 读取文件内容并生成简单 JSON content，创建简历实体保存。
     *
     * @param file   上传的文件
     * @param userId 用户ID
     * @return 保存后的简历实体
     */
    @Transactional
    public Resume upload(MultipartFile file, Long userId) {
        // 校验用户存在
        userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "用户不存在"));

        if (file == null || file.isEmpty() || file.getSize() > 10 * 1024 * 1024) {
            throw new BusinessException(ErrorCode.FILE_INVALID, "仅支持 10MB 以内的 PDF 或 DOCX 文件");
        }

        String fileContent;
        try {
            byte[] bytes = file.getBytes();
            String fileName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
            if (fileName.endsWith(".pdf") && startsWith(bytes, "%PDF-".getBytes())) {
                fileContent = extractPdf(bytes);
            } else if (fileName.endsWith(".docx") && startsWith(bytes, new byte[]{'P', 'K', 3, 4})) {
                fileContent = extractDocx(bytes);
            } else {
                throw new BusinessException(ErrorCode.FILE_INVALID, "文件类型与内容不匹配，仅支持 PDF 或 DOCX");
            }
        } catch (IOException e) {
            log.error("读取上传文件失败", e);
            throw new BusinessException(ErrorCode.FILE_PARSE_FAILED, "文件解析失败");
        }

        if (fileContent.trim().length() < 20) {
            throw new BusinessException(ErrorCode.OCR_REQUIRED, "文件是扫描件或可提取文字过少，需要 OCR 后再导入");
        }
        String jsonContent;
        try {
            jsonContent = objectMapper.writeValueAsString(java.util.Map.of("rawContent", fileContent, "source", "upload"));
        } catch (Exception exception) {
            throw new BusinessException(ErrorCode.FILE_PARSE_FAILED, "无法保存导入内容");
        }

        // 构建简历实体
        Resume resume = new Resume();
        resume.setUuid(UUID.randomUUID().toString());
        resume.setUserId(userId);
        resume.setTitle(file.getOriginalFilename() != null ? file.getOriginalFilename() : "未命名简历");
        resume.setContent(jsonContent);
        resume.setSource("upload");

        Resume saved = resumeRepository.save(resume);
        log.info("简历上传成功: resumeId={}, userId={}", saved.getId(), userId);
        return saved;
    }

    /**
     * 查询用户的所有简历
     *
     * @param userId 用户ID
     * @return 简历列表（按更新时间倒序）
     */
    public List<Resume> list(Long userId) {
        return resumeRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }

    /**
     * 根据简历ID查询简历
     *
     * @param id     简历ID
     * @param userId 用户ID（用于归属校验）
     * @return 简历实体
     */
    public Resume getById(Long id, Long userId) {
        return resumeRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "简历不存在或不属于当前用户"));
    }

    /**
     * 创建简历
     *
     * @param userId 用户ID
     * @param req    创建请求
     * @return 保存后的简历实体
     */
    @Transactional
    public Resume create(Long userId, ResumeDTO.CreateRequest req) {
        Resume resume = new Resume();
        resume.setUuid(UUID.randomUUID().toString());
        resume.setUserId(userId);
        resume.setTitle(req.getTitle());
        resume.setContent(req.getContent());
        resume.setTargetPosition(req.getTargetPosition());
        resume.setTargetIndustry(req.getTargetIndustry());
        resume.setSource("qa_created");

        Resume saved = resumeRepository.save(resume);
        log.info("简历创建成功: resumeId={}, userId={}", saved.getId(), userId);
        return saved;
    }

    /**
     * 更新简历
     *
     * @param id     简历ID
     * @param userId 用户ID
     * @param req    更新请求
     * @return 更新后的简历实体
     */
    @Transactional
    public Resume update(Long id, Long userId, ResumeDTO.UpdateRequest req) {
        Resume resume = getById(id, userId);

        if (req.getTitle() != null) {
            resume.setTitle(req.getTitle());
        }
        if (req.getContent() != null) {
            resume.setContent(req.getContent());
        }
        if (req.getTargetPosition() != null) {
            resume.setTargetPosition(req.getTargetPosition());
        }
        if (req.getTargetIndustry() != null) {
            resume.setTargetIndustry(req.getTargetIndustry());
        }
        if (req.getOverallScore() != null) {
            resume.setOverallScore(req.getOverallScore());
        }

        Resume saved = resumeRepository.save(resume);
        log.info("简历更新成功: resumeId={}, userId={}", saved.getId(), userId);
        return saved;
    }

    /**
     * 删除简历
     *
     * @param id     简历ID
     * @param userId 用户ID
     */
    @Transactional
    public void delete(Long id, Long userId) {
        Resume resume = getById(id, userId);
        resumeRepository.delete(resume);
        log.info("简历删除成功: resumeId={}, userId={}", id, userId);
    }

    /**
     * 导出简历
     * <p>
     * 简化实现：返回模拟下载信息。
     *
     * @param id     简历ID
     * @param userId 用户ID
     * @return 包含 downloadUrl 和 message 的 Map
     */
    public java.util.Map<String, Object> export(Long id, Long userId) {
        Resume resume = getById(id, userId);

        java.util.Map<String, Object> result = new java.util.HashMap<>();
        result.put("downloadUrl", "/api/resumes/" + resume.getId() + "/download");
        result.put("message", "简历 PDF 已准备好下载");
        log.info("简历导出成功: resumeId={}, userId={}", id, userId);
        return result;
    }

    public byte[] exportPdf(Long id, Long userId) {
        Resume resume = getById(id, userId);
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                stream.beginText();
                var font = loadPdfFont(document);
                stream.setFont(font, 16);
                stream.newLineAtOffset(50, 780);
                stream.showText(toPdfText(resume.getTitle()));
                stream.setFont(font, 10);
                float y = 750;
                for (String line : wrap(toPdfText(readableContent(resume.getContent())), 92)) {
                    if (y < 50) break;
                    stream.newLineAtOffset(0, -14);
                    stream.showText(line);
                    y -= 14;
                }
                stream.endText();
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            log.error("生成 PDF 失败: resumeId={}", id, exception);
            throw new BusinessException(ErrorCode.FILE_PARSE_FAILED, "PDF 生成失败");
        }
    }

    private String extractPdf(byte[] bytes) throws IOException {
        try (PDDocument document = PDDocument.load(bytes)) {
            return new PDFTextStripper().getText(document);
        }
    }

    private String extractDocx(byte[] bytes) throws IOException {
        List<String> parts = new ArrayList<>();
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                if (!paragraph.getText().isBlank()) parts.add(paragraph.getText());
            }
            for (XWPFTable table : document.getTables()) {
                table.getRows().forEach(row -> row.getTableCells().forEach(cell -> {
                    if (!cell.getText().isBlank()) parts.add(cell.getText());
                }));
            }
        }
        return String.join("\n", parts);
    }

    private boolean startsWith(byte[] source, byte[] prefix) {
        if (source.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) if (source[i] != prefix[i]) return false;
        return true;
    }

    private String readableContent(String content) {
        try {
            com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(content == null ? "{}" : content);
            if (root.hasNonNull("rawContent")) return root.path("rawContent").asText();
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (Exception ignored) {
            return content == null ? "" : content;
        }
    }

    private List<String> wrap(String input, int width) {
        List<String> lines = new ArrayList<>();
        String normalized = input.replaceAll("[\\r\\n]+", " ").replaceAll("\\s+", " ").trim();
        for (int index = 0; index < normalized.length(); index += width) {
            lines.add(normalized.substring(index, Math.min(normalized.length(), index + width)));
        }
        return lines.isEmpty() ? List.of("No resume content provided.") : lines;
    }

    private String toPdfText(String input) {
        return input == null ? "" : input.replaceAll("[\\p{Cntrl}&&[^\\r\\n\\t]]", " ");
    }

    private org.apache.pdfbox.pdmodel.font.PDFont loadPdfFont(PDDocument document) throws IOException {
        String configured = System.getProperty("resumepro.pdf.font", "C:/Windows/Fonts/NotoSansSC-VF.ttf");
        Path fontPath = Path.of(configured);
        if (Files.isRegularFile(fontPath)) {
            return PDType0Font.load(document, Files.newInputStream(fontPath), true);
        }
        return PDType1Font.HELVETICA;
    }

    /**
     * 简单 JSON 字符串转义
     *
     * @param input 原始字符串
     * @return 转义后的字符串
     */
    private String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
