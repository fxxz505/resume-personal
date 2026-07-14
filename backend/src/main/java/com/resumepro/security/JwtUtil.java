package com.resumepro.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Date;

/**
 * JWT 工具类
 * <p>
 * 基于 JJWT 0.12.6 实现 Access Token 和 Refresh Token 的生成、解析与校验。
 * 使用 HS256 对称签名算法，密钥从配置文件注入。
 * <p>
 * 注意：JJWT 0.12+ API 与旧版有较大差异，使用 {@code Jwts.builder().subject()}
 * 和 {@code Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload()}。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Component
public class JwtUtil {

    /** JWT 签名密钥（Base64 编码） */
    @Value("${app.jwt.secret}")
    private String secret;

    /** Access Token 过期时间（毫秒） */
    @Value("${app.jwt.access-token-expiration}")
    private long accessTokenExpiration;

    /** Refresh Token 过期时间（毫秒） */
    @Value("${app.jwt.refresh-token-expiration}")
    private long refreshTokenExpiration;

    /** JWT 签发者 */
    @Value("${app.jwt.issuer}")
    private String issuer;

    /**
     * 获取签名密钥
     * <p>
     * 使用 {@link Keys#hmacShaKeyFor(byte[])} 从 Base64 解码后的密钥字节生成 HMAC 密钥。
     *
     * @return HMAC-SHA 密钥
     */
    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    /**
     * 生成 Access Token
     * <p>
     * Claims 包含：sub=userId, username, role, edition, type=access
     *
     * @param userId   用户ID
     * @param username 用户名
     * @param role     角色
     * @param edition  版本（个人版/商用版）
     * @return Access Token 字符串
     */
    public String generateAccessToken(Long userId, String username, String role, String edition) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + accessTokenExpiration);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("role", role)
                .claim("edition", edition)
                .claim("type", "access")
                .issuer(issuer)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * 生成 Refresh Token
     * <p>
     * Claims 包含：sub=userId, username, type=refresh
     *
     * @param userId   用户ID
     * @param username 用户名
     * @return Refresh Token 字符串
     */
    public String generateRefreshToken(Long userId, String username) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + refreshTokenExpiration);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("username", username)
                .claim("type", "refresh")
                .issuer(issuer)
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * 解析 Token（验证签名和过期时间）
     * <p>
     * 若签名无效或 Token 已过期，将抛出相应异常。
     *
     * @param token JWT Token
     * @return Claims 声明集合
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 从 Token 中获取用户ID
     *
     * @param token JWT Token
     * @return 用户ID
     */
    public Long getUserIdFromToken(String token) {
        Claims claims = parseToken(token);
        return Long.parseLong(claims.getSubject());
    }

    /**
     * 从 Token 中获取用户名
     *
     * @param token JWT Token
     * @return 用户名
     */
    public String getUsernameFromToken(String token) {
        return parseToken(token).get("username", String.class);
    }

    /**
     * 从 Token 中获取角色
     *
     * @param token JWT Token
     * @return 角色
     */
    public String getRoleFromToken(String token) {
        return parseToken(token).get("role", String.class);
    }

    /**
     * 从 Token 中获取指定声明
     *
     * @param token JWT Token
     * @param key   声明键
     * @return 声明值
     */
    public String getClaimFromToken(String token, String key) {
        return parseToken(token).get(key, String.class);
    }

    /**
     * 判断 Token 是否过期
     *
     * @param token JWT Token
     * @return true=已过期或解析失败，false=未过期
     */
    public boolean isTokenExpired(String token) {
        try {
            Claims claims = parseToken(token);
            return claims.getExpiration().before(new Date());
        } catch (Exception e) {
            log.warn("Token 过期检查失败: {}", e.getMessage());
            return true;
        }
    }

    /**
     * 验证 Token 是否有效（签名正确且未过期）
     *
     * @param token JWT Token
     * @return true=有效，false=无效
     */
    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (Exception e) {
            log.warn("Token 验证失败: {}", e.getMessage());
            return false;
        }
    }
}
