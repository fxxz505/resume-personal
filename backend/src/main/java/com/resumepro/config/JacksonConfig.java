package com.resumepro.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Jackson 序列化配置
 * <p>
 * 统一 JSON 序列化行为：
 * <ul>
 *     <li>日期格式：yyyy-MM-dd HH:mm:ss</li>
 *     <li>时区：Asia/Shanghai</li>
 *     <li>忽略 null 值</li>
 *     <li>支持 Java 8 时间类型（LocalDate / LocalDateTime 等）</li>
 * </ul>
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Configuration
public class JacksonConfig {

    /** 日期格式 */
    private static final String DATE_FORMAT = "yyyy-MM-dd HH:mm:ss";

    /** 时区 */
    private static final String TIME_ZONE = "Asia/Shanghai";

    /**
     * 通过 Jackson2ObjectMapperBuilderCustomizer 定制 ObjectMapper
     * <p>
     * 该方式会与 Spring Boot 自动配置合并，保留默认行为的同时应用自定义配置。
     */
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> builder
                .dateFormat(new java.text.SimpleDateFormat(DATE_FORMAT))
                .timeZone(java.util.TimeZone.getTimeZone(TIME_ZONE))
                .modules(new JavaTimeModule())
                .featuresToDisable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    /**
     * 显式配置 ObjectMapper Bean
     * <p>
     * 提供完整的 ObjectMapper 配置，确保忽略 null 值并支持 Java 8 时间类型。
     */
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        // 注册 Java 8 时间模块
        mapper.registerModule(new JavaTimeModule());
        // 禁用日期序列化为时间戳
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // 设置日期格式
        mapper.setDateFormat(new java.text.SimpleDateFormat(DATE_FORMAT));
        // 设置时区
        mapper.setTimeZone(java.util.TimeZone.getTimeZone(TIME_ZONE));
        // 忽略 null 值
        mapper.setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL);
        return mapper;
    }
}
