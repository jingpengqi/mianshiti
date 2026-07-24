package com.interview.config;

/**
 * 【已废弃】Coze 单模型配置，由 AiModelProperties 替代。
 * 保留此文件仅为避免编译错误，请使用 AiModelProperties。
 *
 * @deprecated since 多模型改造 — 使用 {@link AiModelProperties}
 */
@Deprecated
// @Component  — 注释掉 @Component 和 @ConfigurationProperties 防止 Spring 自动绑定
// @ConfigurationProperties(prefix = "coze")
public class CozeProperties {
}
