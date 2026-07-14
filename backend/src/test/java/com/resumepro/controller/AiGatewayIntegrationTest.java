package com.resumepro.controller;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AiGatewayIntegrationTest {

    private static HttpServer fakeProvider;
    private static final AtomicInteger requestCount = new AtomicInteger();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeAll
    static void startFakeProvider() throws IOException {
        fakeProvider = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakeProvider.createContext("/v1/chat/completions", AiGatewayIntegrationTest::respond);
        fakeProvider.start();
    }

    @AfterAll
    static void stopFakeProvider() {
        if (fakeProvider != null) {
            fakeProvider.stop(0);
        }
    }

    @Test
    void analysisAndConnectionTestUseTheConfiguredProvider() throws Exception {
        String token = registerAndGetToken();
        String endpoint = "http://127.0.0.1:" + fakeProvider.getAddress().getPort() + "/v1";

        mockMvc.perform(putJson("/api/personal/model/config", token, """
                {"provider":"openai","modelName":"fake-model","customEndpoint":"%s"}
                """.formatted(endpoint)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/personal/api-keys")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"provider\":\"openai\",\"key\":\"fake-key\"}"))
                .andExpect(status().isOk());

        MvcResult resume = mockMvc.perform(post("/api/resumes")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"AI resume","content":"{\\\"basicInfo\\\":{\\\"name\\\":\\\"Test\\\"}}"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long resumeId = objectMapper.readTree(resume.getResponse().getContentAsString()).path("data").path("id").asLong();

        int beforeConnectionCheck = requestCount.get();
        mockMvc.perform(post("/api/personal/model/test")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));

        mockMvc.perform(post("/api/ai/analyze")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resumeId\":" + resumeId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overallScore").value(91))
                .andExpect(jsonPath("$.data.suggestions[0].suggested").value("Use measurable outcomes."));

        org.junit.jupiter.api.Assertions.assertTrue(requestCount.get() >= beforeConnectionCheck + 2,
                "connection check and analysis must call the configured provider");
    }

    private String registerAndGetToken() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"ai_%s","email":"ai_%s@example.com","password":"Test@2026","edition":"personal"}
                                """.formatted(suffix, suffix)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("accessToken").asText();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder putJson(
            String path, String token, String body) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(path)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private static void respond(HttpExchange exchange) throws IOException {
        requestCount.incrementAndGet();
        byte[] response = """
                {"choices":[{"message":{"content":"{\\"overallScore\\":91,\\"dimensions\\":{\\"completeness\\":{\\"score\\":90,\\"issues\\":[]},\\"expression\\":{\\"score\\":92,\\"issues\\":[]},\\"keywords\\":{\\"score\\":88,\\"issues\\":[]},\\"format\\":{\\"score\\":94,\\"issues\\":[]}},\\"suggestions\\":[{\\"id\\":\\"s1\\",\\"type\\":\\"quantify\\",\\"section\\":\\"basicInfo.summary\\",\\"original\\":\\"\\",\\"suggested\\":\\"Use measurable outcomes.\\",\\"reason\\":\\"Adds evidence.\\",\\"severity\\":\\"high\\",\\"applied\\":false}],\\"keywordMatch\\":{\\"matched\\":[],\\"missing\\":[],\\"matchRate\\":0.0}}"}}]}
                """.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }
}
