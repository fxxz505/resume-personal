package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.CoverLetterDTO;
import com.resumepro.entity.CoverLetter;
import com.resumepro.security.SecurityUtils;
import com.resumepro.service.CoverLetterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/cover-letters")
@RequiredArgsConstructor
public class CoverLetterController {

    private final CoverLetterService coverLetterService;

    @GetMapping
    public Result<List<CoverLetter>> list() {
        return Result.success(coverLetterService.list(SecurityUtils.getCurrentUserId()));
    }

    @GetMapping("/{id}")
    public Result<CoverLetter> get(@PathVariable Long id) {
        return Result.success(coverLetterService.get(id, SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/generate")
    public Result<CoverLetter> generate(@Valid @RequestBody CoverLetterDTO.GenerateRequest request) {
        return Result.success(coverLetterService.generate(SecurityUtils.getCurrentUserId(), request));
    }

    @PatchMapping("/{id}")
    public Result<CoverLetter> update(@PathVariable Long id, @Valid @RequestBody CoverLetterDTO.UpdateRequest request) {
        return Result.success(coverLetterService.update(id, SecurityUtils.getCurrentUserId(), request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        coverLetterService.delete(id, SecurityUtils.getCurrentUserId());
        return Result.success();
    }
}
