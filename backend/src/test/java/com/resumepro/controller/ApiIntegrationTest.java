package com.resumepro.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * API 集成测试
 * <p>
 * 端到端测试认证、简历、投递追踪等核心 API 流程。
 * 使用 H2 内存数据库，测试完成后自动清理。
 *
 * @author ResumePro Team
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("API 集成测试")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;

    @Test
    @DisplayName("1. 注册新用户")
    @Order(1)
    void register_shouldSucceed() throws Exception {
        String body = """
                {
                    "username": "test_user",
                    "email": "test@example.com",
                    "phone": "13800000001",
                    "password": "Test@2026",
                    "edition": "personal"
                }
                """;
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.username").value("test_user"))
                .andExpect(jsonPath("$.data.edition").value("personal"))
                .andReturn();

        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
        accessToken = data.get("accessToken").asText();
    }

    @Test
    @DisplayName("2. 使用邮箱登录")
    @Order(2)
    void login_withEmail_shouldSucceed() throws Exception {
        // 先注册
        registerTestUser();

        String body = """
                {"username": "login_test@example.com", "password": "Test@2026"}
                """;
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        accessToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    @Test
    @DisplayName("3. 错误密码登录应返回 401")
    @Order(3)
    void login_wrongPassword_shouldReturn401() throws Exception {
        registerTestUser();

        String body = """
                {"username": "login_test@example.com", "password": "WrongPassword"}
                """;
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(1002));
    }

    @Test
    @DisplayName("4. 无 Token 访问受保护接口应返回 401")
    @Order(4)
    void accessProtected_withoutToken_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/resumes"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("5. 带 Token 创建简历")
    @Order(5)
    void createResume_withToken_shouldSucceed() throws Exception {
        ensureLoggedIn();

        String body = """
                {
                    "title": "测试简历",
                    "targetPosition": "Java 工程师",
                    "targetIndustry": "互联网",
                    "content": "{\\"basic\\":{\\"name\\":\\"测试\\"}}"
                }
                """;
        mockMvc.perform(post("/api/resumes")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.title").value("测试简历"))
                .andExpect(jsonPath("$.data.id").isNumber());
    }

    @Test
    @DisplayName("6. 带 Token 查询简历列表")
    @Order(6)
    void listResumes_withToken_shouldReturnList() throws Exception {
        ensureLoggedIn();
        createTestResume();

        mockMvc.perform(get("/api/resumes")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    @Test
    @DisplayName("7. 创建投递记录")
    @Order(7)
    void createApplication_shouldSucceed() throws Exception {
        ensureLoggedIn();

        String body = """
                {
                    "company": "测试公司",
                    "position": "测试工程师",
                    "category": "互联网",
                    "location": "北京",
                    "salaryRange": "20-30K",
                    "channel": "boss"
                }
                """;
        mockMvc.perform(post("/api/tracking/applications")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.company").value("测试公司"))
                .andExpect(jsonPath("$.data.currentStatus").value("applied"));
    }

    @Test
    @DisplayName("8. 查询投递记录列表")
    @Order(8)
    void listApplications_shouldReturnList() throws Exception {
        ensureLoggedIn();
        createTestApplication();

        mockMvc.perform(get("/api/tracking/applications")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    @DisplayName("9. 更新投递状态")
    @Order(9)
    void updateApplicationStatus_shouldSucceed() throws Exception {
        ensureLoggedIn();
        Long appId = createTestApplication();

        String body = """
                {"currentStatus": "interviewing"}
                """;
        mockMvc.perform(patch("/api/tracking/applications/" + appId)
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.currentStatus").value("interviewing"));
    }

    @Test
    @DisplayName("10. 仪表盘统计")
    @Order(10)
    void dashboard_shouldReturnStats() throws Exception {
        ensureLoggedIn();
        createTestApplication();

        mockMvc.perform(get("/api/tracking/dashboard")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.summary").exists())
                .andExpect(jsonPath("$.data.summary.totalApplications").isNumber())
                .andExpect(jsonPath("$.data.statusDistribution").isArray());
    }

    @Test
    @DisplayName("11. 删除投递记录")
    @Order(11)
    void deleteApplication_shouldSucceed() throws Exception {
        ensureLoggedIn();
        Long appId = createTestApplication();

        mockMvc.perform(delete("/api/tracking/applications/" + appId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
    }

    @Test
    @DisplayName("12. 刷新令牌")
    @Order(12)
    void refreshToken_shouldReturnNewToken() throws Exception {
        registerTestUser();

        String loginBody = """
                {"username": "login_test@example.com", "password": "Test@2026"}
                """;
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andReturn();
        String refreshToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("data").get("refreshToken").asText();

        String refreshBody = """
                {"refreshToken": "%s"}
                """.formatted(refreshToken);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("13. 当前用户信息不泄露敏感字段")
    void currentUser_shouldReturnSafeProfile() throws Exception {
        ensureLoggedIn();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.name").value("login_test_user"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.email").doesNotExist());
    }

    @Test
    @DisplayName("14. API 密钥列表不返回加密密钥")
    void apiKeyList_shouldNotExposeEncryptedKey() throws Exception {
        ensureLoggedIn();
        mockMvc.perform(post("/api/personal/api-keys")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"openai\",\"key\":\"sk-test-key\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.encryptedKey").doesNotExist());

        mockMvc.perform(get("/api/personal/api-keys")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].encryptedKey").doesNotExist());
    }

    // ========== 辅助方法 ==========

    /** 注册测试用户并获取 Access Token */
    private void registerTestUser() throws Exception {
        String body = """
                {
                    "username": "login_test_user",
                    "email": "login_test@example.com",
                    "phone": "13900000001",
                    "password": "Test@2026",
                    "edition": "personal"
                }
                """;
        try {
            mockMvc.perform(post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body));
        } catch (Exception ignored) {
            // 用户可能已存在，忽略
        }
    }

    /** 确保已登录（注册 + 登录获取 Token） */
    private void ensureLoggedIn() throws Exception {
        if (accessToken != null) return;
        registerTestUser();

        String body = """
                {"username": "login_test@example.com", "password": "Test@2026"}
                """;
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        accessToken = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("accessToken").asText();
    }

    /** 创建测试简历，返回简历 ID */
    private Long createTestResume() throws Exception {
        String body = """
                {
                    "title": "测试简历",
                    "targetPosition": "Java 工程师",
                    "targetIndustry": "互联网",
                    "content": "{\\"basic\\":{\\"name\\":\\"测试\\"}}"
                }
                """;
        MvcResult result = mockMvc.perform(post("/api/resumes")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("id").asLong();
    }

    /** 创建测试投递记录，返回投递 ID */
    private Long createTestApplication() throws Exception {
        String body = """
                {
                    "company": "测试公司",
                    "position": "测试工程师",
                    "category": "互联网",
                    "location": "北京",
                    "salaryRange": "20-30K",
                    "channel": "boss"
                }
                """;
        MvcResult result = mockMvc.perform(post("/api/tracking/applications")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("id").asLong();
    }
}
