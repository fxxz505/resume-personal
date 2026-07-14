package com.resumepro.dto;

import lombok.Data;

/**
 * 认证相关 DTO
 * <p>
 * 包含登录、注册、刷新令牌、登录响应等数据传输对象。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public class AuthDTO {

    /**
     * 登录请求
     */
    @Data
    public static class LoginRequest {
        /** 用户名 / 邮箱 / 手机号 */
        private String username;
        /** 密码（明文，由前端传入） */
        private String password;
    }

    /**
     * 注册请求
     */
    @Data
    public static class RegisterRequest {
        /** 用户名 */
        private String username;
        /** 邮箱 */
        private String email;
        /** 手机号 */
        private String phone;
        /** 密码（明文） */
        private String password;
        /** 仅提供个人版，不支持商用版或订阅版本。 */
        private String edition = "personal";
    }

    /**
     * 刷新令牌请求
     */
    @Data
    public static class RefreshRequest {
        /** Refresh Token */
        private String refreshToken;
    }

    /**
     * 登录响应
     */
    @Data
    public static class LoginResponse {
        /** Access Token */
        private String accessToken;
        /** Refresh Token */
        private String refreshToken;
        /** 用户ID */
        private Long userId;
        /** 用户名 */
        private String username;
        /** 角色 */
        private String role;
        /** 版本 */
        private String edition;
    }

    /** Safe user data returned to the browser after authentication. */
    @Data
    public static class CurrentUserResponse {
        private Long id;
        private String name;
        private String edition;
    }
}
