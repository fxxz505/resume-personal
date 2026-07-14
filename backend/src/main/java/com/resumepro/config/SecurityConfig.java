package com.resumepro.config;

import com.resumepro.security.CustomAccessDeniedHandler;
import com.resumepro.security.JwtAuthEntryPoint;
import com.resumepro.security.JwtAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Spring Security 6 安全配置
 * <p>
 * 采用无状态会话（STATELESS）+ JWT 认证模式，适配前后端分离架构。
 * <ul>
 *     <li>放行：认证、H2 控制台、Swagger 文档</li>
 *     <li>其他路径：需认证</li>
 *     <li>禁用 CSRF（JWT 模式不需要）</li>
 *     <li>禁用 frameOptions（H2 控制台需要）</li>
 * </ul>
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** JWT 认证过滤器（由 com.resumepro.security 包提供） */
    private final JwtAuthFilter jwtAuthFilter;

    /** JWT 认证入口点（处理未认证请求） */
    private final JwtAuthEntryPoint jwtAuthEntryPoint;

    /** 自定义访问拒绝处理器（处理已认证但无权限的请求） */
    private final CustomAccessDeniedHandler customAccessDeniedHandler;

    /** 允许的跨域源（从 application.yml 的 app.cors.allowed-origins 读取，逗号分隔） */
    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private String allowedOrigins;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter,
                          JwtAuthEntryPoint jwtAuthEntryPoint,
                          CustomAccessDeniedHandler customAccessDeniedHandler) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.jwtAuthEntryPoint = jwtAuthEntryPoint;
        this.customAccessDeniedHandler = customAccessDeniedHandler;
    }

    /**
     * 放行路径白名单
     */
    private static final String[] WHITELIST = {
            "/api/auth/**",
            "/h2-console/**",
            "/h2-console",
            "/swagger-ui/**",
            "/v3/api-docs/**"
    };

    /**
     * 安全过滤器链配置
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 禁用 CSRF（前后端分离 JWT 模式）
                .csrf(csrf -> csrf.disable())
                // 禁用 frameOptions（H2 控制台需要 iframe）
                .headers(headers -> headers.frameOptions(frame -> frame.disable()))
                // 无状态会话
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // CORS 配置
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // 异常处理
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(jwtAuthEntryPoint)
                        .accessDeniedHandler(customAccessDeniedHandler))
                // 授权规则
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(WHITELIST).permitAll()
                        .anyRequest().authenticated())
                // 添加 JWT 过滤器（在 UsernamePasswordAuthenticationFilter 之前）
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * CORS 配置源（供 Security 过滤链使用）
     * <p>
     * 允许的源从 {@code app.cors.allowed-origins} 配置项读取（逗号分隔），
     * 使用 {@code setAllowedOriginPatterns} 以支持 {@code allowCredentials=true} 场景。
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // 从配置读取允许的源列表（逗号分隔），使用 OriginPatterns 以兼容 allowCredentials=true
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        configuration.setAllowedOriginPatterns(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    /**
     * 密码编码器（BCrypt）
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 认证管理器
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
