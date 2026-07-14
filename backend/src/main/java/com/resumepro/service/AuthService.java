package com.resumepro.service;

import com.resumepro.common.BusinessException;
import com.resumepro.common.ErrorCode;
import com.resumepro.dto.AuthDTO;
import com.resumepro.entity.User;
import com.resumepro.repository.UserRepository;
import com.resumepro.security.AesEncryptionService;
import com.resumepro.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * 认证服务
 * <p>
 * 提供用户注册、登录、令牌刷新、登出等认证相关业务逻辑。
 * 密码采用 BCrypt + Pepper 哈希存储；邮箱/手机号采用 AES 加密存储。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** 用户仓库 */
    private final UserRepository userRepository;

    /** 密码编码器（BCrypt） */
    private final PasswordEncoder passwordEncoder;

    /** JWT 工具 */
    private final JwtUtil jwtUtil;

    /** AES 加密服务 */
    private final AesEncryptionService aesEncryptionService;

    /** 密码 Pepper（从配置注入） */
    @Value("${app.security.password-pepper}")
    private String pepper;

    /**
     * 用户注册
     * <p>
     * 流程：
     * <ol>
     *     <li>校验邮箱/手机号是否已存在</li>
     *     <li>密码 = BCrypt(rawPassword + pepper)</li>
     *     <li>邮箱/手机号使用 AES 加密后存储</li>
     *     <li>生成 UUID</li>
     *     <li>保存用户并生成 JWT 令牌对</li>
     * </ol>
     *
     * @param req 注册请求
     * @return 登录响应（含令牌对）
     */
    @Transactional
    public AuthDTO.LoginResponse register(AuthDTO.RegisterRequest req) {
        // 计算邮箱和手机号的哈希（用于等值查询）
        String emailHash = aesEncryptionService.hash(req.getEmail());
        String phoneHash = req.getPhone() != null ? aesEncryptionService.hash(req.getPhone()) : null;

        // 校验邮箱是否已存在
        if (userRepository.existsByEmailHash(emailHash)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "邮箱已被注册");
        }
        // 校验手机号是否已存在
        if (phoneHash != null && userRepository.existsByPhoneHash(phoneHash)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "手机号已被注册");
        }

        // 构建用户实体
        User user = new User();
        user.setUuid(UUID.randomUUID().toString());
        user.setUsername(req.getUsername());
        // 邮箱/手机号使用 AES 加密存储（用于展示），哈希用于查找
        user.setEmail(aesEncryptionService.encrypt(req.getEmail()));
        user.setEmailHash(emailHash);
        if (req.getPhone() != null) {
            user.setPhone(aesEncryptionService.encrypt(req.getPhone()));
            user.setPhoneHash(phoneHash);
        }
        // 密码 = BCrypt(rawPassword + pepper)
        user.setPassword(passwordEncoder.encode(req.getPassword() + pepper));
        user.setEdition("personal");
        user.setRole("ROLE_PERSONAL_USER");

        User saved = userRepository.save(user);
        log.info("用户注册成功: userId={}, username={}", saved.getId(), saved.getUsername());

        // 生成 JWT 令牌对
        return buildLoginResponse(saved);
    }

    /**
     * 用户登录
     * <p>
     * 支持用户名 / 邮箱 / 手机号 三种方式登录。
     *
     * @param req 登录请求
     * @return 登录响应（含令牌对）
     */
    @Transactional
    public AuthDTO.LoginResponse login(AuthDTO.LoginRequest req) {
        String identifier = req.getUsername();
        User user = null;

        // 1. 先按用户名查找
        Optional<User> byUsername = userRepository.findByUsername(identifier);
        if (byUsername.isPresent()) {
            user = byUsername.get();
        } else {
            // 2. 按邮箱哈希查找（确定性哈希，可等值查询）
            String emailHash = aesEncryptionService.hash(identifier);
            Optional<User> byEmail = userRepository.findByEmailHash(emailHash);
            if (byEmail.isPresent()) {
                user = byEmail.get();
            } else {
                // 3. 按手机号哈希查找
                String phoneHash = aesEncryptionService.hash(identifier);
                Optional<User> byPhone = userRepository.findByPhoneHash(phoneHash);
                if (byPhone.isPresent()) {
                    user = byPhone.get();
                }
            }
        }

        // 用户不存在或密码不匹配
        if (user == null || !passwordEncoder.matches(req.getPassword() + pepper, user.getPassword())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }

        // 校验账号状态
        if (!"active".equalsIgnoreCase(user.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已被禁用或锁定");
        }

        // 更新最后登录时间和 IP（IP 简化处理）
        user.setLastLoginAt(LocalDateTime.now());
        user.setLastLoginIp("127.0.0.1");
        userRepository.save(user);

        log.info("用户登录成功: userId={}, username={}", user.getId(), user.getUsername());
        return buildLoginResponse(user);
    }

    /**
     * 刷新令牌
     * <p>
     * 验证 Refresh Token 有效性后，生成新的 Access Token。
     *
     * @param req 刷新令牌请求
     * @return 登录响应（含新的令牌对）
     */
    public AuthDTO.LoginResponse refresh(AuthDTO.RefreshRequest req) {
        String refreshToken = req.getRefreshToken();

        // 验证 Refresh Token
        if (!jwtUtil.validateToken(refreshToken)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Refresh Token 无效或已过期");
        }

        // 校验 Token 类型
        String tokenType = jwtUtil.getClaimFromToken(refreshToken, "type");
        if (!"refresh".equals(tokenType)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Token 类型错误，请使用 Refresh Token");
        }

        Long userId = jwtUtil.getUserIdFromToken(refreshToken);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "用户不存在"));

        // 生成新的令牌对
        return buildLoginResponse(user);
    }

    /**
     * 用户登出
     * <p>
     * 简化实现：仅记录日志。实际生产环境应将 Token 加入 Redis 黑名单。
     *
     * @param token Access Token
     */
    public void logout(String token) {
        // 简化实现：仅记录日志，实际应加入 Redis 黑名单
        log.info("用户登出，token={}", token != null && token.length() > 20 ? token.substring(0, 20) + "..." : token);
    }

    /** Returns only the profile fields needed by the personal workspace. */
    public AuthDTO.CurrentUserResponse currentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "用户不存在"));
        AuthDTO.CurrentUserResponse response = new AuthDTO.CurrentUserResponse();
        response.setId(user.getId());
        response.setName(user.getUsername());
        response.setEdition(user.getEdition());
        return response;
    }

    /**
     * 构建登录响应（生成 Access Token 和 Refresh Token）
     *
     * @param user 用户实体
     * @return 登录响应
     */
    private AuthDTO.LoginResponse buildLoginResponse(User user) {
        String accessToken = jwtUtil.generateAccessToken(user.getId(), user.getUsername(), user.getRole(), user.getEdition());
        String refreshToken = jwtUtil.generateRefreshToken(user.getId(), user.getUsername());

        AuthDTO.LoginResponse response = new AuthDTO.LoginResponse();
        response.setAccessToken(accessToken);
        response.setRefreshToken(refreshToken);
        response.setUserId(user.getId());
        response.setUsername(user.getUsername());
        response.setRole(user.getRole());
        response.setEdition(user.getEdition());
        return response;
    }
}
