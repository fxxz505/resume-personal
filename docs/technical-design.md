# AI 简历优化与投递追踪系统 — 商业级技术设计文档（早期版本）

> 本文档包含早期双版本和后端设计，部分内容不再适用于当前个人本地版。当前架构请以 [系统架构](architecture.md) 为准。

> **文档版本**：v2.0.0
> **最后更新**：2026-06-18
> **项目级别**：商业级项目（Commercial-Grade）
> **技术栈**：Vue 3 + Spring Boot 3 + MySQL 8
> **文档状态**：正式版
> **目标读者**：开发团队、架构师、安全工程师、产品经理、运维团队

---

## 目录

- [1. 项目概述](#1-项目概述)
- [2. 系统架构总览](#2-系统架构总览)
- [3. 安全设计（核心）](#3-安全设计核心)
- [4. 商用版设计方案](#4-商用版设计方案)
- [5. 个人版设计方案](#5-个人版设计方案)
- [6. 两版核心差异对比](#6-两版核心差异对比)
- [7. 数据库设计](#7-数据库设计)
- [8. API 规范](#8-api-规范)
- [9. 部署方案](#9-部署方案)
- [10. 测试与质量保证](#10-测试与质量保证)
- [附录 A：术语表](#附录-a术语表)
- [附录 B：变更记录](#附录-b变更记录)

---

## 1. 项目概述

### 1.1 项目背景

> **本项目为商业级应用系统**，面向两类截然不同的用户群体提供 AI 简历优化与求职管理服务。系统采用 Vue 3 + Spring Boot + MySQL 技术栈构建，安全设计贯穿全栈。

当前求职市场存在三大痛点：

1. **简历质量参差不齐**：求职者缺乏专业简历撰写能力，海投回应率低（平均仅 2%-3%）。
2. **投递管理混乱**：同时投递数十家公司，难以追踪进度、状态和跟进时间。
3. **AI 工具使用门槛高**：普通用户不会配置 AI 模型参数和 API 密钥，无法有效利用 AI 能力。

### 1.2 双版本产品定位

本系统提供**两个独立版本**，共享底层技术框架但面向不同用户群体：

| 维度 | 商用版 | 个人版 |
|------|--------|--------|
| **目标用户** | 无编程基础、不会部署项目的普通用户 | 有一定技术能力、追求自定义的求职者 |
| **设计原则** | 极致简化操作，零门槛使用 | 功能灵活性、自定义程度最大化 |
| **部署方式** | 全自动化部署，一键启动 | 手动配置，支持深度定制 |
| **AI 能力** | 平台预置，用户无需关心 | 用户自行配置模型参数和 API 密钥 |
| **核心侧重** | 用户体验 + 系统稳定性 | 功能灵活 + 求职辅助实用性 |

### 1.3 商业级项目声明

本项目满足以下商业级标准：

- **安全性**：通过 OWASP Top 10 安全审计，支持等保二级合规
- **可用性**：SLA 99.5%+，支持灰度发布与热更新
- **可扩展性**：支持水平扩容，日活万级用户
- **数据安全**：全链路加密，敏感数据脱敏存储，支持数据审计
- **合规性**：符合《个人信息保护法》《数据安全法》要求

---

## 2. 系统架构总览

### 2.1 整体架构图

```
┌───────────────────────────────────────────────────────────────────────┐
│                          客户端层 (Client)                             │
│                                                                       │
│  ┌─────────────────────────┐        ┌─────────────────────────────┐  │
│  │     商用版前端            │        │       个人版前端              │  │
│  │  Vue 3 + Element Plus    │        │  Vue 3 + Ant Design Vue     │  │
│  │  极简UI / 向导式操作      │        │  功能密集 / 可配置面板        │  │
│  │  Vite 构建 / CDN 部署     │        │  Vite 构建 / 本地部署         │  │
│  └────────────┬────────────┘        └──────────────┬──────────────┘  │
└───────────────┼─────────────────────────────────────┼─────────────────┘
                │              HTTPS                   │
                ▼                                     ▼
┌───────────────────────────────────────────────────────────────────────┐
│                       网关与安全层 (Gateway & Security)                 │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌──────────┐  │
│  │ Nginx 反代    │  │ JWT 认证过滤  │  │ RBAC 权限控制 │  │ 限流熔断  │  │
│  │ SSL/TLS 终止  │  │ Token 刷新   │  │ 资源级鉴权    │  │ Sentinel │  │
│  └──────┬───────┘  └──────────────┘  └──────────────┘  └──────────┘  │
└─────────┼─────────────────────────────────────────────────────────────┘
          │
          ▼
┌───────────────────────────────────────────────────────────────────────┐
│                    应用服务层 (Spring Boot 3)                          │
│                                                                       │
│  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌────────────────┐  │
│  │ 用户认证模块  │ │ 简历管理模块  │ │ AI 优化模块  │ │ 投递追踪模块    │  │
│  │ AuthController│ │ ResumeController│ │AIOptController│ │TrackController│  │
│  │ AuthService  │ │ ResumeService │ │ AIOptService │ │ TrackService  │  │
│  └─────────────┘ └─────────────┘ └──────┬──────┘ └────────────────┘  │
│  ┌─────────────┐ ┌─────────────┐ ┌──────┴──────┐ ┌────────────────┐  │
│  │ 模板管理模块  │ │ 支付订阅模块  │ │ 模型配置模块  │ │ 职位筛选模块    │  │
│  │TplController │ │PayController │ │ModelController│ │JobController  │  │
│  └─────────────┘ └─────────────┘ └─────────────┘ └────────────────┘  │
│                                                                       │
│  ┌─────────────────────────────────────────────────────────────────┐  │
│  │                    安全基础设施 (横切关注点)                      │  │
│  │  AES 加密服务 │ SQL 注入防护 │ XSS 过滤 │ CSRF 防护 │ 审计日志    │  │
│  └─────────────────────────────────────────────────────────────────┘  │
└───────────────────────────────────┬───────────────────────────────────┘
                                    │
              ┌─────────────────────┼─────────────────────┐
              ▼                     ▼                     ▼
┌──────────────────┐  ┌──────────────────┐  ┌──────────────────────────┐
│  MySQL 8.0       │  │  Redis 7         │  │  外部服务                 │
│  ┌────────────┐  │  │  ┌────────────┐  │  │  ┌────────────────────┐  │
│  │主库 (读写)  │  │  │  │ 缓存/会话   │  │  │  │ LLM API (多模型)    │  │
│  ├────────────┤  │  │  ├────────────┤  │  │  │ OpenAI/Claude/通义  │  │
│  │从库 (只读)  │  │  │  │ 任务队列    │  │  │  ├────────────────────┤  │
│  ├────────────┤  │  │  ├────────────┤  │  │  │ 对象存储 OSS/S3     │  │
│  │定时备份     │  │  │  │ 限流计数    │  │  │  ├────────────────────┤  │
│  └────────────┘  │  │  └────────────┘  │  │  │ 短信/邮件服务        │  │
└──────────────────┘  └──────────────────┘  │  └────────────────────┘  │
                                            └──────────────────────────┘
```

### 2.2 技术栈详情

#### 前端技术栈

| 技术 | 版本 | 用途 | 商用版 | 个人版 |
|------|------|------|--------|--------|
| Vue 3 | 3.4+ | 响应式框架 | ✅ | ✅ |
| Vite | 5.x | 构建工具 | ✅ | ✅ |
| Element Plus | 2.x | UI 组件库 | ✅ | — |
| Ant Design Vue | 4.x | UI 组件库 | — | ✅ |
| Pinia | 2.x | 状态管理 | ✅ | ✅ |
| Vue Router | 4.x | 路由 | ✅ | ✅ |
| Axios | 1.x | HTTP 客户端 | ✅ | ✅ |
| ECharts | 5.x | 数据可视化 | ✅ | ✅ |
| @vueuse/core | 10.x | 组合式工具 | ✅ | ✅ |

**版本选型差异说明**：
- 商用版使用 Element Plus：组件风格简洁温和，适合向导式操作界面，降低认知负担
- 个人版使用 Ant Design Vue：组件功能密集，适合信息量大的配置面板和数据看板

#### 后端技术栈

| 技术 | 版本 | 用途 |
|------|------|------|
| Spring Boot | 3.2+ | 应用框架 |
| Spring Security | 6.x | 安全认证与授权 |
| MyBatis-Plus | 3.5+ | ORM 框架 |
| MySQL Connector/J | 8.x | 数据库驱动 |
| Spring Data Redis | 3.x | Redis 集成 |
| Spring Cloud Alibaba Sentinel | 2023.x | 限流熔断 |
| Hutool | 5.8+ | Java 工具库 |
| Knife4j | 4.x | API 文档 |
| JJWT | 0.12+ | JWT 令牌 |
| Bouncy Castle | 1.78+ | 加密库 |

#### 基础设施

| 技术 | 版本 | 用途 |
|------|------|------|
| MySQL | 8.0+ | 主数据库 |
| Redis | 7.0+ | 缓存/会话/队列 |
| Nginx | 1.24+ | 反向代理/负载均衡 |
| Docker | 24+ | 容器化 |
| MinIO / 阿里云 OSS | — | 文件存储 |

### 2.3 架构设计原则

| 原则 | 说明 |
|------|------|
| **前后端分离** | Vue 3 前端与 Spring Boot 后端完全解耦，通过 RESTful API 通信 |
| **安全优先** | 所有数据流经安全过滤链，默认拒绝未授权访问 |
| **双版本共享核心** | 后端核心服务共享，通过配置开关和权限控制区分版本功能 |
| **渐进式扩展** | 单体起步，预留微服务拆分接口 |
| **配置驱动** | 版本差异通过配置文件控制，非代码分支 |

---

## 3. 安全设计（核心）

> **安全是本商业级项目的核心设计重点。** 以下安全措施在商用版和个人版中均完整实施。

### 3.1 安全架构总览

```
┌─────────────────────────────────────────────────────────────────┐
│                    安全防护纵深体系 (5 层防御)                    │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│  Layer 1: 网络层安全                                             │
│  ├── HTTPS 全站强制 (TLS 1.3)                                   │
│  ├── HSTS 头部                                                  │
│  ├── DDoS 防护 (Nginx 限流 + 云盾)                               │
│  └── IP 黑白名单                                                │
│                                                                 │
│  Layer 2: 应用层安全                                             │
│  ├── Spring Security 过滤链                                      │
│  ├── JWT 认证 + 刷新机制                                         │
│  ├── RBAC + 数据级权限控制                                       │
│  ├── CSRF 防护 (Double Submit Cookie)                           │
│  ├── XSS 过滤 (输入净化 + 输出编码)                               │
│  ├── SQL 注入防护 (MyBatis 参数化 + WAF 规则)                    │
│  └── 接口限流 (Sentinel 滑窗算法)                                │
│                                                                 │
│  Layer 3: 数据层安全                                             │
│  ├── 传输加密 (TLS)                                              │
│  ├── 存储加密 (AES-256-GCM 敏感字段)                             │
│  ├── 密码哈希 (BCrypt + Pepper)                                  │
│  ├── 数据库审计日志                                              │
│  └── 定期备份 + 加密存储                                         │
│                                                                 │
│  Layer 4: 身份与访问安全                                          │
│  ├── 多因素认证 (商用版支持短信验证)                               │
│  ├── 设备指纹绑定                                                │
│  ├── 异地登录检测                                                │
│  ├── 会话超时管理                                                │
│  └── API Key 轮转与权限范围 (个人版)                              │
│                                                                 │
│  Layer 5: 运维与合规安全                                          │
│  ├── 操作审计日志 (全链路)                                       │
│  ├── 敏感操作二次确认                                            │
│  ├── 数据脱敏 (日志/展示)                                        │
│  ├── GDPR / 个保法合规                                           │
│  └── 安全漏洞扫描 (CI/CD 集成)                                   │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

### 3.2 用户认证设计

#### 3.2.1 认证流程

```
┌────────┐     ①登录请求      ┌──────────┐    ③验证凭据    ┌──────────┐
│ 客户端  │───────────────────→│AuthFilter│───────────────→│AuthService│
│        │  (账号+密码+验证码)  └────┬─────┘                └─────┬────┘
│        │                        │                            │
│        │                   ②前置校验                         │
│        │                   (验证码/限流/                      ④查询用户
│        │                    IP黑名单)                         │
│        │                                                   ┌──▼───┐
│        │                                                   │MySQL │
│        │                                                   └──┬───┘
│        │                        ⑤生成令牌                      │
│        │                   ┌────▼─────────────────────────────▼────┐
│        │                   │  AccessToken (2h) + RefreshToken (7d) │
│        │                   │  JWT Header: RS256 签名               │
│        │                   │  Payload: userId, role, version, exp  │
│        │                   └────┬──────────────────────────────────┘
│        │                        │
│        │  ⑥返回令牌              │
│        │←───────────────────────┘
│        │
│        │  ⑦后续请求携带 AccessToken
│        │───────────────────→ 验证签名 → 检查黑名单 → 权限校验
│        │
│        │  ⑧Token 过期自动刷新
│        │───────────────────→ RefreshToken 验证 → 新 AccessToken
│        │←────────────────── 返回新令牌
└────────┘
```

#### 3.2.2 JWT 令牌设计

```java
// JWT Payload 结构
{
  "sub": "user_uuid",           // 用户唯一ID
  "role": "ROLE_USER",          // 角色
  "version": "v2_token_001",    // 令牌版本（用于批量吊销）
  "edition": "commercial",      // 版本标识: commercial | personal
  "iat": 1718700000,            // 签发时间
  "exp": 1718707200,            // 过期时间（2小时）
  "jti": "token_uuid"           // 令牌唯一ID（用于单令牌吊销）
}

// 安全配置
AccessToken 有效期:  2 小时
RefreshToken 有效期: 7 天
签名算法:           RS256（非对称，公钥验签，私钥签名）
密钥轮换:           每 90 天自动轮换签名密钥
```

#### 3.2.3 密码安全

```java
// 密码存储方案：BCrypt + Pepper
public class PasswordEncoder {

    private static final String PEPPER = "${SECURITY_PASSWORD_PEPPER}"; // 环境变量注入

    /**
     * 加密密码
     * BCrypt cost=12，加上 Pepper 后哈希
     */
    public String encode(String rawPassword) {
        String peppered = rawPassword + PEPPER;
        return BCryptPasswordEncoder.encode(peppered, 12);
    }

    /**
     * 验证密码
     */
    public boolean matches(String rawPassword, String encodedPassword) {
        String peppered = rawPassword + PEPPER;
        return BCryptPasswordEncoder.matches(peppered, encodedPassword);
    }
}

// 密码策略校验
密码强度要求:
  - 最少 8 位，最多 64 位
  - 必须包含大小写字母 + 数字 + 特殊字符
  - 禁止使用最近 5 次历史密码
  - 禁止使用常见弱密码（top 10000 弱密码库）
```

#### 3.2.4 会话安全管理

| 安全策略 | 配置 |
|---------|------|
| 单设备登录 | 新登录自动踢出旧会话（商用版默认开启，个人版可选） |
| 会话超时 | 30 分钟无操作自动登出 |
| 异地登录检测 | IP 归属地变化 > 500km 触发短信验证 |
| 设备指纹 | 记录设备指纹，异常设备需二次验证 |
| Token 黑名单 | 退出登录/修改密码 → 旧 Token 加入 Redis 黑名单 |
| 暴力破解防护 | 同 IP 5 分钟内失败 5 次 → 锁定 15 分钟 |

### 3.3 数据加密设计

#### 3.3.1 加密策略矩阵

| 数据类型 | 传输加密 | 存储加密 | 说明 |
|---------|---------|---------|------|
| 用户密码 | TLS | BCrypt + Pepper | 不可逆哈希 |
| 手机号 | TLS | AES-256-GCM | 可逆加密，需查询时解密 |
| 邮箱 | TLS | AES-256-GCM | 可逆加密 |
| 身份证号 | TLS | AES-256-GCM + 脱敏展示 | 仅实名认证场景解密 |
| 简历内容 | TLS | 透明加密（MySQL InnoDB） | 表级加密 |
| API Key（个人版） | TLS | AES-256-GCM | 用户私钥加密存储 |
| 支付信息 | TLS | 不存储 | 仅传给支付网关 |
| 文件附件 | TLS | OSS 服务端加密 | SSE-AES256 |
| 日志数据 | — | 脱敏处理 | 手机号/邮箱/身份证脱敏 |

#### 3.3.2 AES 加密服务实现

```java
/**
 * AES-256-GCM 加密服务
 * 用于敏感字段的可逆加密存储
 */
@Service
public class AesEncryptionService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH = 128; // bits
    private static final int GCM_IV_LENGTH = 12;   // bytes

    private final SecretKey secretKey; // 从环境变量加载，32字节

    /**
     * 加密
     * @return Base64(IV + Ciphertext + AuthTag)
     */
    public String encrypt(String plaintext) {
        byte[] iv = SecureRandom.generateSeed(GCM_IV_LENGTH);
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey,
                    new GCMParameterSpec(GCM_TAG_LENGTH, iv));
        byte[] ciphertext = cipher.doFinal(plaintext.getBytes(UTF_8));
        return Base64.encode(concat(iv, ciphertext));
    }

    /**
     * 解密
     */
    public String decrypt(String encrypted) {
        byte[] data = Base64.decode(encrypted);
        byte[] iv = subarray(data, 0, GCM_IV_LENGTH);
        byte[] ciphertext = subarray(data, GCM_IV_LENGTH, data.length);
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, secretKey,
                    new GCMParameterSpec(GCM_TAG_LENGTH, iv));
        return new String(cipher.doFinal(ciphertext), UTF_8);
    }
}
```

#### 3.3.3 数据脱敏

```java
/**
 * 数据脱敏工具
 * 用于日志输出和前端展示
 */
public class DataMaskUtil {

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) return "***";
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    public static String maskEmail(String email) {
        if (email == null) return "***";
        int at = email.indexOf("@");
        if (at <= 1) return "***" + email.substring(at);
        return email.substring(0, 1) + "***" + email.substring(at);
    }

    public static String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 10) return "***";
        return idCard.substring(0, 4) + "**********" + idCard.substring(14);
    }

    public static String maskApiKey(String apiKey) {
        if (apiKey == null || apiKey.length() < 8) return "***";
        return apiKey.substring(0, 4) + "****" + apiKey.substring(apiKey.length() - 4);
    }
}
```

### 3.4 权限控制设计

#### 3.4.1 RBAC 权限模型

```
┌─────────────────────────────────────────────────────────────┐
│                    RBAC 权限模型                              │
│                                                             │
│  ┌─────────┐    N:N    ┌─────────┐    N:N    ┌──────────┐  │
│  │  用户    │──────────→│  角色    │──────────→│  权限     │  │
│  │  User   │           │  Role   │           │Permission│  │
│  └─────────┘           └─────────┘           └──────────┘  │
│                                                             │
│  角色定义:                                                   │
│  ├── ROLE_COMMERCIAL_ADMIN    商用版管理员                    │
│  ├── ROLE_COMMERCIAL_USER     商用版普通用户                   │
│  ├── ROLE_PERSONAL_USER       个人版用户                      │
│  └── ROLE_AUDITOR             审计员（只读日志）               │
│                                                             │
│  权限粒度:                                                   │
│  ├── 菜单级: 可见菜单控制                                     │
│  ├── 接口级: API 访问控制 (@PreAuthorize)                    │
│  ├── 数据级: 行级数据隔离 (用户只能看自己的数据)                │
│  └── 字段级: 敏感字段脱敏控制                                  │
└─────────────────────────────────────────────────────────────┘
```

#### 3.4.2 Spring Security 配置

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // CSRF 防护（前后端分离使用 Double Submit Cookie 模式）
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
            )
            // 会话管理（无状态）
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            // 授权规则
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/public/**").permitAll()
                .requestMatchers("/api/commercial/**").hasRole("COMMERCIAL_USER")
                .requestMatchers("/api/personal/**").hasRole("PERSONAL_USER")
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            // JWT 认证过滤器
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            // 异常处理
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(jwtAuthEntryPoint)
                .accessDeniedHandler(customAccessDeniedHandler)
            )
            // 安全头
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp
                    .policyDirectives("default-src 'self'; script-src 'self' 'unsafe-inline'")
                )
                .frameOptions(fo -> fo.deny())
                .httpStrictTransportSecurity(hsts -> hsts
                    .includeSubDomains(true).maxAgeInSeconds(31536000)
                )
            );

        return http.build();
    }
}
```

#### 3.4.3 数据级权限隔离

```java
/**
 * 数据级权限隔离：用户只能访问自己的数据
 * 通过 MyBatis-Plus 拦截器自动注入 user_id 条件
 */
@Component
public class DataPermissionInterceptor implements InnerInterceptor {

    @Override
    public void beforeQuery(Executor executor, MappedStatement ms,
                            Object parameter, RowBounds rowBounds,
                            ResultHandler resultHandler, BoundSql boundSql) {
        // 获取当前登录用户
        Long currentUserId = SecurityUtils.getCurrentUserId();
        String currentRole = SecurityUtils.getCurrentRole();

        // 管理员不做数据隔离
        if ("ROLE_ADMIN".equals(currentRole)) return;

        // 自动注入 user_id = currentUserId 条件
        String sql = boundSql.getSql();
        String newSql = injectUserIdCondition(sql, currentUserId);
        ReflectUtil.setFieldValue(boundSql, "sql", newSql);
    }
}
```

### 3.5 接口安全防护

#### 3.5.1 接口限流

```java
/**
 * 基于 Sentinel 的接口限流
 * 滑动窗口算法，防止恶意请求
 */
@SentinelResource(value = "aiAnalyze",
    blockHandler = "aiAnalyzeBlockHandler",
    fallback = "aiAnalyzeFallback")
@PostMapping("/api/ai/analyze")
public Result<AnalysisVO> analyze(@RequestBody @Valid AnalyzeDTO dto) {
    return Result.success(aiOptService.analyze(dto));
}

// 限流规则配置
商用版限流规则:
  - /api/ai/**: 每用户 10次/小时，全局 100 QPS
  - /api/resume/upload: 每用户 5次/小时
  - /api/auth/login: 每 IP 10次/分钟

个人版限流规则:
  - /api/ai/**: 每用户 20次/小时（用户自带 API Key，限制更宽松）
  - /api/personal/model/**: 每用户 30次/小时
```

#### 3.5.2 SQL 注入防护

```java
// MyBatis-Plus 全部使用参数化查询，禁止字符串拼接 SQL
// 正确写法：
@Select("SELECT * FROM resumes WHERE user_id = #{userId} AND id = #{resumeId}")
Resume selectById(@Param("userId") Long userId, @Param("resumeId") String resumeId);

// 禁止写法（会被代码审查拦截）：
// @Select("SELECT * FROM resumes WHERE user_id = " + userId)

// 额外防护：WAF 规则拦截 SQL 注入特征
// Nginx 层配置 sql-injection 检测规则
```

#### 3.5.3 XSS 与 CSRF 防护

```java
// XSS 防护：全局输入净化过滤器
@Component
public class XssFilter implements Filter {
    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) {
        XssHttpServletRequestWrapper wrapper = new XssHttpServletRequestWrapper((HttpServletRequest) req);
        chain.doFilter(wrapper, res);
    }
}

// XssHttpServletRequestWrapper: 对所有参数进行 HTML 实体编码
// 富文本字段（简历内容）使用白名单过滤：仅允许 <p><br><strong><ul><li> 等安全标签

// CSRF 防护：Double Submit Cookie 模式
// 1. 后端下发 CSRF Token Cookie (非 HttpOnly)
// 2. 前端读取 Cookie，放入请求头 X-CSRF-Token
// 3. 后端 Filter 校验 Header 与 Cookie 中的 Token 是否一致
```

### 3.6 审计日志

```java
/**
 * 安全审计日志
 * 记录所有敏感操作，用于安全审计与追溯
 */
@Aspect
@Component
public class AuditLogAspect {

    @Autowired
    private AuditLogService auditLogService;

    @Pointcut("@annotation(com.resumepro.annotation.AuditLog)")
    public void auditPointcut() {}

    @AfterReturning(pointcut = "auditPointcut()", returning = "result")
    public void doAfterReturning(JoinPoint joinPoint, Object result) {
        AuditLog log = AuditLog.builder()
            .userId(SecurityUtils.getCurrentUserId())
            .username(SecurityUtils.getCurrentUsername())
            .operation(getOperationName(joinPoint))
            .method(joinPoint.getSignature().getName())
            .args(DataMaskUtil.maskSensitive(joinPoint.getArgs()))
            .ip(IpUtil.getClientIp())
            .userAgent(RequestContextHolder.getUserAgent())
            .result(result != null ? "SUCCESS" : "FAIL")
            .costTime(getCostTime())
            .build();
        auditLogService.asyncSave(log);
    }
}

// 审计日志记录范围：
// 登录/登出、密码修改、简历创建/删除/导出、投递操作、
// API Key 增删改、模型配置修改、权限变更、数据导出
```

---

## 4. 商用版设计方案

> **设计原则：极致简化操作，零门槛使用。** 面向无编程基础且不会部署项目的用户群体。

### 4.1 设计理念

```
┌─────────────────────────────────────────────────────────────┐
│                   商用版设计理念                               │
│                                                             │
│   "用户不需要理解技术，只需要关注求职本身"                       │
│                                                             │
│   ① 零配置启动  →  一键安装，自动初始化                       │
│   ② 向导式操作  →  每一步都有明确指引                         │
│   ③ AI 全托管   →  模型/密钥/参数全部由平台管理               │
│   ④ 可视化一切  →  数据/状态/进度全部图形化展示               │
│   ⑤ 自动化运维  →  自动备份/更新/故障恢复                     │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 4.2 用户界面设计

#### 4.2.1 界面布局原则

| 原则 | 说明 |
|------|------|
| 单页聚焦 | 每个页面只做一件事，避免信息过载 |
| 大按钮引导 | 主要操作按钮尺寸 ≥ 48px，颜色醒目 |
| 进度可视 | 多步骤流程显示进度条 |
| 即时反馈 | 每个操作都有 loading → 成功/失败提示 |
| 空状态引导 | 无数据时显示引导插画 + 操作按钮 |
| 简洁文案 | 避免技术术语，使用用户能理解的语言 |

#### 4.2.2 首页布局

```
┌─────────────────────────────────────────────────────────────┐
│  洁净简历 Pro                          [🔔] [张三 ▼]        │
├─────────────────────────────────────────────────────────────┤
│                                                             │
│    ╔═════════════════════════════════════════════╗          │
│    ║         你好，张三！求职进展如何？           ║          │
│    ╠═══════════════╦═══════════════╦═════════════╣          │
│    ║  📄 我的简历    ║  📮 投递记录    ║  📊 数据看板 ║          │
│    ║   3 份         ║   12 条        ║  转化率 25%  ║          │
│    ║  [查看管理]    ║  [查看管理]    ║  [查看详情]  ║          │
│    ╚═══════════════╩═══════════════╩═════════════╝          │
│                                                             │
│    ── 快速操作 ─────────────────────────────────             │
│                                                             │
│    ┌─────────────────┐  ┌─────────────────┐                │
│    │   📤 上传简历     │  │   ✨ 从零创建     │                │
│    │   AI 帮你优化     │  │   问答式引导     │                │
│    │   [开始]         │  │   [开始]         │                │
│    └─────────────────┘  └─────────────────┘                │
│                                                             │
│    ── 今日推荐职位 ────────────────────────────              │
│    ┌─────────────────────────────────────────────┐          │
│    │ 字节跳动 | 高级产品经理 | 30-50K | 北京       │          │
│    │ 匹配度: 85%  [查看详情] [一键投递]            │          │
│    └─────────────────────────────────────────────┘          │
│    ┌─────────────────────────────────────────────┐          │
│    │ 腾讯 | 前端开发工程师 | 25-45K | 深圳          │          │
│    │ 匹配度: 78%  [查看详情] [一键投递]            │          │
│    └─────────────────────────────────────────────┘          │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

#### 4.2.3 AI 优化向导界面

```
┌─────────────────────────────────────────────────────────────┐
│  ← 返回    AI 简历优化                                       │
│                                                             │
│  步骤 2/4  ──●──●──○──○──                                   │
│             上传  分析  优化  导出                            │
│                                                             │
│  ┌───────────────────────────────────────────────────────┐  │
│  │                                                       │  │
│  │            ✨ AI 正在分析你的简历...                    │  │
│  │                                                       │  │
│  │            ████████████████░░░░  72%                  │  │
│  │                                                       │  │
│  │            正在检查关键词匹配度...                      │  │
│  │                                                       │  │
│  └───────────────────────────────────────────────────────┘  │
│                                                             │
│  [取消]                                          [下一步 →] │
└─────────────────────────────────────────────────────────────┘
```

#### 4.2.4 投递看板界面

```
┌─────────────────────────────────────────────────────────────┐
│  我的投递                                                    │
│                                                             │
│  [看板] [列表]                              [+ 新增投递]     │
│                                                             │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐      │
│  │ 已投递    │ │ 面试中    │ │ Offer    │ │ 已结束    │      │
│  │   (8)    │ │   (3)    │ │   (1)    │ │   (5)    │      │
│  ├──────────┤ ├──────────┤ ├──────────┤ ├──────────┤      │
│  │┌────────┐│ │┌────────┐│ │┌────────┐│ │┌────────┐│      │
│  ││字节跳动 ││ ││阿里    ││ ││美团    ││ ││百度    ││      │
│  ││产品经理 ││ ││高级PM  ││ ││产品总监 ││ ││前端    ││      │
│  ││06-18   ││ ││面试    ││ ││15K-25K ││ ││已拒绝  ││      │
│  ││        ││ ││06-22   ││ ││        ││ ││        ││      │
│  │└────────┘│ │└────────┘│ │└────────┘│ │└────────┘│      │
│  │┌────────┐│ │          │ │          │ │          │      │
│  ││腾讯    ││ │          │ │          │ │          │      │
│  ││前端    ││ │          │ │          │ │          │      │
│  │└────────┘│ │          │ │          │ │          │      │
│  └──────────┘ └──────────┘ └──────────┘ └──────────┘      │
│                                                             │
│  💡 提示：拖拽卡片可以变更状态                               │
└─────────────────────────────────────────────────────────────┘
```

### 4.3 自动化部署流程

> **核心目标：用户无需任何技术背景，3 分钟内完成部署。**

#### 4.3.1 一键安装包设计

```
ResumePro-Commercial-Setup.exe (Windows) / .dmg (Mac) / .sh (Linux)
│
├── 内嵌组件:
│   ├── JDK 17 运行时（精简版，仅含必要模块）
│   ├── MySQL 8.0（嵌入式或便携式）
│   ├── Redis（便携式）
│   ├── Nginx（预配置）
│   ├── Spring Boot 应用 JAR
│   ├── Vue 3 前端静态文件
│   └── AI 模型预配置（平台共享 API）
│
├── 安装向导:
│   Step 1: 选择安装目录
│   Step 2: 设置管理员账号密码
│   Step 3: 选择端口（默认 8080，可改）
│   Step 4: [一键安装] → 自动完成全部配置
│   Step 5: 安装完成 → 自动打开浏览器
│
└── 安装后:
    ├── 桌面快捷方式（双击启动）
    ├── 开机自启动（可选）
    ├── 自动备份（每日凌晨）
    └── 自动更新（检查新版本提示）
```

#### 4.3.2 Docker Compose 一键部署（进阶选项）

```yaml
# docker-compose.yml — 商用版一键部署
# 用户只需执行: docker-compose up -d
version: '3.8'

services:
  # MySQL 数据库
  mysql:
    image: mysql:8.0
    container_name: resumepro-mysql
    environment:
      MYSQL_ROOT_PASSWORD: ${DB_ROOT_PASSWORD}
      MYSQL_DATABASE: resumepro
      MYSQL_USER: resumepro
      MYSQL_PASSWORD: ${DB_PASSWORD}
    volumes:
      - mysql_data:/var/lib/mysql
      - ./sql/init.sql:/docker-entrypoint-initdb.d/init.sql
    ports:
      - "3306:3306"
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost"]
      interval: 10s
      timeout: 5s
      retries: 5

  # Redis 缓存
  redis:
    image: redis:7-alpine
    container_name: resumepro-redis
    command: redis-server --requirepass ${REDIS_PASSWORD}
    volumes:
      - redis_data:/data
    ports:
      - "6379:6379"

  # Spring Boot 后端
  backend:
    image: resumepro/commercial-backend:latest
    container_name: resumepro-backend
    depends_on:
      mysql:
        condition: service_healthy
      redis:
        condition: service_started
    environment:
      SPRING_PROFILES_ACTIVE: commercial
      SPRING_DATASOURCE_URL: jdbc:mysql://mysql:3306/resumepro
      SPRING_DATASOURCE_USERNAME: resumepro
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD}
      SPRING_REDIS_HOST: redis
      SPRING_REDIS_PASSWORD: ${REDIS_PASSWORD}
      AI_API_PROVIDER: platform  # 平台托管 AI
      AI_API_KEY: ${PLATFORM_AI_KEY}  # 平台共享密钥
    ports:
      - "8081:8081"

  # Nginx + 前端
  frontend:
    image: resumepro/commercial-frontend:latest
    container_name: resumepro-frontend
    depends_on:
      - backend
    ports:
      - "80:80"
      - "443:443"
    volumes:
      - ./nginx.conf:/etc/nginx/nginx.conf
      - ./ssl:/etc/nginx/ssl

volumes:
  mysql_data:
  redis_data:
```

#### 4.3.3 部署向导脚本

```bash
#!/bin/bash
# install.sh — 商用版一键安装脚本
# 面向无技术背景用户，交互式引导

echo "============================================"
echo "   洁净简历 Pro - 商用版安装向导"
echo "============================================"

# Step 1: 检查环境
echo "[1/5] 检查系统环境..."
check_docker || auto_install_docker
echo "  ✓ 环境检查通过"

# Step 2: 配置
echo "[2/5] 配置系统..."
read -p "请设置管理员账号 (默认 admin): " ADMIN_USER
read -sp "请设置管理员密码: " ADMIN_PASS
echo ""
# 自动生成随机密码（如果用户不设置数据库密码）
DB_PASSWORD=$(generate_random_password)
REDIS_PASSWORD=$(generate_random_password)

# Step 3: 生成配置
echo "[3/5] 生成配置文件..."
generate_env_file "$ADMIN_USER" "$ADMIN_PASS" "$DB_PASSWORD" "$REDIS_PASSWORD"

# Step 4: 启动服务
echo "[4/5] 启动服务..."
docker-compose up -d
echo "  等待服务启动..."
wait_for_service "http://localhost:8081/api/health" 60

# Step 5: 完成
echo "[5/5] 安装完成！"
echo ""
echo "============================================"
echo "  系统已启动！请在浏览器访问："
echo "  http://localhost"
echo ""
echo "  管理员账号: $ADMIN_USER"
echo "  管理员密码: $ADMIN_PASS"
echo "============================================"
```

### 4.4 商用版功能清单

| 功能模块 | 功能点 | 说明 |
|---------|--------|------|
| **用户管理** | 注册/登录 | 手机号+验证码注册，极简流程 |
| | 找回密码 | 短信验证码重置 |
| | 个人信息 | 基础信息管理 |
| **简历管理** | 上传简历 | 支持 PDF/Word，拖拽上传 |
| | AI 优化 | 一键分析，向导式应用建议 |
| | 从零创建 | 问答式引导，AI 生成 |
| | 模板选择 | 8 套预设模板，一键切换 |
| | 导出 PDF | 一键导出，自动排版 |
| **投递追踪** | 新增投递 | 表单填写，极简输入 |
| | 看板管理 | 拖拽式状态管理 |
| | 提醒通知 | 站内 + 微信推送 |
| | 数据看板 | 可视化转化率/趋势 |
| **AI 能力** | 简历分析 | 平台托管，用户无需配置 |
| | 内容优化 | 平台托管 |
| | 职位推荐 | 基于简历自动匹配 |
| **系统** | 自动备份 | 每日自动备份 |
| | 自动更新 | 检测新版本提示 |
| | 一键恢复 | 备份恢复向导 |

### 4.5 商用版 AI 全托管设计

```
┌─────────────────────────────────────────────────────────────┐
│              商用版 AI 全托管架构                              │
│                                                             │
│  用户侧（无需感知）:                                          │
│  ┌─────────┐  点击"AI优化"  ┌──────────────┐               │
│  │ 用户界面 │───────────────→│ 平台 AI 服务  │               │
│  │         │←───────────────│              │               │
│  └─────────┘  返回优化结果   └──────┬───────┘               │
│                                      │                       │
│  平台侧（自动管理）:                  │                       │
│                              ┌───────▼───────┐               │
│                              │ AI 路由引擎    │               │
│                              │ ┌───────────┐ │               │
│                              │ │模型选择    │ │               │
│                              │ │(按任务类型)│ │               │
│                              │ └─────┬─────┘ │               │
│                              └───────┼───────┘               │
│                       ┌──────────────┼──────────────┐        │
│                       ▼              ▼              ▼        │
│                  ┌─────────┐  ┌─────────┐  ┌─────────┐      │
│                  │ GPT-4o  │  │ Claude  │  │ 通义千问 │      │
│                  │(复杂分析)│  │(内容生成)│  │(基础任务)│      │
│                  └─────────┘  └─────────┘  └─────────┘      │
│                                                             │
│  • 用户无需配置任何 API Key                                  │
│  • 模型选择由平台自动路由                                    │
│  • 成本由平台统一承担（通过订阅费覆盖）                       │
│  • 支持自动故障切换（主模型不可用 → 备用模型）                │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

---

## 5. 个人版设计方案

> **设计原则：功能灵活性、自定义程度最大化、求职辅助实用性。** 面向有一定技术能力、追求自定义的求职者。

### 5.1 设计理念

```
┌─────────────────────────────────────────────────────────────┐
│                   个人版设计理念                               │
│                                                             │
│   "给用户最大控制权，让 AI 工具真正为你所用"                   │
│                                                             │
│   ① 自定义模型  →  用户自行配置 AI 模型参数                   │
│   ② 自带密钥    →  用户管理自己的 API Key                     │
│   ③ 灵活工具    →  简历修改/优化辅助工具集                    │
│   ④ 高效投递    →  多平台适配 + 状态跟踪                     │
│   ⑤ 智能筛选    →  工作机会匹配与筛选系统                     │
│                                                             │
└─────────────────────────────────────────────────────────────┘
```

### 5.2 用户界面设计

#### 5.2.1 界面布局原则

| 原则 | 说明 |
|------|------|
| 信息密度高 | 一页展示更多功能与数据，减少跳转 |
| 配置面板化 | 左侧导航 + 右侧配置面板的 IDE 风格 |
| 快捷操作 | 支持快捷键、命令面板（Ctrl+K） |
| 实时反馈 | 配置变更实时预览效果 |
| 数据驱动 | 图表/表格为主，辅助决策 |

#### 5.2.2 主界面布局

```
┌─────────────────────────────────────────────────────────────────────┐
│  ResumePro Personal    [Ctrl+K 命令面板]              [⚙ 设置] [👤] │
├──────────┬──────────────────────────────────────────────────────────┤
│          │                                                          │
│  导航栏   │                    主工作区                               │
│          │                                                          │
│ 📄 简历   │  ┌────────────────────────┬──────────────────────────┐  │
│   ├ 管理  │  │   简历编辑器            │   AI 辅助面板             │  │
│   ├ 优化  │  │                        │                          │  │
│   ├ 创建  │  │  张三 - 前端工程师       │  当前模型: GPT-4o ▼      │  │
│   └ 模板  │  │  ─────────────────      │  Temperature: 0.7 ──○──  │  │
│          │  │                        │  Max Tokens: 2000         │  │
│ 📮 投递   │  │  工作经历               │                          │  │
│   ├ 看板  │  │  字节跳动 | 高级前端     │  ┌────────────────────┐  │  │
│   ├ 列表  │  │  2022.07 - 至今        │  │ AI 建议:              │  │
│   └ 分析  │  │  • 主导前端架构升级...  │  │                      │  │  │
│          │  │  • 推动组件库建设...    │  │ ⚠ 量化建议:           │  │
│ 🔍 找工作 │  │  • 优化首屏渲染... ←   │  │ "主导前端架构升级"     │  │
│   ├ 推荐  │  │                        │  │ 缺少量化数据           │  │
│   ├ 筛选  │  │  [选中段落右键菜单]     │  │                      │  │
│   └ 收藏  │  │  → AI 优化此段          │  │ [一键优化] [AI重写]   │  │
│          │  │  → AI 扩写此段          │  │                      │  │
│ ⚙ 配置   │  │  → AI 缩写此段          │  └────────────────────┘  │  │
│   ├ 模型  │  │  → 翻译为英文          │                          │  │
│   ├ API  │  │                        │  API Key: sk-****x9f2    │  │
│   └ 偏好  │  │                        │  状态: ● 已连接           │  │
│          │  └────────────────────────┴──────────────────────────┘  │
│ 📊 数据   │                                                          │
│          │                                                          │
└──────────┴──────────────────────────────────────────────────────────┘
```

### 5.3 模型参数配置

#### 5.3.1 配置界面

```
┌──────────────────────────────────────────────────────────────────┐
│  模型配置                                                        │
├──────────────────────────────────────────────────────────────────┤
│                                                                  │
│  ── AI 模型提供商 ──                                             │
│  ◉ OpenAI    ○ Anthropic    ○ 通义千问    ○ 自定义              │
│                                                                  │
│  ── 模型选择 ──                                                  │
│  模型: [GPT-4o              ▼]                                   │
│  备用模型: [GPT-4o-mini     ▼]  (主模型不可用时自动切换)         │
│                                                                  │
│  ── 生成参数 ──                                                  │
│                                                                  │
│  Temperature (创造性)                                            │
│  0.0 ────●────────────────── 1.0    当前: 0.3                    │
│  说明: 值越低输出越稳定，值越高越有创造性。简历优化建议 0.2-0.5  │
│                                                                  │
│  Max Tokens (最大长度)                                           │
│  [2000    ]                                                      │
│                                                                  │
│  Top P (核采样)                                                  │
│  0.0 ──────────●────────── 1.0    当前: 0.9                      │
│                                                                  │
│  Frequency Penalty (频率惩罚)                                    │
│  0.0 ────●────────────────── 2.0    当前: 0.0                    │
│                                                                  │
│  ── 高级配置 ──                                                  │
│  ☑ 启用流式输出 (打字机效果，体验更好)                           │
│  ☑ 启用上下文记忆 (保留最近 3 轮对话)                            │
│  ☐ 启用函数调用 (Function Calling)                               │
│  ☑ 自动重试 (失败时重试 2 次)                                    │
│                                                                  │
│  ── 自定义系统提示词 ──                                          │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │ 你是一位资深简历顾问，专注于互联网行业。                  │   │
│  │ 请使用 STAR 法则分析工作经历，并给出量化建议。            │   │
│  │ 输出格式要求: JSON                                       │   │
│  └──────────────────────────────────────────────────────────┘   │
│  [恢复默认]                                      [保存配置]     │
│                                                                  │
│  ── 连接测试 ──                                                  │
│  [测试连接]    状态: ● 连接成功    延迟: 320ms                    │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘
```

#### 5.3.2 后端配置存储设计

```java
/**
 * 个人版模型配置实体
 */
@Data
@TableName("personal_model_config")
public class PersonalModelConfig {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String userId;          // 用户ID
    private String provider;        // 提供商: openai/anthropic/qwen/custom
    private String modelName;       // 模型名: gpt-4o
    private String fallbackModel;   // 备用模型
    private Double temperature;     // 温度参数
    private Integer maxTokens;      // 最大token
    private Double topP;            // 核采样
    private Double frequencyPenalty;// 频率惩罚
    private Boolean streamOutput;   // 流式输出
    private Boolean contextMemory;  // 上下文记忆
    private Integer memoryRounds;   // 记忆轮数
    private Boolean autoRetry;      // 自动重试
    private Integer retryCount;     // 重试次数
    private String systemPrompt;    // 自定义系统提示词
    private String customEndpoint;  // 自定义API端点(兼容OpenAI格式的第三方)
    private LocalDateTime updatedAt;
}
```

### 5.4 API 密钥管理

#### 5.4.1 密钥管理界面

```
┌──────────────────────────────────────────────────────────────────┐
│  API 密钥管理                                                    │
├──────────────────────────────────────────────────────────────────┤
│                                                                  │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ + 添加 API 密钥                                             │ │
│  └────────────────────────────────────────────────────────────┘ │
│                                                                  │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ ● OpenAI - sk-****x9f2                      [默认]         │ │
│  │   添加时间: 2026-06-10    最后使用: 2小时前                  │ │
│  │   余额估算: $45.20                                           │ │
│  │   [测试] [编辑] [设为默认] [删除]                            │ │
│  └────────────────────────────────────────────────────────────┘ │
│                                                                  │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ ○ Anthropic - sk-ant-****m3k7                              │ │
│  │   添加时间: 2026-06-15    最后使用: 未使用                    │ │
│  │   [测试] [编辑] [设为默认] [删除]                            │ │
│  └────────────────────────────────────────────────────────────┘ │
│                                                                  │
│  ── 安全提示 ──                                                  │
│  • 密钥使用 AES-256-GCM 加密存储，即使数据库泄露也无法解密       │
│  • 密钥仅在前端显示一次，之后仅显示掩码                          │
│  • 建议定期轮转密钥，删除不再使用的密钥                          │
│  • 系统不会将密钥发送到任何第三方服务器                          │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘
```

#### 5.4.2 密钥安全存储

```java
/**
 * API 密钥服务
 * 密钥使用 AES-256-GCM 加密后存储，使用时解密
 */
@Service
public class ApiKeyService {

    @Autowired
    private AesEncryptionService encryptionService;

    @Autowired
    private ApiKeyMapper apiKeyMapper;

    /**
     * 添加 API Key
     * 密钥加密后存储，明文不落库
     */
    public ApiKeyVO addApiKey(String userId, ApiKeyDTO dto) {
        ApiKey entity = new ApiKey();
        entity.setUserId(userId);
        entity.setProvider(dto.getProvider());
        // 加密密钥
        entity.setEncryptedKey(encryptionService.encrypt(dto.getApiKey()));
        // 生成密钥指纹（用于展示掩码，不可逆）
        entity.setKeyFingerprint(maskApiKey(dto.getApiKey()));
        entity.setIsDefault(checkAndSetDefault(userId));
        apiKeyMapper.insert(entity);

        // 返回时包含完整密钥（仅此一次）
        ApiKeyVO vo = convertToVO(entity);
        vo.setFullKey(dto.getApiKey()); // 前端展示一次后清除
        return vo;
    }

    /**
     * 获取解密后的密钥（仅内部调用，不暴露给前端）
     */
    @InternalOnly
    public String getDecryptedKey(String userId, String keyId) {
        ApiKey entity = apiKeyMapper.selectById(keyId);
        // 数据级权限校验：确保密钥属于当前用户
        if (!entity.getUserId().equals(userId)) {
            throw new AccessDeniedException("无权访问此密钥");
        }
        return encryptionService.decrypt(entity.getEncryptedKey());
    }
}
```

### 5.5 简历修改与优化辅助工具

#### 5.5.1 工具集总览

| 工具 | 功能 | 使用场景 |
|------|------|---------|
| AI 全文分析 | 整体评分 + 逐条建议 | 简历完成后的全面检查 |
| AI 段落重写 | 选中段落 → AI 重写 | 对某段经历不满意 |
| AI 扩写 | 选中简短内容 → AI 扩展丰富 | 经历描述过于简单 |
| AI 缩写 | 选中冗长内容 → AI 精简 | 简历超长需要压缩 |
| AI 翻译 | 中文简历 → 英文简历 | 外企求职 |
| 关键词高亮 | 对比 JD → 高亮匹配/缺失关键词 | 针对 JD 优化 |
| 量化建议 | 识别缺少数据的描述 → 建议量化 | 提升说服力 |
| 动词替换 | 弱动词 → 强动词建议 | 表达力提升 |
| 格式检查 | ATS 兼容性/长度/一致性 | 投递前检查 |
| 历史版本对比 | 对比两个版本的差异 | 追踪修改历史 |

#### 5.5.2 编辑器交互设计

```
┌──────────────────────────────────────────────────────────────────┐
│  简历编辑器                                          [预览] [导出]│
├──────────────────────────────────────────────────────────────────┤
│                                                                  │
│  张三                                                            │
│  前端工程师 | 北京 | 5年经验                                      │
│  ─────────────────────────────────────────────                   │
│                                                                  │
│  工作经历                                                        │
│  ┌────────────────────────────────────────────────────────┐     │
│  │ 字节跳动 | 高级前端工程师 | 2022.07 - 至今             │     │
│  │                                                        │     │
│  │ • 主导前端架构升级，从 jQuery 迁移到 React 18         │     │
│  │   └─ 右键菜单 ──────────────────────────┐             │     │
│  │      ├ ✨ AI 优化此段                    │             │     │
│  │      ├ 📝 AI 扩写                        │             │     │
│  │      ├ ✂️ AI 缩写                        │             │     │
│  │      ├ 🔢 添加量化数据                    │             │     │
│  │      ├ 💪 替换强动词                      │             │
│  │      ├ 🌐 翻译为英文                      │             │
│  │      └ 📊 对比 JD 关键词                  │             │
│  │                                                        │     │
│  │ • 推动组件库建设，封装 30+ 复用组件                    │     │
│  │ • 优化首屏渲染，FCP 从 3.2s 降至 1.1s                  │     │
│  └────────────────────────────────────────────────────────┘     │
│                                                                  │
│  ── AI 建议浮窗（选中段落时显示）──                              │
│  ┌────────────────────────────────────────────────────────┐     │
│  │ ⚠ 量化建议                                              │     │
│  │                                                        │     │
│  │ 原文: "主导前端架构升级，从 jQuery 迁移到 React 18"    │     │
│  │                                                        │     │
│  │ 建议: 补充迁移后的量化成果，例如:                       │     │
│  │ "主导前端架构升级，从 jQuery 迁移到 React 18，          │     │
│  │  页面加载性能提升 40%，开发效率提升 30%"                │     │
│  │                                                        │     │
│  │ [应用建议] [AI 重写] [忽略]                             │     │
│  └────────────────────────────────────────────────────────┘     │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘
```

### 5.6 简历投递功能

#### 5.6.1 投递流程设计

```
┌─────────────────────────────────────────────────────────────────┐
│                      简历投递完整流程                              │
│                                                                 │
│  ┌──────────┐                                                   │
│  │ 发现职位  │ ← 职位筛选系统推荐 / 手动添加                      │
│  └────┬─────┘                                                   │
│       ▼                                                         │
│  ┌──────────────┐    不匹配    ┌──────────────┐                │
│  │ 简历匹配检查  │────────────→│ AI 针对性优化  │                │
│  │ (JD vs 简历)  │             │ (一键适配)    │                │
│  └────┬─────────┘             └──────┬───────┘                │
│       │ 匹配                           │                        │
│       ▼                                ▼                        │
│  ┌──────────────┐←────────────────────┘                        │
│  │ 选择投递方式  │                                              │
│  └────┬─────────┘                                              │
│       │                                                        │
│       ├──→ 方式A: 平台直投 (支持的招聘平台 API 直连)             │
│       │                                                        │
│       ├──→ 方式B: 跳转投递 (打开招聘网站原链接，自动填充)        │
│       │                                                        │
│       └──→ 方式C: 手动记录 (用户自行投递后记录)                  │
│              │                                                  │
│              ▼                                                  │
│  ┌──────────────┐                                              │
│  │ 投递记录入库  │                                              │
│  │ + 自动跟踪    │                                              │
│  └────┬─────────┘                                              │
│       ▼                                                        │
│  ┌──────────────┐                                              │
│  │ 状态自动追踪  │                                              │
│  │ (定时轮询/    │                                              │
│  │  邮件解析/    │                                              │
│  │  手动更新)    │                                              │
│  └────┬─────────┘                                              │
│       ▼                                                        │
│  ┌──────────────┐                                              │
│  │ 提醒与跟进    │                                              │
│  │ (面试提醒/    │                                              │
│  │  跟进建议/    │                                              │
│  │  Offer比较)   │                                              │
│  └──────────────┘                                              │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

#### 5.6.2 多平台适配机制

```java
/**
 * 多平台投递适配器
 * 支持主流招聘平台的投递与状态同步
 */
public interface PlatformAdapter {

    /** 获取平台名称 */
    String getPlatformName();

    /** 检查平台是否可用（API权限/登录状态） */
    boolean isAvailable(String userId);

    /** 直投简历到平台 */
    DeliveryResult deliver(String userId, DeliveryRequest request);

    /** 查询投递状态 */
    ApplicationStatus queryStatus(String userId, String applicationId);

    /** 获取职位列表 */
    List<JobInfo> searchJobs(String userId, JobSearchCriteria criteria);
}

// 已实现的适配器
@Component
public class BossDirectAdapter implements PlatformAdapter { ... }    // BOSS直聘

@Component
public class LagouAdapter implements PlatformAdapter { ... }         // 拉勾

@Component
public class LiepinAdapter implements PlatformAdapter { ... }        // 猎聘

@Component
public class ZhilianAdapter implements PlatformAdapter { ... }       // 智联招聘

@Component
public class ManualAdapter implements PlatformAdapter { ... }        // 手动记录
```

**多平台适配策略表**：

| 平台 | 投递方式 | 状态同步 | 说明 |
|------|---------|---------|------|
| BOSS直聘 | 跳转+自动填充 | 手动更新 | 浏览器扩展辅助填充 |
| 拉勾网 | 跳转+自动填充 | 手动更新 | 浏览器扩展辅助填充 |
| 猎聘 | 跳转+自动填充 | 手动更新 | 浏览器扩展辅助填充 |
| 智联招聘 | 跳转+自动填充 | 手动更新 | 浏览器扩展辅助填充 |
| 企业官网 | 跳转 | 手动更新 | 仅记录，不自动填充 |
| 内推 | 手动记录 | 手动更新 | 记录内推人信息 |
| 通用 | 手动记录 | 手动更新 | 兜底方案 |

#### 5.6.3 投递状态跟踪

```
┌─────────────────────────────────────────────────────────────────┐
│                    投递状态流转图                                  │
│                                                                 │
│  ┌────────┐     ┌────────┐     ┌────────┐     ┌────────┐      │
│  │ 待投递  │────→│ 已投递  │────→│ 已查看  │────→│ 笔试   │      │
│  └────────┘     └────┬───┘     └────┬───┘     └───┬────┘      │
│                      │              │              │            │
│                      │              │              ▼            │
│                      │              │        ┌────────┐         │
│                      │              │        │ 面试中  │         │
│                      │              │        └───┬────┘         │
│                      │              │            │              │
│                      │              │     ┌──────┴──────┐       │
│                      │              │     ▼             ▼       │
│                      │              │  ┌──────┐   ┌────────┐   │
│                      │              │  │ Offer │   │ 已拒绝  │   │
│                      │              │  └──┬───┘   └────────┘   │
│                      │              │     │                     │
│                      │              │     ▼                     │
│                      ▼              ▼  ┌────────┐              │
│                   ┌────────┐    ┌────────┐│ 已入职 │              │
│                   │ 已过期  │    │ 已拒绝  │└────────┘              │
│                   └────────┘    └────────┘                        │
│                                                                 │
│  状态自动检测方式:                                                │
│  1. 邮件解析: 监控求职邮箱，自动解析面试邀请/拒绝邮件              │
│  2. 平台轮询: 定时查询支持 API 的平台状态                         │
│  3. 浏览器扩展: 检测招聘网页状态变化                               │
│  4. 手动更新: 用户手动拖拽变更状态                                │
│                                                                 │
│  每次状态变更记录时间线:                                          │
│  2026-06-18 10:00  已投递                                       │
│  2026-06-19 14:30  已查看 (BOSS直聘显示HR已读)                   │
│  2026-06-20 09:15  面试中 (收到面试邮件)                         │
│  2026-06-22 14:00  面试完成                                      │
│  2026-06-25 11:00  Offer (收到Offer邮件)                         │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

#### 5.6.4 投递数据看板

```
┌──────────────────────────────────────────────────────────────────┐
│  投递数据分析                                    [近30天 ▼]       │
├──────────┬──────────┬──────────┬───────────────────────────────┤
│ 总投递    │ 面试率    │ Offer率  │ 平均响应时间                   │
│   45     │ 26.7%    │ 4.4%    │   5.2天                       │
├──────────┴──────────┴──────────┴───────────────────────────────┤
│                                                                  │
│  转化漏斗                                                        │
│  ┌────────────────────────────────────────────────────────┐     │
│  │ ████████████████████████████████  45 投递               │     │
│  │ █████████                          12 已查看 (26.7%)    │     │
│  │ ██████                             8  面试 (17.8%)      │     │
│  │ ██                                 2  Offer (4.4%)      │     │
│  └────────────────────────────────────────────────────────┘     │
│                                                                  │
│  ┌──────────────────────┐  ┌──────────────────────┐             │
│  │ 渠道效果对比          │  │ 周投递趋势            │             │
│  │                      │  │                      │             │
│  │ BOSS直聘  33% ████  │  │    /\                │             │
│  │ 内推      60% ██████│  │   /  \    /\         │             │
│  │ 猎聘      20% ██    │  │  /    \  /  \  /     │             │
│  │ 拉勾      15% █     │  │ /      \/    \/      │             │
│  └──────────────────────┘  └──────────────────────┘             │
│                                                                  │
│  ┌──────────────────────┐  ┌──────────────────────┐             │
│  │ 职位类别分布          │  │ 薪资范围分布          │             │
│  │ 技术 45%  ████████   │  │ 15-25K  40% ████████│             │
│  │ 产品 25%  ████       │  │ 25-35K  30% █████   │             │
│  │ 设计 15%  ██         │  │ 35-50K  20% ███     │             │
│  │ 运营 15%  ██         │  │ 50K+    10% █       │             │
│  └──────────────────────┘  └──────────────────────┘             │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘
```

### 5.7 工作机会筛选系统

#### 5.7.1 筛选流程

```
┌─────────────────────────────────────────────────────────────────┐
│                   工作机会筛选系统流程                              │
│                                                                 │
│  ┌──────────┐                                                   │
│  │ 用户简历  │──→ 提取技能标签/经验/偏好                          │
│  └──────────┘                                                   │
│       │ +                                                        │
│  ┌──────────┐                                                   │
│  │ 用户偏好  │──→ 期望薪资/城市/公司规模/行业/远程                 │
│  │ 设置      │                                                   │
│  └──────────┘                                                   │
│       │                                                         │
│       ▼                                                         │
│  ┌──────────────┐                                              │
│  │ 多源职位聚合  │                                              │
│  │ BOSS/拉勾/   │──→ 定时抓取 + API 获取                        │
│  │ 猎聘/智联    │                                              │
│  └──────┬───────┘                                              │
│         ▼                                                       │
│  ┌──────────────┐                                              │
│  │ AI 智能筛选   │                                              │
│  │              │                                              │
│  │ ① JD解析     │──→ 提取岗位要求/技能/薪资/地点                  │
│  │ ② 匹配度计算  │──→ 简历 vs JD 关键词+语义匹配                  │
│  │ ③ 偏好过滤    │──→ 按用户偏好筛选                             │
│  │ ④ 质量评分    │──→ 排除垃圾岗位/虚假招聘                      │
│  │ ⑤ 排序推荐    │──→ 综合匹配度+薪资+公司评分排序                │
│  └──────┬───────┘                                              │
│         ▼                                                       │
│  ┌──────────────┐                                              │
│  │ 推荐结果展示  │                                              │
│  │              │                                              │
│  │ • 匹配度评分  │                                              │
│  │ • 匹配/缺失   │                                              │
│  │   技能高亮    │                                              │
│  │ • 一键投递    │                                              │
│  │ • 收藏/忽略   │                                              │
│  └──────────────┘                                              │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

#### 5.7.2 筛选规则配置

```
┌──────────────────────────────────────────────────────────────────┐
│  职位筛选规则配置                                                │
├──────────────────────────────────────────────────────────────────┤
│                                                                  │
│  ── 基本条件 ──                                                  │
│  期望城市:    [北京] [上海] [深圳] [+]                           │
│  期望薪资:    [20K] ─── [40K]                                   │
│  工作经验:    [3-5年]                                           │
│  学历要求:    [本科及以上 ▼]                                     │
│  公司规模:    ☑ 不限  ☐ 100人+  ☐ 500人+  ☐ 1000人+           │
│  融资阶段:    ☑ 不限  ☐ 已上市  ☐ C轮+  ☐ B轮+                │
│                                                                  │
│  ── 智能过滤 ──                                                  │
│  ☑ 过滤外包公司 (识别外包特征关键词)                             │
│  ☑ 过滤培训贷公司 (黑名单匹配)                                   │
│  ☑ 过滤薪资虚高职位 (同岗位市场薪资偏离 >50%)                    │
│  ☑ 过滤重复职位 (同一公司相似岗位去重)                           │
│  ☐ 仅显示急聘岗位 (HR近期活跃)                                   │
│                                                                  │
│  ── AI 匹配设置 ──                                               │
│  最低匹配度: 60% ────●──────── 100%   (低于此值的职位不展示)     │
│  匹配维度权重:                                                   │
│    技能匹配:  ────●────── 40%                                    │
│    经验匹配:  ───●─────── 30%                                    │
│    行业匹配:  ──●──────── 20%                                    │
│    地点匹配:  ─●───────── 10%                                    │
│                                                                  │
│  ── 排序方式 ──                                                  │
│  ◉ 综合推荐 (匹配度 + 薪资 + 公司评分)                           │
│  ○ 匹配度优先                                                    │
│  ○ 薪资优先                                                      │
│  ○ 最新发布                                                      │
│                                                                  │
│                                              [保存] [重置]       │
└──────────────────────────────────────────────────────────────────┘
```

#### 5.7.3 推荐结果展示

```
┌──────────────────────────────────────────────────────────────────┐
│  推荐职位 (共 23 个匹配)                         [刷新] [筛选]   │
├──────────────────────────────────────────────────────────────────┤
│                                                                  │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ 字节跳动 | 高级前端工程师                    匹配度: 92% 🔥 │ │
│  │ 北京 · 5-7年 · 本科 · 30-50K · 上市公司                    │ │
│  │                                                            │ │
│  │ 技能匹配:                                                  │ │
│  │ ✅ React  ✅ TypeScript  ✅ Webpack  ✅ Node.js            │ │
│  │ ⚠️ 缺少: Rust (加分项)                                     │ │
│  │                                                            │ │
│  │ 发布时间: 2小时前    HR活跃度: 今日在线                     │ │
│  │                                                            │ │
│  │ [查看详情] [一键投递] [收藏] [忽略] [AI生成针对性简历]      │ │
│  └────────────────────────────────────────────────────────────┘ │
│                                                                  │
│  ┌────────────────────────────────────────────────────────────┐ │
│  │ 腾讯 | 前端开发工程师                        匹配度: 85%     │ │
│  │ 深圳 · 3-5年 · 本科 · 25-45K · 上市公司                    │ │
│  │                                                            │ │
│  │ 技能匹配:                                                  │ │
│  │ ✅ Vue  ✅ React  ✅ TypeScript  ⚠️ 缺少: Flutter          │ │
│  │                                                            │ │
│  │ 发布时间: 5小时前    HR活跃度: 3天内活跃                    │ │
│  │                                                            │ │
│  │ [查看详情] [一键投递] [收藏] [忽略] [AI生成针对性简历]      │ │
│  └────────────────────────────────────────────────────────────┘ │
│                                                                  │
└──────────────────────────────────────────────────────────────────┘
```

### 5.8 个人版功能清单

| 功能模块 | 功能点 | 说明 |
|---------|--------|------|
| **模型配置** | 提供商选择 | OpenAI/Anthropic/通义/自定义 |
| | 模型选择 | 主模型 + 备用模型 |
| | 参数调节 | Temperature/TopP/MaxTokens等 |
| | 自定义提示词 | 用户可编辑系统提示词 |
| | 自定义端点 | 兼容 OpenAI 格式的第三方 API |
| | 连接测试 | 实时测试模型连通性 |
| **API 密钥** | 多密钥管理 | 添加/编辑/删除/设默认 |
| | 加密存储 | AES-256-GCM 加密 |
| | 余额查询 | 查询 API 余额（支持的提供商） |
| | 使用统计 | 统计各密钥使用量与费用 |
| **简历工具** | AI 全文分析 | 多维度评分+建议 |
| | AI 段落重写 | 选中段落 AI 重写 |
| | AI 扩写/缩写 | 内容扩展/精简 |
| | AI 翻译 | 中英文互译 |
| | 关键词高亮 | JD 匹配高亮 |
| | 量化建议 | 识别缺少数据的描述 |
| | 动词替换 | 弱动词→强动词 |
| | 格式检查 | ATS 兼容性检测 |
| | 版本对比 | 历史版本 Diff |
| **投递功能** | 多平台适配 | BOSS/拉勾/猎聘/智联 |
| | 一键投递 | 跳转+自动填充 |
| | 状态跟踪 | 邮件解析/平台轮询/手动 |
| | 投递看板 | 拖拽式状态管理 |
| | 数据分析 | 转化漏斗/渠道对比/趋势 |
| | 提醒通知 | 面试/跟进/Offer截止 |
| **职位筛选** | 多源聚合 | 多平台职位聚合 |
| | AI 匹配 | 简历 vs JD 语义匹配 |
| | 偏好过滤 | 城市/薪资/规模/行业 |
| | 智能过滤 | 外包/培训贷/虚假薪资 |
| | 排序推荐 | 多维度加权排序 |
| | 收藏管理 | 收藏/忽略/备注 |

---

## 6. 两版核心差异对比

### 6.1 核心差异总览

```
┌─────────────────────────────────────────────────────────────────┐
│                    两版核心差异对比图                              │
│                                                                 │
│         商用版                          个人版                    │
│    ┌──────────────┐              ┌──────────────────┐          │
│    │  零门槛体验    │              │  功能灵活性       │          │
│    │              │              │                  │          │
│    │ • 一键安装    │              │ • 手动部署        │          │
│    │ • 向导式操作  │     VS      │ • IDE 风格界面    │          │
│    │ • AI 全托管   │              │ • 自定义模型参数  │          │
│    │ • 自动化运维  │              │ • 自带 API Key    │          │
│    │ • 极简 UI     │              │ • 密集功能面板    │          │
│    │              │              │                  │          │
│    │ 系统稳定性    │              │ 求职辅助实用性    │          │
│    └──────────────┘              └──────────────────┘          │
│                                                                 │
│  共享核心:                                                       │
│  • Vue 3 + Spring Boot + MySQL 技术栈                           │
│  • 完整安全设计（5层防御体系）                                    │
│  • 简历管理 + AI 优化 + 投递追踪基础能力                          │
│  • 数据加密 + 权限控制 + 审计日志                                 │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

### 6.2 详细差异对比表

| 对比维度 | 商用版 | 个人版 |
|---------|--------|--------|
| **目标用户** | 无编程基础、不会部署的普通用户 | 有技术能力、追求自定义的求职者 |
| **设计哲学** | 极致简化，零门槛 | 功能灵活，最大控制权 |
| **部署方式** | 一键安装包 / Docker Compose | 手动部署，支持深度定制 |
| **UI 框架** | Element Plus（简洁温和） | Ant Design Vue（功能密集） |
| **界面风格** | 向导式、大按钮、单页聚焦 | IDE 风格、配置面板、信息密集 |
| **AI 模型** | 平台预置，全托管 | 用户自行配置模型和参数 |
| **API 密钥** | 平台统一管理 | 用户自行添加和管理 |
| **模型参数** | 不可调（平台优化默认值） | 完全可调（Temperature/TopP等） |
| **系统提示词** | 固定（平台维护） | 用户可自定义 |
| **简历优化** | 向导式一键优化 | 工具集（重写/扩写/缩写/翻译） |
| **投递方式** | 手动记录为主 | 多平台适配+自动填充 |
| **状态跟踪** | 手动更新 | 邮件解析+平台轮询+手动 |
| **职位推荐** | 平台推荐（基础） | AI 智能筛选（高级） |
| **数据看板** | 基础统计 | 多维度深度分析 |
| **备份恢复** | 自动备份+一键恢复 | 手动备份（用户自行管理） |
| **更新方式** | 自动检查+提示更新 | 手动下载更新 |
| **安全级别** | 等保二级合规 | 标准安全（同 5 层防御） |
| **多因素认证** | 支持短信验证 | 可选 |
| **费用模式** | 订阅制（平台承担 AI 成本） | 自付 API 费用 |
| **技术支持** | 官方客服支持 | 社区支持 |

### 6.3 功能矩阵对比

| 功能 | 商用版 | 个人版 | 说明 |
|------|--------|--------|------|
| 用户注册登录 | ✅ | ✅ | 共有 |
| 手机号验证码 | ✅ 强制 | ☐ 可选 | 商用版安全要求更高 |
| 上传简历 | ✅ | ✅ | 共有 |
| AI 简历分析 | ✅ 一键式 | ✅ 可配置 | 个人版可调模型参数 |
| AI 段落重写 | ❌ | ✅ | 个人版独有 |
| AI 扩写/缩写 | ❌ | ✅ | 个人版独有 |
| AI 翻译 | ❌ | ✅ | 个人版独有 |
| 模型参数配置 | ❌ | ✅ | 个人版独有 |
| API 密钥管理 | ❌ | ✅ | 个人版独有 |
| 自定义提示词 | ❌ | ✅ | 个人版独有 |
| 模板选择 | ✅ 8套预设 | ✅ 8套+自定义 | 个人版支持自定义模板 |
| 从零创建简历 | ✅ 向导式 | ✅ 表单式 | 交互方式不同 |
| 投递记录 | ✅ | ✅ | 共有 |
| 多平台直投 | ❌ | ✅ | 个人版独有 |
| 状态自动跟踪 | ❌ | ✅ | 个人版独有（邮件解析） |
| 投递看板 | ✅ 基础 | ✅ 高级 | 个人版功能更丰富 |
| 数据看板 | ✅ 基础 | ✅ 深度 | 个人版分析维度更多 |
| 职位推荐 | ✅ 基础 | ✅ AI筛选 | 个人版匹配更精准 |
| 职位筛选规则 | ❌ | ✅ | 个人版独有 |
| 提醒通知 | ✅ 站内+微信 | ✅ 站内+邮件 | 通知渠道不同 |
| 自动备份 | ✅ | ❌ | 商用版独有 |
| 自动更新 | ✅ | ❌ | 商用版独有 |
| 一键安装 | ✅ | ❌ | 商用版独有 |
| 多因素认证 | ✅ | ☐ | 商用版安全要求更高 |
| 审计日志 | ✅ | ✅ | 共有（安全核心） |

### 6.4 后端版本区分机制

```java
/**
 * 版本区分通过 Spring Profile + 注解实现
 * 同一套代码，通过配置开关控制功能可见性
 */

// application-commercial.yml (商用版配置)
resumepro:
  edition: commercial
  features:
    ai-managed: true              # AI 全托管
    model-config: false           # 禁用模型配置
    api-key-management: false     # 禁用 API Key 管理
    multi-platform: false         # 禁用多平台直投
    auto-backup: true             # 启用自动备份
    auto-update: true             # 启用自动更新
    mfa-required: true            # 强制多因素认证

// application-personal.yml (个人版配置)
resumepro:
  edition: personal
  features:
    ai-managed: false             # 用户自管 AI
    model-config: true            # 启用模型配置
    api-key-management: true      # 启用 API Key 管理
    multi-platform: true          # 启用多平台直投
    auto-backup: false            # 手动备份
    auto-update: false            # 手动更新
    mfa-required: false           # 可选 MFA

// 功能开关注解
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnProperty(name = "resumepro.features.model-config", havingValue = "true")
public @interface RequiresPersonalEdition {
}

// 使用示例
@RestController
@RequestMapping("/api/personal/model")
@RequiresPersonalEdition  // 仅个人版可访问
public class ModelConfigController { ... }
```

---

## 7. 数据库设计

### 7.1 ER 关系总览

```
┌──────────┐     1:N     ┌──────────┐     1:N     ┌──────────────┐
│  users   │────────────→│ resumes  │────────────→│resume_versions│
└──────────┘             └────┬─────┘             └──────────────┘
     │ 1:N                     │ 1:N
     │                         ▼
     │                    ┌──────────────┐
     │                    │ai_analyses   │
     │                    └──────────────┘
     │ 1:N
     ├──────────────→ ┌──────────────────┐  N:1  ┌──────────┐
     │                 │applications      │←──────│ resumes  │
     │                 └────┬─────────────┘       └──────────┘
     │                      │ 1:N
     │                      ▼
     │                 ┌──────────────────┐
     │                 │status_histories  │
     │                 └──────────────────┘
     │
     ├──────────────→ ┌──────────────────┐     ┌──────────────┐
     │ 1:N             │api_keys (个人版)  │     │ model_configs│
     │                 └──────────────────┘     │ (个人版)     │
     │                                          └──────────────┘
     ├──────────────→ ┌──────────────────┐     ┌──────────────┐
     │ 1:N             │job_favorites     │     │ templates    │
     │                 └──────────────────┘     └──────────────┘
     │
     └──────────────→ ┌──────────────────┐
      1:N              │audit_logs        │
                      └──────────────────┘
```

### 7.2 核心表结构

#### 7.2.1 users — 用户表

```sql
CREATE TABLE users (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  uuid              VARCHAR(36) UNIQUE NOT NULL COMMENT '用户UUID',
  phone             VARCHAR(20) UNIQUE COMMENT '手机号(AES加密)',
  email             VARCHAR(255) UNIQUE COMMENT '邮箱(AES加密)',
  password_hash     VARCHAR(255) NOT NULL COMMENT 'BCrypt+Pepper哈希',
  name              VARCHAR(100) NOT NULL COMMENT '用户名',
  avatar_url        VARCHAR(500) COMMENT '头像URL',
  edition           VARCHAR(20) NOT NULL DEFAULT 'commercial' COMMENT '版本: commercial/personal',
  subscription_tier VARCHAR(20) DEFAULT 'free' COMMENT '订阅等级',
  subscription_expires_at DATETIME COMMENT '订阅过期时间',
  mfa_enabled       BOOLEAN DEFAULT FALSE COMMENT '是否开启多因素认证',
  mfa_secret        VARCHAR(255) COMMENT 'MFA密钥(AES加密)',
  status            VARCHAR(20) DEFAULT 'active' COMMENT '状态: active/disabled/locked',
  last_login_at     DATETIME COMMENT '最后登录时间',
  last_login_ip     VARCHAR(45) COMMENT '最后登录IP',
  created_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_phone (phone),
  INDEX idx_email (email),
  INDEX idx_edition (edition)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';
```

#### 7.2.2 resumes — 简历表

```sql
CREATE TABLE resumes (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  uuid              VARCHAR(36) UNIQUE NOT NULL,
  user_id           BIGINT NOT NULL COMMENT '用户ID',
  title             VARCHAR(200) NOT NULL COMMENT '简历标题',
  content           JSON NOT NULL COMMENT '简历结构化内容',
  raw_file_url      VARCHAR(500) COMMENT '原始文件URL',
  target_industry   VARCHAR(50) COMMENT '目标行业',
  target_position   VARCHAR(200) COMMENT '目标岗位',
  template_id       VARCHAR(50) DEFAULT 'tpl_modern_01' COMMENT '模板ID',
  overall_score     INT COMMENT '综合评分(0-100)',
  source            VARCHAR(20) DEFAULT 'upload' COMMENT '来源: upload/qa_created',
  created_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_user (user_id),
  INDEX idx_updated (updated_at DESC),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='简历表';
```

#### 7.2.3 personal_model_configs — 个人版模型配置表

```sql
CREATE TABLE personal_model_configs (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id           BIGINT NOT NULL COMMENT '用户ID',
  provider          VARCHAR(50) NOT NULL COMMENT '提供商: openai/anthropic/qwen/custom',
  model_name        VARCHAR(100) NOT NULL COMMENT '模型名',
  fallback_model    VARCHAR(100) COMMENT '备用模型',
  temperature       DECIMAL(3,2) DEFAULT 0.30 COMMENT '温度参数',
  max_tokens        INT DEFAULT 2000 COMMENT '最大token数',
  top_p             DECIMAL(3,2) DEFAULT 0.90 COMMENT '核采样',
  frequency_penalty DECIMAL(3,2) DEFAULT 0.00 COMMENT '频率惩罚',
  stream_output     BOOLEAN DEFAULT TRUE COMMENT '流式输出',
  context_memory    BOOLEAN DEFAULT TRUE COMMENT '上下文记忆',
  memory_rounds     INT DEFAULT 3 COMMENT '记忆轮数',
  auto_retry        BOOLEAN DEFAULT TRUE COMMENT '自动重试',
  retry_count       INT DEFAULT 2 COMMENT '重试次数',
  system_prompt     TEXT COMMENT '自定义系统提示词',
  custom_endpoint   VARCHAR(500) COMMENT '自定义API端点',
  is_active         BOOLEAN DEFAULT TRUE COMMENT '是否启用',
  created_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_user (user_id),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人版模型配置表';
```

#### 7.2.4 api_keys — API 密钥表（个人版）

```sql
CREATE TABLE api_keys (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id           BIGINT NOT NULL COMMENT '用户ID',
  provider          VARCHAR(50) NOT NULL COMMENT '提供商',
  encrypted_key     VARCHAR(1000) NOT NULL COMMENT 'AES-256-GCM加密后的密钥',
  key_fingerprint   VARCHAR(50) NOT NULL COMMENT '密钥掩码(用于展示)',
  is_default        BOOLEAN DEFAULT FALSE COMMENT '是否默认密钥',
  last_used_at      DATETIME COMMENT '最后使用时间',
  balance_estimate  DECIMAL(10,2) COMMENT '余额估算',
  status            VARCHAR(20) DEFAULT 'active' COMMENT '状态: active/revoked',
  created_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_user (user_id),
  INDEX idx_default (user_id, is_default),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='API密钥表(个人版)';
```

#### 7.2.5 applications — 投递记录表

```sql
CREATE TABLE applications (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  uuid              VARCHAR(36) UNIQUE NOT NULL,
  user_id           BIGINT NOT NULL COMMENT '用户ID',
  company           VARCHAR(200) NOT NULL COMMENT '公司名称',
  position          VARCHAR(200) NOT NULL COMMENT '职位名称',
  category          VARCHAR(50) COMMENT '职位类别',
  location          VARCHAR(100) COMMENT '工作地点',
  salary_range      VARCHAR(50) COMMENT '薪资范围',
  applied_date      DATE NOT NULL COMMENT '投递日期',
  channel           VARCHAR(50) COMMENT '投递渠道: boss/lagou/liepin/zhilian/referral/manual',
  job_url           VARCHAR(1000) COMMENT '职位链接',
  job_description   TEXT COMMENT 'JD全文',
  resume_id         BIGINT COMMENT '使用的简历ID',
  current_status    VARCHAR(30) DEFAULT 'applied' COMMENT '当前状态',
  match_score       DECIMAL(5,2) COMMENT 'JD匹配度',
  contact_name      VARCHAR(100) COMMENT '联系人',
  contact_info      VARCHAR(200) COMMENT '联系方式(AES加密)',
  interview_date    DATETIME COMMENT '面试时间',
  notes             TEXT COMMENT '备注',
  created_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at        DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  INDEX idx_user_status (user_id, current_status),
  INDEX idx_user_date (user_id, applied_date DESC),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (resume_id) REFERENCES resumes(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='投递记录表';
```

#### 7.2.6 status_histories — 状态变更历史表

```sql
CREATE TABLE status_histories (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  application_id    BIGINT NOT NULL COMMENT '投递记录ID',
  from_status       VARCHAR(30) COMMENT '原状态',
  to_status         VARCHAR(30) NOT NULL COMMENT '新状态',
  change_source     VARCHAR(20) DEFAULT 'manual' COMMENT '变更来源: manual/email/poll/extension',
  note              VARCHAR(500) COMMENT '备注',
  metadata          JSON COMMENT '附加信息',
  changed_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_app (application_id, changed_at),
  FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='状态变更历史表';
```

#### 7.2.7 job_listings — 职位列表表（个人版）

```sql
CREATE TABLE job_listings (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  uuid              VARCHAR(36) UNIQUE NOT NULL,
  platform          VARCHAR(50) NOT NULL COMMENT '来源平台',
  company           VARCHAR(200) NOT NULL COMMENT '公司名称',
  position          VARCHAR(200) NOT NULL COMMENT '职位名称',
  category          VARCHAR(50) COMMENT '职位类别',
  location          VARCHAR(100) COMMENT '工作地点',
  salary_min        INT COMMENT '最低薪资(K)',
  salary_max        INT COMMENT '最高薪资(K)',
  experience_req    VARCHAR(50) COMMENT '经验要求',
  education_req     VARCHAR(50) COMMENT '学历要求',
  company_size      VARCHAR(50) COMMENT '公司规模',
  company_stage     VARCHAR(50) COMMENT '融资阶段',
  job_description   TEXT COMMENT 'JD全文',
  job_url           VARCHAR(1000) COMMENT '职位链接',
  hr_active         BOOLEAN DEFAULT FALSE COMMENT 'HR是否活跃',
  published_at      DATETIME COMMENT '发布时间',
  crawled_at        DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '抓取时间',
  is_filtered       BOOLEAN DEFAULT FALSE COMMENT '是否被过滤(外包/培训贷等)',
  filter_reason     VARCHAR(200) COMMENT '过滤原因',
  INDEX idx_platform (platform),
  INDEX idx_category (category),
  INDEX idx_location (location),
  INDEX idx_published (published_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='职位列表表';
```

#### 7.2.8 job_favorites — 职位收藏表（个人版）

```sql
CREATE TABLE job_favorites (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id           BIGINT NOT NULL COMMENT '用户ID',
  job_id            BIGINT NOT NULL COMMENT '职位ID',
  match_score       DECIMAL(5,2) COMMENT '匹配度',
  status            VARCHAR(20) DEFAULT 'favorited' COMMENT '状态: favorited/applied/ignored',
  note              VARCHAR(500) COMMENT '备注',
  created_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_job (user_id, job_id),
  FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
  FOREIGN KEY (job_id) REFERENCES job_listings(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='职位收藏表';
```

#### 7.2.9 audit_logs — 审计日志表

```sql
CREATE TABLE audit_logs (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id           BIGINT COMMENT '用户ID',
  username          VARCHAR(100) COMMENT '用户名',
  operation         VARCHAR(100) NOT NULL COMMENT '操作类型',
  method            VARCHAR(200) COMMENT '调用方法',
  args              TEXT COMMENT '参数(脱敏)',
  result            VARCHAR(20) COMMENT '结果: SUCCESS/FAIL',
  ip                VARCHAR(45) COMMENT 'IP地址',
  user_agent        VARCHAR(500) COMMENT 'User-Agent',
  cost_time         BIGINT COMMENT '耗时(ms)',
  created_at        DATETIME DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user (user_id, created_at DESC),
  INDEX idx_operation (operation),
  INDEX idx_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审计日志表';
```

### 7.3 数据安全策略

| 策略 | 实现 |
|------|------|
| 敏感字段加密 | phone/email/contact_info/mfa_secret/encrypted_key 使用 AES-256-GCM |
| 密码存储 | BCrypt(cost=12) + Pepper |
| 数据隔离 | MyBatis-Plus 拦截器自动注入 user_id 条件 |
| 定期备份 | mysqldump 每日全量 + binlog 实时增量 |
| 数据保留 | 审计日志保留 180 天，删除账户数据 30 天后物理清除 |
| SQL 审计 | 慢查询日志 > 1s 告警 |

---

## 8. API 规范

### 8.1 通用约定

| 项目 | 规范 |
|------|------|
| Base URL | `https://api.resumepro.com/api` |
| 认证 | `Authorization: Bearer <JWT>` |
| 请求格式 | `application/json`（文件上传除外） |
| 响应格式 | 统一 JSON |
| 版本控制 | URL 路径 `/api/v1/` |

**统一响应结构**：

```json
{
  "code": 0,
  "message": "success",
  "data": { },
  "timestamp": 1718700000000
}
```

**错误码**：

| 错误码 | 含义 | HTTP Status |
|--------|------|-------------|
| 0 | 成功 | 200 |
| 1001 | 参数校验失败 | 400 |
| 1002 | 未认证 | 401 |
| 1003 | 无权限 | 403 |
| 1004 | 资源不存在 | 404 |
| 2001 | 文件解析失败 | 422 |
| 3001 | AI 服务超时 | 504 |
| 3002 | AI 服务不可用 | 503 |
| 3003 | AI 配额超限 | 429 |
| 3004 | API Key 无效（个人版） | 401 |
| 4001 | 模型配置错误（个人版） | 422 |
| 5001 | 系统内部错误 | 500 |

### 8.2 核心 API 列表

#### 认证 API

| 方法 | 路径 | 说明 | 版本 |
|------|------|------|------|
| POST | `/api/auth/register` | 注册 | 共有 |
| POST | `/api/auth/login` | 登录 | 共有 |
| POST | `/api/auth/refresh` | 刷新令牌 | 共有 |
| POST | `/api/auth/logout` | 登出 | 共有 |
| POST | `/api/auth/mfa/verify` | MFA验证 | 商用版 |

#### 简历 API

| 方法 | 路径 | 说明 | 版本 |
|------|------|------|------|
| POST | `/api/resumes/upload` | 上传简历 | 共有 |
| GET | `/api/resumes` | 简历列表 | 共有 |
| GET | `/api/resumes/{id}` | 简历详情 | 共有 |
| PUT | `/api/resumes/{id}` | 更新简历 | 共有 |
| DELETE | `/api/resumes/{id}` | 删除简历 | 共有 |
| POST | `/api/resumes/{id}/export` | 导出PDF | 共有 |

#### AI 优化 API

| 方法 | 路径 | 说明 | 版本 |
|------|------|------|------|
| POST | `/api/ai/analyze` | 简历分析 | 共有 |
| POST | `/api/ai/apply-suggestion` | 应用建议 | 共有 |
| POST | `/api/ai/rewrite-section` | 段落重写 | 个人版 |
| POST | `/api/ai/expand-section` | 段落扩写 | 个人版 |
| POST | `/api/ai/compress-section` | 段落缩写 | 个人版 |
| POST | `/api/ai/translate` | 翻译 | 个人版 |

#### 模型配置 API（个人版）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/personal/model/config` | 获取模型配置 |
| PUT | `/api/personal/model/config` | 更新模型配置 |
| POST | `/api/personal/model/test` | 测试模型连接 |

#### API 密钥 API（个人版）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/personal/api-keys` | 密钥列表 |
| POST | `/api/personal/api-keys` | 添加密钥 |
| DELETE | `/api/personal/api-keys/{id}` | 删除密钥 |
| PUT | `/api/personal/api-keys/{id}/default` | 设为默认 |
| POST | `/api/personal/api-keys/{id}/test` | 测试密钥 |

#### 投递追踪 API

| 方法 | 路径 | 说明 | 版本 |
|------|------|------|------|
| POST | `/api/tracking/applications` | 创建投递 | 共有 |
| GET | `/api/tracking/applications` | 投递列表 | 共有 |
| PATCH | `/api/tracking/applications/{id}` | 更新投递 | 共有 |
| GET | `/api/tracking/dashboard` | 数据看板 | 共有 |
| POST | `/api/tracking/applications/{id}/reminders` | 设置提醒 | 共有 |

#### 职位筛选 API（个人版）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/personal/jobs/recommend` | 推荐职位 |
| GET | `/api/personal/jobs/search` | 搜索职位 |
| POST | `/api/personal/jobs/{id}/favorite` | 收藏职位 |
| GET | `/api/personal/jobs/favorites` | 收藏列表 |
| PUT | `/api/personal/jobs/filter-rules` | 更新筛选规则 |

### 8.3 关键 API 示例

#### POST `/api/personal/model/config` — 更新模型配置（个人版）

```json
// Request
{
  "provider": "openai",
  "modelName": "gpt-4o",
  "fallbackModel": "gpt-4o-mini",
  "temperature": 0.3,
  "maxTokens": 2000,
  "topP": 0.9,
  "frequencyPenalty": 0.0,
  "streamOutput": true,
  "contextMemory": true,
  "memoryRounds": 3,
  "autoRetry": true,
  "retryCount": 2,
  "systemPrompt": "你是一位资深简历顾问...",
  "customEndpoint": null
}

// Response
{
  "code": 0,
  "message": "配置更新成功",
  "data": {
    "configId": "cfg_xxx",
    "updatedAt": "2026-06-18T10:00:00Z"
  }
}
```

#### POST `/api/ai/rewrite-section` — AI 段落重写（个人版）

```json
// Request
{
  "resumeId": "res_xxx",
  "section": "experience[0].bullets[0]",
  "content": "主导前端架构升级，从jQuery迁移到React",
  "instruction": "用STAR法则重写，补充量化数据",
  "modelConfig": {
    "temperature": 0.3
  }
}

// Response
{
  "code": 0,
  "data": {
    "original": "主导前端架构升级，从jQuery迁移到React",
    "rewritten": "主导前端架构升级，从jQuery迁移到React 18，页面加载性能提升40%，团队开发效率提升30%，支撑日均10万PV",
    "diff": {
      "added": ["React 18", "页面加载性能提升40%", "团队开发效率提升30%", "支撑日均10万PV"],
      "removed": []
    },
    "tokensUsed": 350,
    "modelUsed": "gpt-4o"
  }
}
```

#### GET `/api/personal/jobs/recommend` — 推荐职位（个人版）

```json
// Response
{
  "code": 0,
  "data": {
    "total": 23,
    "list": [
      {
        "jobId": "job_xxx",
        "company": "字节跳动",
        "position": "高级前端工程师",
        "location": "北京",
        "salaryRange": "30-50K",
        "experienceReq": "5-7年",
        "educationReq": "本科",
        "companySize": "10000人+",
        "companyStage": "已上市",
        "matchScore": 92,
        "matchedSkills": ["React", "TypeScript", "Webpack", "Node.js"],
        "missingSkills": ["Rust"],
        "publishedAt": "2026-06-18T08:00:00Z",
        "hrActive": true,
        "jobUrl": "https://..."
      }
    ]
  }
}
```

---

## 9. 部署方案

### 9.1 商用版部署方案

> **核心目标：零技术背景用户 3 分钟内完成部署。**

#### 9.1.1 部署方式对比

| 方式 | 适合场景 | 操作难度 |
|------|---------|---------|
| 桌面安装包 | Windows/Mac 个人电脑 | ★☆☆☆☆ 双击安装 |
| Docker Compose | 有 Docker 环境的服务器 | ★★☆☆☆ 一条命令 |
| 云市场镜像 | 阿里云/腾讯云一键购买 | ★☆☆☆☆ 购买即用 |

#### 9.1.2 桌面安装包流程

```
用户操作:
  1. 下载安装包 (exe/dmg)
  2. 双击运行
  3. 按向导设置管理员账号密码
  4. 点击"开始安装"
  5. 安装完成，浏览器自动打开

安装包内部自动执行:
  ① 解压文件到安装目录
  ② 检查/安装 JDK 17 运行时
  ③ 检查/安装 MySQL 8（便携版）
  ④ 检查/安装 Redis（便携版）
  ⑤ 初始化数据库（建表+初始数据）
  ⑥ 生成配置文件（随机密码）
  ⑦ 注册系统服务（开机自启）
  ⑧ 启动 Nginx + Spring Boot
  ⑨ 健康检查通过 → 打开浏览器
```

#### 9.1.3 自动备份与恢复

```yaml
# 商用版自动备份配置
backup:
  enabled: true
  schedule: "0 2 * * *"  # 每天凌晨2点
  retention: 30            # 保留30天
  type: full               # 全量备份

  backup-items:
    - mysql-dump:          # 数据库备份
        output: /backup/db/
        compress: true
        encrypt: true      # AES加密备份文件
    - files:               # 文件备份
        source: /data/uploads/
        output: /backup/files/

  recovery:
    # 一键恢复：用户在设置页面选择备份文件 → 自动恢复
    web-ui: true
    verify-integrity: true
```

### 9.2 个人版部署方案

> **核心目标：提供灵活的部署选项，支持深度定制。**

#### 9.2.1 部署方式

```bash
# 方式1: 源码构建部署（最灵活）
git clone https://github.com/resumepro/personal-edition.git
cd personal-edition

# 配置环境
cp .env.example .env
# 编辑 .env 设置数据库、Redis 等

# 构建前端
cd frontend && npm install && npm run build

# 构建后端
cd ../backend && mvn clean package -DskipTests

# 启动
docker-compose up -d  # 或手动启动各组件

# 方式2: Docker 部署（推荐）
docker run -d \
  --name resumepro-personal \
  -p 8080:8080 \
  -p 3306:3306 \
  -p 6379:6379 \
  -v ./data:/data \
  -v ./config:/config \
  -e EDITION=personal \
  resumepro/personal:latest

# 方式3: 开发模式（热重载）
cd frontend && npm run dev    # 前端 :5173
cd backend && mvn spring-boot:run  # 后端 :8081
```

#### 9.2.2 个人版配置文件

```yaml
# application-personal.yml
resumepro:
  edition: personal

spring:
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:resumepro}
    username: ${DB_USER:root}
    password: ${DB_PASSWORD}
  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}
    password: ${REDIS_PASSWORD}

# 个人版特有配置
personal:
  # AI 模型默认配置（用户可覆盖）
  ai:
    default-provider: openai
    default-model: gpt-4o
    default-temperature: 0.3

  # 职位抓取配置
  job-crawler:
    enabled: true
    schedule: "0 */6 * * *"  # 每6小时抓取一次
    platforms:
      - boss
      - lagou
      - liepin
      - zhilian

  # 邮件解析配置（投递状态自动跟踪）
  email-parser:
    enabled: true
    poll-interval: 300  # 5分钟检查一次
    # 用户需在设置中配置求职邮箱 IMAP

  # 浏览器扩展配置
  browser-extension:
    enabled: true
    download-url: https://resumepro.com/extension
```

### 9.3 Nginx 配置（共有）

```nginx
# nginx.conf
server {
    listen 443 ssl http2;
    server_name resumepro.com;

    # SSL 配置
    ssl_certificate /etc/nginx/ssl/cert.pem;
    ssl_certificate_key /etc/nginx/ssl/key.pem;
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_ciphers HIGH:!aNULL:!MD5;

    # 安全头
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;
    add_header X-Frame-Options DENY always;
    add_header X-Content-Type-Options nosniff always;
    add_header X-XSS-Protection "1; mode=block" always;

    # 前端静态资源
    location / {
        root /usr/share/nginx/html;
        try_files $uri $uri/ /index.html;
    }

    # API 反代
    location /api/ {
        proxy_pass http://backend:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;

        # AI 接口超时设置（AI 请求较慢）
        location /api/ai/ {
            proxy_read_timeout 120s;
            proxy_buffering off;  # 支持 SSE 流式输出
        }
    }

    # 文件上传大小限制
    client_max_body_size 10M;

    # 限流
    limit_req_zone $binary_remote_addr zone=api:10m rate=10r/s;
    location /api/ {
        limit_req zone=api burst=20 nodelay;
    }
}

# HTTP 强制跳转 HTTPS
server {
    listen 80;
    server_name resumepro.com;
    return 301 https://$server_name$request_uri;
}
```

---

## 10. 测试与质量保证

### 10.1 测试策略

```
            ┌─────────┐
            │   E2E   │  10%  (Cypress)
           ┌┴─────────┴┐
           │ 集成测试    │  20%  (Spring Boot Test)
          ┌┴───────────┴┐
          │  单元测试     │  70%  (JUnit 5 + Vitest)
          └─────────────┘
```

### 10.2 安全测试清单

| 测试项 | 工具/方法 | 通过标准 |
|--------|----------|---------|
| OWASP Top 10 | OWASP ZAP | 0 高危 |
| SQL 注入 | SQLMap + 代码审查 | 0 注入点 |
| XSS | Burp Suite + 浏览器测试 | 0 XSS 漏洞 |
| CSRF | 手动测试 | 所有写操作有 CSRF 防护 |
| 认证绕过 | 手动测试 | 0 绕过漏洞 |
| 权限越权 | 自动化测试 | 0 越权访问 |
| 敏感数据泄露 | 日志审查 + 抓包 | 0 明文泄露 |
| 密码强度 | 自动化测试 | 符合密码策略 |
| 会话管理 | 手动测试 | Token 正确过期与吊销 |
| 文件上传 | 恶意文件测试 | 拦截非法文件 |

### 10.3 性能测试

| 场景 | 工具 | 指标 |
|------|------|------|
| API 压测 | JMeter | 500 QPS，P95 < 200ms |
| AI 接口 | JMeter | 50 并发，P95 < 10s |
| 前端性能 | Lighthouse | LCP < 2s |
| 数据库 | sysbench | 慢查询 < 100ms |

### 10.4 CI/CD 质量门禁

```yaml
# CI 质量门禁
质量门禁:
  - 单元测试通过率: 100%
  - 代码覆盖率: ≥ 75%
  - ESLint/Checkstyle: 0 error
  - 安全扫描: 0 critical/high
  - 构建成功: 必须
  - E2E 测试: 100% 通过
```

---

## 附录 A：术语表

| 术语 | 说明 |
|------|------|
| RBAC | Role-Based Access Control，基于角色的访问控制 |
| JWT | JSON Web Token，用于无状态认证 |
| AES-GCM | Advanced Encryption Standard - Galois/Counter Mode，对称加密算法 |
| BCrypt | 密码哈希算法 |
| Pepper | 密码哈希时附加的密钥，防止彩虹表攻击 |
| ATS | Applicant Tracking System，企业简历筛选系统 |
| STAR | Situation-Task-Action-Result，简历经历描述法则 |
| JD | Job Description，职位描述 |
| MFA | Multi-Factor Authentication，多因素认证 |
| SSE | Server-Sent Events，服务器发送事件（流式输出） |
| SLA | Service Level Agreement，服务等级协议 |

## 附录 B：变更记录

| 版本 | 日期 | 变更内容 | 作者 |
|------|------|----------|------|
| v1.0.0 | 2026-06-18 | 初始版本（Next.js + NestJS 技术栈） | — |
| v2.0.0 | 2026-06-18 | 重构为 Vue3 + Spring Boot + MySQL 技术栈；新增安全设计核心章节；新增商用版与个人版双版本设计；新增模型配置/API密钥管理/职位筛选等个人版功能；新增多平台投递适配机制 | — |

---

> **文档结束**
> 本文档为商业级项目技术设计文档，将随项目进展持续更新。任何修改请提交 PR 并更新版本号与变更记录。
