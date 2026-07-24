package com.interview.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 幂等/限流配置
 *
 * 开发环境可将 enabled 设为 false 以关闭限流，方便调试大模型生成接口。
 * 生产环境务必保持 enabled=true。
 */
@Data
@Component
@ConfigurationProperties(prefix = "idempotent")
public class IdempotentProperties {

    /** 是否启用接口幂等防重 */
    private boolean enabled = true;

    /** 防重窗口（毫秒），同一参数在此时间内禁止重复提交 */
    private long windowMs = 5000;
}
