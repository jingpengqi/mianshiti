package com.interview.config;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.List;

/**
 * AI 大模型配置 —— 从 application.yml 的 ai.models 数组读取
 *
 * 【改造说明】
 * 1. 移除 @Component 上的 @Lazy 会导致项目启动时不加载配置，
 *    改为 @Lazy 显式标注，第一次调用 getModels() 时才触发绑定。
 * 2. getAvailableModels() 只读内存，不查数据库，O(1) 级返回。
 * 3. 新增模型只需在 yml 中添加一项，无需修改 Java 代码。
 */
@Slf4j
@Data
@Component
@Lazy      // 懒加载：项目启动时不初始化，第一次调用时才从 yml 读取
@ConfigurationProperties(prefix = "ai")
public class AiModelProperties {

    /** 所有可用大模型配置列表 */
    private List<AiModelConfig> models;

    @PostConstruct
    public void init() {
        int count = models != null ? models.size() : 0;
        log.info("AI 模型配置已加载(懒加载), 共 {} 个模型: {}",
                count, models != null ? models.stream().map(AiModelConfig::getId).collect(java.util.stream.Collectors.joining(", ")) : "无");
    }

    /**
     * 单个大模型配置
     */
    @Data
    public static class AiModelConfig {
        /** 模型唯一标识，前端下拉框绑定此值 */
        private String id;

        /** 模型展示名称，前端下拉框展示 */
        private String name;

        /** API 基础地址（含版本路径，代码自动追加 /chat/completions） */
        private String baseUrl;

        /** API 密钥 */
        private String apiKey;

        /** 模型名称（请求体中 model 字段值） */
        private String modelName;

        /** 请求超时（毫秒） */
        private int timeout = 120000;
    }
}
