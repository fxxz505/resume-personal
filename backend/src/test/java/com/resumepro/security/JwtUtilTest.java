package com.resumepro.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT 工具单元测试
 * <p>
 * 验证 JWT 令牌的生成、解析、验证逻辑。
 *
 * @author ResumePro Team
 */
@DisplayName("JWT 工具测试")
class JwtUtilTest {

    private JwtUtil jwtUtil;

    private static final Long TEST_USER_ID = 1L;
    private static final String TEST_USERNAME = "demo_user";
    private static final String TEST_ROLE = "ROLE_COMMERCIAL_USER";
    private static final String TEST_EDITION = "commercial";

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItdW5pdC1hbmQtaW50ZWdyYXRpb24tdGVzdHMtb25seQ==");
        ReflectionTestUtils.setField(jwtUtil, "accessTokenExpiration", 3600000L);
        ReflectionTestUtils.setField(jwtUtil, "refreshTokenExpiration", 86400000L);
        ReflectionTestUtils.setField(jwtUtil, "issuer", "resumepro-test");
    }

    @Test
    @DisplayName("生成 Access Token 并解析用户信息")
    void generateAccessToken_shouldContainUserInfo() {
        String token = jwtUtil.generateAccessToken(TEST_USER_ID, TEST_USERNAME, TEST_ROLE, TEST_EDITION);

        assertNotNull(token);
        assertEquals(TEST_USER_ID, jwtUtil.getUserIdFromToken(token));
        assertEquals(TEST_USERNAME, jwtUtil.getUsernameFromToken(token));
        assertEquals(TEST_ROLE, jwtUtil.getClaimFromToken(token, "role"));
        assertEquals(TEST_EDITION, jwtUtil.getClaimFromToken(token, "edition"));
        assertEquals("access", jwtUtil.getClaimFromToken(token, "type"));
    }

    @Test
    @DisplayName("生成 Refresh Token 并验证类型")
    void generateRefreshToken_shouldHaveRefreshType() {
        String token = jwtUtil.generateRefreshToken(TEST_USER_ID, TEST_USERNAME);

        assertNotNull(token);
        assertEquals("refresh", jwtUtil.getClaimFromToken(token, "type"));
        assertEquals(TEST_USER_ID, jwtUtil.getUserIdFromToken(token));
    }

    @Test
    @DisplayName("有效令牌应验证通过")
    void validateToken_validToken_shouldReturnTrue() {
        String token = jwtUtil.generateAccessToken(TEST_USER_ID, TEST_USERNAME, TEST_ROLE, TEST_EDITION);
        assertTrue(jwtUtil.validateToken(token), "有效令牌应验证通过");
    }

    @Test
    @DisplayName("无效令牌应验证失败")
    void validateToken_invalidToken_shouldReturnFalse() {
        assertFalse(jwtUtil.validateToken("invalid.token.here"), "无效令牌应验证失败");
    }

    @Test
    @DisplayName("篡改的令牌应验证失败")
    void validateToken_tamperedToken_shouldReturnFalse() {
        String token = jwtUtil.generateAccessToken(TEST_USER_ID, TEST_USERNAME, TEST_ROLE, TEST_EDITION);
        String tampered = token.substring(0, token.length() - 5) + "XXXXX";
        assertFalse(jwtUtil.validateToken(tampered), "篡改的令牌应验证失败");
    }
}
