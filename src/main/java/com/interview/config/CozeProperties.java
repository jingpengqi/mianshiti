package com.interview.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 扣子 Coze API 配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "coze")
public class CozeProperties {

    /** API 密钥 */
    private String apiKey;

    /** 智能体 Bot ID */
    private String botId;

    /** API 基础地址 */
    private String baseUrl = "https://api.coze.cn";

    /** 请求超时（毫秒） */
    private int timeout = 60000;
}
