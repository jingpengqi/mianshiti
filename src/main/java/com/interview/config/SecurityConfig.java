package com.interview.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 安全配置类
 *
 * 【修改原因】2024-07 登录模块修复
 * 1. 注入 BCryptPasswordEncoder 为 Spring Bean，避免各业务类重复 new 实例
 * 2. 所有密码加密/校验统一使用此 Bean，保证盐值算法一致
 * 3. 使用 Spring Security Crypto 模块，与主流 BCrypt 实践对齐
 *
 * 注意：此处仅引入 spring-security-crypto 轻量依赖，
 * 不启用 Spring Security Web 过滤链，不影响现有接口权限控制。
 */
@Configuration
public class SecurityConfig {

    /**
     * BCrypt 密码编码器（Spring Bean）
     *
     * strength=10 是 BCrypt 默认轮数，与广泛使用的 hash 兼容。
     * 若数据库中有其他工具生成的 hash，只要也是 BCrypt 算法即可匹配。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
