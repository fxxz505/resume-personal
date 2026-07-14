package com.resumepro.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger 文档配置
 * <p>
 * 定义 API 元信息（标题、版本、描述）及 Bearer JWT 安全方案，
 * 便于在 Swagger UI 中进行带 Token 的接口调试。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Configuration
public class OpenApiConfig {

    /** Bearer JWT 安全方案名称 */
    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    /**
     * OpenAPI 文档 Bean
     */
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("简历优化工作台 - 个人版 API")
                        .version("2.0.0")
                        .description("个人版完整后端 API"))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .in(SecurityScheme.In.HEADER)
                                .description("请输入 JWT Token，格式：Bearer &lt;token&gt;")));
    }
}
