package com.resumepro.security;

import com.resumepro.entity.User;
import com.resumepro.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 自定义 UserDetailsService 实现
 * <p>
 * 支持通过 username、email、phone 加载用户信息，供 Spring Security 认证使用。
 * email/phone 使用 HMAC-SHA256 哈希进行等值查询（AES-GCM 随机 IV 无法直接查询）。
 * 同时提供 {@link #loadUserById(Long)} 方法供 {@link JwtAuthFilter} 使用。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    /** 用户仓库 */
    private final UserRepository userRepository;

    /** AES 加密服务（提供哈希计算） */
    private final AesEncryptionService aesEncryptionService;

    /**
     * 根据用户名（username / email / phone）加载用户详情
     * <p>
     * 查找顺序：先按 username 查找，未找到再按 email 哈希查找，最后按 phone 哈希查找。
     *
     * @param username 用户名（username / email / phone）
     * @return CustomUserDetails
     * @throws UsernameNotFoundException 用户不存在
     */
    @Override
    public CustomUserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        // 先尝试按 username 查找
        Optional<User> userOptional = userRepository.findByUsername(username);
        // 未找到则按 email 哈希查找
        if (userOptional.isEmpty()) {
            String emailHash = aesEncryptionService.hash(username);
            userOptional = userRepository.findByEmailHash(emailHash);
        }
        // 仍未找到则按 phone 哈希查找
        if (userOptional.isEmpty()) {
            String phoneHash = aesEncryptionService.hash(username);
            userOptional = userRepository.findByPhoneHash(phoneHash);
        }

        User user = userOptional.orElseThrow(() -> {
            log.warn("用户不存在: {}", username);
            return new UsernameNotFoundException("用户不存在: " + username);
        });

        return convertToUserDetails(user);
    }

    /**
     * 根据用户ID加载用户详情（供 JwtAuthFilter 使用）
     *
     * @param userId 用户ID
     * @return CustomUserDetails
     * @throws UsernameNotFoundException 用户不存在
     */
    public CustomUserDetails loadUserById(Long userId) throws UsernameNotFoundException {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> {
                    log.warn("用户不存在: userId={}", userId);
                    return new UsernameNotFoundException("用户不存在: userId=" + userId);
                });
        return convertToUserDetails(user);
    }

    /**
     * 将 User 实体转换为 CustomUserDetails
     *
     * @param user 用户实体
     * @return CustomUserDetails
     */
    private CustomUserDetails convertToUserDetails(User user) {
        return CustomUserDetails.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .password(user.getPassword())
                .role(user.getRole())
                .edition(user.getEdition())
                .build();
    }
}
