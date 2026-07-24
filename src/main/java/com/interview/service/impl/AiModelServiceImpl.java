package com.interview.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.interview.common.exception.BusinessException;
import com.interview.common.result.ResultCode;
import com.interview.config.AiModelProperties;
import com.interview.config.AiModelProperties.AiModelConfig;
import com.interview.dto.ai.AiChatRequest;
import com.interview.dto.ai.AiChatRequest.Message;
import com.interview.dto.ai.AiChatResponse;
import com.interview.dto.ai.ModelInfoDTO;
import com.interview.service.AiModelService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * AI 大模型调用服务实现
 *
 * 【设计说明】
 * 1. 统一使用 OpenAI 兼容格式请求所有模型
 * 2. 根据 modelId 动态匹配 yml 中的模型配置
 * 3. 共用一套 HTTP 调用 + 异常映射逻辑
 * 4. 新增模型只需在 yml 的 ai.models 中添加一项
 *
 * 【异常映射】
 * - API Key 为空/无效 → AI_API_AUTH_ERROR(5003)
 * - HTTP 401/403    → AI_API_AUTH_ERROR(5003)
 * - 模型 ID 不存在   → AI_API_ERROR(5001)
 * - 请求超时        → AI_API_TIMEOUT(5002)
 * - 响应解析失败    → AI_API_TIMEOUT(5004)
 * - 网络错误        → AI_API_ERROR(5001)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiModelServiceImpl implements AiModelService {

    private final AiModelProperties aiModelProperties;
    private final ObjectMapper objectMapper;

    /** OpenAI 兼容的 Chat Completions 接口路径后缀 */
    private static final String CHAT_COMPLETIONS_PATH = "/chat/completions";

    @Override
    public String callModel(String modelId, String prompt, Long userId) {
        // ===== 1. 根据 modelId 查找模型配置 =====
        AiModelConfig config = findModelConfig(modelId);
        log.info("===== 调用 AI 模型: {} ({}) =====", config.getName(), config.getId());

        // ===== 2. 构建请求体（OpenAI 兼容格式） =====
        AiChatRequest request = AiChatRequest.builder()
                .model(config.getModelName())
                .messages(Collections.singletonList(
                        Message.builder().role("user").content(prompt).build()
                ))
                .stream(false)
                .build();

        // ===== 3. 序列化（使用 Jackson，保证字段名正确） =====
        String requestBody;
        try {
            requestBody = objectMapper.writeValueAsString(request);
        } catch (JsonProcessingException e) {
            log.error("AI 请求序列化失败", e);
            throw new BusinessException(ResultCode.AI_API_ERROR, "AI 请求参数序列化失败");
        }

        // ===== 4. 执行 HTTP 调用 =====
        String url = config.getBaseUrl() + CHAT_COMPLETIONS_PATH;
        String apiKey = config.getApiKey();
        int timeout = config.getTimeout();

        log.info("请求地址: {}", url);
        log.info("模型: {}", config.getModelName());
        log.info("超时: {}ms", timeout);
        log.debug("请求体: {}", requestBody);

        String content;
        try {
            content = doHttpCall(url, apiKey, requestBody, timeout);
        } catch (BusinessException e) {
            // 记录调用失败日志，保留原始异常信息
            log.warn("AI 调用失败, modelId={}, code={}, msg={}", modelId, e.getCode(), e.getMessage());
            throw e;
        }

        log.info("AI 响应内容长度: {} 字符", content.length());
        return content;
    }

    @Override
    public List<ModelInfoDTO> getAvailableModels() {
        List<AiModelConfig> models = aiModelProperties.getModels();
        if (models == null || models.isEmpty()) {
            return Collections.emptyList();
        }
        return models.stream()
                .map(ModelInfoDTO::fromConfig)
                .collect(Collectors.toList());
    }

    // ==================== 私有方法 ====================

    /**
     * 根据 modelId 查找模型配置
     */
    private AiModelConfig findModelConfig(String modelId) {
        if (StrUtil.isBlank(modelId)) {
            throw new BusinessException(ResultCode.AI_API_ERROR, "未选择 AI 模型，请刷新页面后重试");
        }

        List<AiModelConfig> models = aiModelProperties.getModels();
        if (models == null || models.isEmpty()) {
            log.error("AI 模型配置为空，请在 application.yml 中配置 ai.models");
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "AI 模型未配置，请联系管理员");
        }

        Optional<AiModelConfig> config = models.stream()
                .filter(m -> modelId.equals(m.getId()))
                .findFirst();

        return config.orElseThrow(() -> {
            String availableIds = models.stream()
                    .map(AiModelConfig::getId)
                    .collect(Collectors.joining(", "));
            log.error("不支持的模型 ID: {}，可用模型: {}", modelId, availableIds);
            return new BusinessException(ResultCode.AI_API_ERROR,
                    "不支持的 AI 模型（" + modelId + "），请刷新页面重新选择");
        });
    }

    /**
     * 执行 HTTP 调用并解析响应
     */
    private String doHttpCall(String url, String apiKey, String requestBody, int timeout) {
        // 校验 API Key
        if (StrUtil.isBlank(apiKey)) {
            throw new BusinessException(ResultCode.AI_API_AUTH_ERROR, "AI 服务 API Key 未配置，请联系管理员");
        }

        // 发送 POST 请求
        HttpResponse response;
        try {
            response = HttpRequest.post(url)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .timeout(timeout)
                    .body(requestBody)
                    .execute();
        } catch (Exception e) {
            // Hutool 在网络异常时会抛运行时异常
            String msg = e.getMessage();
            log.error("HTTP 调用异常: {}", msg, e);

            if (msg != null) {
                if (msg.contains("Read timed out") || msg.contains("timeout") || msg.contains("Timeout")) {
                    throw new BusinessException(ResultCode.AI_API_TIMEOUT,
                            "AI 服务响应超时（超过 " + (timeout / 1000) + " 秒），请减少题目数量后重试");
                }
                if (msg.contains("Connection refused") || msg.contains("connect")) {
                    throw new BusinessException(ResultCode.AI_API_ERROR, "AI 服务连接失败，请检查网络");
                }
                if (msg.contains("401") || msg.contains("403") || msg.contains("Unauthorized")) {
                    throw new BusinessException(ResultCode.AI_API_AUTH_ERROR, "AI 服务认证失败，请检查 API Key");
                }
            }
            throw new BusinessException(ResultCode.AI_API_ERROR, "AI 服务调用失败: " + e.getMessage());
        }

        // ===== 检查 HTTP 状态码 =====
        int httpStatus = response.getStatus();
        String responseBody = response.body();

        log.debug("HTTP 状态码: {}, 响应: {}", httpStatus, StrUtil.sub(responseBody, 0, 500));

        if (httpStatus == 401 || httpStatus == 403) {
            throw new BusinessException(ResultCode.AI_API_AUTH_ERROR,
                    "AI 服务认证失败（API Key 无效或已过期），请联系管理员更新密钥");
        }
        if (httpStatus >= 500) {
            throw new BusinessException(ResultCode.AI_API_ERROR,
                    "AI 服务暂时不可用（HTTP " + httpStatus + "），请稍后重试");
        }
        if (httpStatus != 200) {
            String errorMsg = extractErrorMsg(responseBody);
            throw new BusinessException(ResultCode.AI_API_ERROR,
                    "AI 服务异常" + (errorMsg != null ? ": " + errorMsg : ""));
        }

        // ===== 响应判空 =====
        if (StrUtil.isBlank(responseBody)) {
            throw new BusinessException(ResultCode.AI_API_ERROR, "AI 服务无响应，请稍后重试");
        }

        // ===== 解析 JSON 响应 =====
        AiChatResponse chatResponse;
        try {
            chatResponse = objectMapper.readValue(responseBody, AiChatResponse.class);
        } catch (Exception e) {
            log.error("AI 响应 JSON 解析失败: {}", responseBody, e);
            throw new BusinessException(ResultCode.AI_API_ERROR, "AI 服务返回数据格式异常");
        }

        // ===== 提取 content =====
        if (chatResponse.getChoices() == null || chatResponse.getChoices().isEmpty()) {
            log.error("AI 响应 choices 为空: {}", responseBody);
            throw new BusinessException(ResultCode.AI_API_ERROR, "AI 返回内容为空，请重新生成");
        }

        String content = chatResponse.getChoices().get(0).getMessage().getContent();
        if (StrUtil.isBlank(content)) {
            log.error("AI 响应 content 为空: {}", responseBody);
            throw new BusinessException(ResultCode.AI_API_ERROR, "AI 返回内容为空，请重新生成");
        }

        // 清理可能的 markdown 代码块包裹
        content = cleanContent(content.trim());
        log.debug("清理后的内容(前300字): {}", StrUtil.sub(content, 0, 300));

        return content;
    }

    /**
     * 从错误响应体中提取错误消息
     */
    private String extractErrorMsg(String responseBody) {
        if (StrUtil.isBlank(responseBody)) return null;
        try {
            // 兼容不同模型的错误格式：{ "error": { "message": "..." } } 或 { "message": "..." }
            com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(responseBody);

            // 尝试 error.message
            com.fasterxml.jackson.databind.JsonNode error = root.get("error");
            if (error != null) {
                com.fasterxml.jackson.databind.JsonNode msg = error.get("message");
                if (msg != null) return msg.asText();
            }

            // 尝试顶层 message
            com.fasterxml.jackson.databind.JsonNode message = root.get("message");
            if (message != null) return message.asText();

            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 清理 AI 返回内容中的 markdown 代码块包裹，提取纯净 JSON 字符串
     *
     * 【修改原因 v2】
     * 1. 原实现先用 replaceAll 全局替换 ``` 标记，这会破坏 JSON 内部（如编程题答案）中的代码块内容
     * 2. 移除 content.replace("\\\"", "\"") 操作，它会破坏 JSON 中合法的转义双引号，导致解析失败
     * 3. 新策略：优先通过定位第一个 { 和最后一个 } 直接截取 JSON 主体，避免对 JSON 内容做任何修改
     * 4. 如果直接定位失败（极少见），再尝试移除 ``` 标记后重试
     */
    private String cleanContent(String content) {
        if (StrUtil.isBlank(content)) return content;
        content = content.trim();

        // 1. 【修改 v2】优先直接定位 JSON 对象边界截取（不修改 {} 内部任何内容）
        //    避免 replaceAll 全局替换 ``` 破坏编程题答案等含代码块的 JSON 字段
        int jsonStart = content.indexOf('{');
        int jsonEnd = content.lastIndexOf('}');
        if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
            return content.substring(jsonStart, jsonEnd + 1).trim();
        }

        // 2. 【兜底 v2】如果找不到完整 {}，尝试移除 ``` 标记后再定位
        String cleaned = content.replaceAll("(?s)```[\\w]*\\s*", "").trim();
        jsonStart = cleaned.indexOf('{');
        jsonEnd = cleaned.lastIndexOf('}');
        if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
            return cleaned.substring(jsonStart, jsonEnd + 1).trim();
        }

        // 3. 【兜底 v2】实在无法提取标准 JSON，返回原始内容交由解析器自行尝试
        return content;
    }
}
