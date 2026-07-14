package com.resumepro.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CoverLetterIntegrationTest {

    private static HttpServer fakeProvider;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeAll
    static void startFakeProvider() throws IOException {
        fakeProvider = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakeProvider.createContext("/v1/chat/completions", CoverLetterIntegrationTest::respond);
        fakeProvider.start();
    }

    @AfterAll
    static void stopFakeProvider() {
        if (fakeProvider != null) fakeProvider.stop(0);
    }

    @Test
    void generatesEditsDeletesAndIsolatesCoverLettersByUser() throws Exception {
        String ownerToken = registerAndGetToken("owner");
        configureProvider(ownerToken);
        long resumeId = createResume(ownerToken);

        MvcResult generated = mockMvc.perform(post("/api/cover-letters/generate")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resumeId":%d,"companyName":"示例科技","position":"后端工程师","jobDescription":"Java Spring Boot","tone":"professional"}
                                """.formatted(resumeId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.companyName").value("示例科技"))
                .andExpect(jsonPath("$.data.content").value("这是一封由受控服务端生成的求职信。"))
                .andReturn();
        long letterId = objectMapper.readTree(generated.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/cover-letters").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        mockMvc.perform(patch("/api/cover-letters/" + letterId)
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"用户已手动编辑内容。\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("用户已手动编辑内容。"));

        String anotherToken = registerAndGetToken("another");
        mockMvc.perform(get("/api/cover-letters/" + letterId).header("Authorization", "Bearer " + anotherToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/cover-letters/" + letterId).header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/cover-letters").header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    private void configureProvider(String token) throws Exception {
        String endpoint = "http://127.0.0.1:" + fakeProvider.getAddress().getPort() + "/v1";
        mockMvc.perform(put("/api/personal/model/config")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"openai\",\"modelName\":\"fake-model\",\"customEndpoint\":\"%s\"}".formatted(endpoint)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/personal/api-keys")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"openai\",\"key\":\"fake-key\"}"))
                .andExpect(status().isOk());
    }

    private long createResume(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/resumes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"测试简历","content":"{\\"basicInfo\\":{\\"name\\":\\"测试用户\\",\\"summary\\":\\"三年 Java 开发经验\\"},\\"skills\\":{\\"technical\\":[\\"Java\\",\\"Spring Boot\\"]}}"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private String registerAndGetToken(String prefix) throws Exception {
        String suffix = Long.toString(System.nanoTime());
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s_%s\",\"email\":\"%s_%s@example.com\",\"password\":\"Test@2026\",\"edition\":\"personal\"}".formatted(prefix, suffix, prefix, suffix)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("accessToken").asText();
    }

    private static void respond(HttpExchange exchange) throws IOException {
        byte[] response = "{\"choices\":[{\"message\":{\"content\":\"这是一封由受控服务端生成的求职信。\"}}]}"
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }
}
