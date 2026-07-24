package com.interview.util;

/**
 * 【已废弃】Coze API 调用工具类，由 AiModelServiceImpl 替代。
 * <p>
 * 多模型改造后，所有 AI 调用统一走 {@link com.interview.service.impl.AiModelServiceImpl}。
 * 此文件保留仅为参考，不再被 Spring 扫描。
 *
 * @deprecated since 多模型改造 — 使用 {@link com.interview.service.impl.AiModelServiceImpl}
 */
@Deprecated
// @Component  — 注释掉，防止 Spring 自动注入
public class CozeApiUtil {
}
