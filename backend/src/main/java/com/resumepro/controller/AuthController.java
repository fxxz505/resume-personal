package com.resumepro.controller;

import com.resumepro.common.Result;
import com.resumepro.dto.AuthDTO;
import com.resumepro.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseCookie;

/**
 * 认证管理控制器
 * <p>
 * 提供用户注册、登录、令牌刷新、登出等认证相关接口。
 * 该组接口在安全白名单内，无需 JWT 认证即可访问。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "认证管理", description = "用户注册、登录、令牌刷新、登出等接口")
public class AuthController {

    /** 认证服务 */
    private final AuthService authService;

    /**
     * 用户注册
     *
     * @param req 注册请求
     * @return 登录响应（含令牌对）
     */
    @PostMapping("/register")
    @Operation(summary = "用户注册", description = "注册新用户并返回登录令牌对")
    public Result<AuthDTO.LoginResponse> register(@Valid @RequestBody AuthDTO.RegisterRequest req,
                                                   HttpServletResponse response) {
        AuthDTO.LoginResponse data = authService.register(req);
        writeRefreshCookie(response, data.getRefreshToken());
        return Result.success(data);
    }

    /**
     * 用户登录
     *
     * @param req 登录请求
     * @return 登录响应（含令牌对）
     */
    @PostMapping("/login")
    @Operation(summary = "用户登录", description = "支持用户名 / 邮箱 / 手机号登录")
    public Result<AuthDTO.LoginResponse> login(@Valid @RequestBody AuthDTO.LoginRequest req,
                                                HttpServletResponse response) {
        AuthDTO.LoginResponse data = authService.login(req);
        writeRefreshCookie(response, data.getRefreshToken());
        return Result.success(data);
    }

    /**
     * 刷新令牌
     *
     * @param req 刷新令牌请求
     * @return 登录响应（含新的令牌对）
     */
    @PostMapping("/refresh")
    @Operation(summary = "刷新令牌", description = "使用 Refresh Token 获取新的 Access Token")
    public Result<AuthDTO.LoginResponse> refresh(@RequestBody(required = false) AuthDTO.RefreshRequest req,
                                                  HttpServletRequest request,
                                                  HttpServletResponse response) {
        String refreshToken = req != null ? req.getRefreshToken() : null;
        if (refreshToken == null || refreshToken.isBlank()) {
            refreshToken = readRefreshCookie(request);
        }
        AuthDTO.RefreshRequest effectiveRequest = new AuthDTO.RefreshRequest();
        effectiveRequest.setRefreshToken(refreshToken);
        AuthDTO.LoginResponse data = authService.refresh(effectiveRequest);
        writeRefreshCookie(response, data.getRefreshToken());
        return Result.success(data);
    }

    /**
     * 用户登出
     * <p>
     * 从 Authorization 请求头提取 Token 并交由服务层处理。
     *
     * @param request HTTP 请求对象
     * @return 空响应
     */
    @PostMapping("/logout")
    @Operation(summary = "用户登出", description = "从 Authorization 头提取 Token 并登出")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        String token = extractToken(request);
        authService.logout(token);
        ResponseCookie clearCookie = ResponseCookie.from("resumepro_refresh", "")
                .httpOnly(true).sameSite("Lax").path("/api/auth").maxAge(0).build();
        response.addHeader("Set-Cookie", clearCookie.toString());
        return Result.success();
    }

    @GetMapping("/me")
    @Operation(summary = "获取当前用户", description = "返回个人版工作台所需的最小用户资料")
    public Result<AuthDTO.CurrentUserResponse> currentUser() {
        Long userId = com.resumepro.security.SecurityUtils.getCurrentUserId();
        return Result.success(authService.currentUser(userId));
    }

    /**
     * 从 Authorization 请求头提取 Token
     * <p>
     * 支持 "Bearer &lt;token&gt;" 格式。
     *
     * @param request HTTP 请求对象
     * @return Token 字符串，不存在则返回 null
     */
    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return authHeader;
    }

    private void writeRefreshCookie(HttpServletResponse response, String refreshToken) {
        ResponseCookie cookie = ResponseCookie.from("resumepro_refresh", refreshToken)
                .httpOnly(true).sameSite("Lax").path("/api/auth").maxAge(7 * 24 * 60 * 60).build();
        response.addHeader("Set-Cookie", cookie.toString());
    }

    private String readRefreshCookie(HttpServletRequest request) {
        if (request.getCookies() == null) return null;
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if ("resumepro_refresh".equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }
}
