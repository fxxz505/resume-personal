package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.ResumeDTO;
import com.resumepro.entity.Resume;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.ResumeService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 简历管理控制器
 * <p>
 * 提供简历的上传、查询、创建、更新、删除、导出等接口。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/resumes")
@RequiredArgsConstructor
@Tag(name = "简历管理", description = "简历上传、查询、创建、更新、删除、导出等接口")
public class ResumeController {

    /** 简历服务 */
    private final ResumeService resumeService;

    /**
     * 上传简历文件
     *
     * @param file 上传的文件
     * @return 保存后的简历实体
     */
    @PostMapping(value = "/upload", consumes = "multipart/form-data")
    @Operation(summary = "上传简历文件", description = "通过 multipart/form-data 上传简历文件")
    public Result<Resume> upload(@RequestParam("file") MultipartFile file) {
        Long userId = SecurityUtils.getCurrentUserId();
        Resume data = resumeService.upload(file, userId);
        return Result.success(data);
    }

    /**
     * 查询当前用户的所有简历
     *
     * @return 简历列表
     */
    @GetMapping
    @Operation(summary = "查询简历列表", description = "返回当前用户的所有简历，按更新时间倒序")
    public Result<List<Resume>> list() {
        Long userId = SecurityUtils.getCurrentUserId();
        List<Resume> data = resumeService.list(userId);
        return Result.success(data);
    }

    /**
     * 根据简历ID查询简历详情
     *
     * @param id 简历ID
     * @return 简历实体
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询简历详情", description = "根据简历ID查询简历详情")
    public Result<Resume> getById(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        Resume data = resumeService.getById(id, userId);
        return Result.success(data);
    }

    /**
     * 创建简历
     *
     * @param req 创建请求
     * @return 保存后的简历实体
     */
    @PostMapping
    @Operation(summary = "创建简历", description = "通过问答方式创建简历")
    public Result<Resume> create(@Valid @RequestBody ResumeDTO.CreateRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        Resume data = resumeService.create(userId, req);
        return Result.success(data);
    }

    /**
     * 更新简历
     *
     * @param id  简历ID
     * @param req 更新请求
     * @return 更新后的简历实体
     */
    @PutMapping("/{id}")
    @Operation(summary = "更新简历", description = "根据简历ID更新简历内容")
    public Result<Resume> update(@PathVariable Long id, @Valid @RequestBody ResumeDTO.UpdateRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        Resume data = resumeService.update(id, userId, req);
        return Result.success(data);
    }

    /**
     * 删除简历
     *
     * @param id 简历ID
     * @return 空响应
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除简历", description = "根据简历ID删除简历")
    public Result<Void> delete(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        resumeService.delete(id, userId);
        return Result.success();
    }

    /**
     * 导出简历
     *
     * @param id 简历ID
     * @return 包含下载链接等信息的 Map
     */
    @PostMapping("/{id}/export")
    @Operation(summary = "导出简历", description = "根据简历ID导出简历，返回下载链接")
    public Result<Map<String, Object>> export(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        Map<String, Object> data = resumeService.export(id, userId);
        return Result.success(data);
    }

    @GetMapping(value = "/{id}/download", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "下载简历 PDF", description = "生成当前用户选择的简历 PDF 文件")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        byte[] pdf = resumeService.exportPdf(id, userId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=resume-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
