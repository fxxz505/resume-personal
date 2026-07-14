package com.resumepro.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * CORS 跨域配置
 * <p>
 * 实现 {@link WebMvcConfigurer}，为 MVC 层添加全局 CORS 映射。
 * 允许的源从配置项 {@code app.cors.allowed-origins} 读取。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    /** 允许的跨域源（从 application.yml 的 app.cors.allowed-origins 读取，逗号分隔） */
    @Value("${app.cors.allowed-origins:http://localhost:5173}")
    private List<String> allowedOrigins;

    /**
     * 注册 CORS 映射规则
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = allowedOrigins.toArray(new String[0]);
        registry.addMapping("/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
