package com.resumepro.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 安全工具类
 * <p>
 * 从 {@link SecurityContextHolder} 获取当前登录用户信息，
 * 供业务层调用，避免重复访问安全上下文。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public final class SecurityUtils {

    private SecurityUtils() {
        // 工具类禁止实例化
    }

    /**
     * 获取当前认证信息
     *
     * @return Authentication，未认证返回 null
     */
    private static Authentication getAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /**
     * 获取当前登录的 CustomUserDetails
     *
     * @return CustomUserDetails，未认证或类型不匹配返回 null
     */
    private static CustomUserDetails getCustomUserDetails() {
        Authentication authentication = getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof CustomUserDetails) {
            return (CustomUserDetails) principal;
        }
        return null;
    }

    /**
     * 获取当前用户ID
     *
     * @return 用户ID，未认证返回 null
     */
    public static Long getCurrentUserId() {
        CustomUserDetails details = getCustomUserDetails();
        return details != null ? details.getUserId() : null;
    }

    /**
     * 获取当前用户名
     *
     * @return 用户名，未认证返回 null
     */
    public static String getCurrentUsername() {
        CustomUserDetails details = getCustomUserDetails();
        return details != null ? details.getUsername() : null;
    }

    /**
     * 获取当前用户角色
     *
     * @return 角色，未认证返回 null
     */
    public static String getCurrentRole() {
        CustomUserDetails details = getCustomUserDetails();
        return details != null ? details.getRole() : null;
    }

    /**
     * 获取当前用户版本（个人版/商用版）
     *
     * @return 版本，未认证返回 null
     */
    public static String getCurrentUserEdition() {
        CustomUserDetails details = getCustomUserDetails();
        return details != null ? details.getEdition() : null;
    }

    /**
     * 判断是否已认证
     * <p>
     * 仅当 Authentication 存在、已认证且 principal 为 CustomUserDetails 时返回 true。
     *
     * @return true=已认证，false=未认证
     */
    public static boolean isAuthenticated() {
        Authentication authentication = getAuthentication();
        return authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof CustomUserDetails;
    }
}
