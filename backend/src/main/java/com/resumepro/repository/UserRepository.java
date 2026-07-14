package com.resumepro.repository;

import com.resumepro.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 用户仓库接口
 * <p>
 * 提供用户实体的持久化操作，包含按 email、phone、username 查询等方法，
 * 供 {@link com.resumepro.security.CustomUserDetailsService} 等组件使用。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * 根据邮箱哈希查询用户
     * <p>
     * 由于 AES-GCM 使用随机 IV，email 列无法直接等值查询，
     * 因此使用 HMAC-SHA256 哈希作为查找索引。
     *
     * @param emailHash 邮箱的 HMAC-SHA256 哈希
     * @return 用户 Optional
     */
    Optional<User> findByEmailHash(String emailHash);

    /**
     * 根据手机号哈希查询用户
     *
     * @param phoneHash 手机号的 HMAC-SHA256 哈希
     * @return 用户 Optional
     */
    Optional<User> findByPhoneHash(String phoneHash);

    /**
     * 根据用户名查询用户
     *
     * @param username 用户名
     * @return 用户 Optional
     */
    Optional<User> findByUsername(String username);

    /**
     * 判断邮箱哈希是否已存在
     *
     * @param emailHash 邮箱的 HMAC-SHA256 哈希
     * @return 是否存在
     */
    boolean existsByEmailHash(String emailHash);

    /**
     * 判断手机号哈希是否已存在
     *
     * @param phoneHash 手机号的 HMAC-SHA256 哈希
     * @return 是否存在
     */
    boolean existsByPhoneHash(String phoneHash);
}
