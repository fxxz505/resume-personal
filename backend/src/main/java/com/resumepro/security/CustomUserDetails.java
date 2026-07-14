package com.resumepro.security;

import lombok.Builder;
import lombok.Data;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;

/**
 * 自定义 UserDetails 实现
 * <p>
 * 扩展 Spring Security 默认的 UserDetails，增加 userId、role、edition 等业务字段，
 * 便于在业务层通过 {@link SecurityUtils} 获取当前登录用户信息。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Data
@Builder
public class CustomUserDetails implements UserDetails {

    /** 用户ID */
    private Long userId;

    /** 用户名 */
    private String username;

    /** 密码（加密后） */
    private String password;

    /** 角色 */
    private String role;

    /** 版本（个人版/商用版） */
    private String edition;

    /** 权限集合 */
    private Collection<? extends GrantedAuthority> authorities;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (authorities != null) {
            return authorities;
        }
        if (role != null) {
            return Collections.singletonList(new SimpleGrantedAuthority(role));
        }
        return Collections.emptyList();
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
