package com.interview.util;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONUtil;
import com.interview.common.exception.BusinessException;
import com.interview.common.result.ResultCode;
import com.interview.config.CozeProperties;
import com.interview.dto.coze.CozeChatRequestDTO;
import com.interview.dto.coze.CozeChatResponseDTO;
import com.interview.dto.coze.CozeChatResponseDTO.CozeChatData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 扣子 Coze API 调用工具类
 *
 * 职责：
 * 1. 组装 HTTP 请求头（Authorization）
 * 2. 发送请求到 Coze Chat Completions API
 * 3. 解析响应，提取 content 内容
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CozeApiUtil {

    private final CozeProperties cozeProperties;

    /** 扣子 Chat Completions 接口路径 */
    private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";

    /**
     * 调用扣子智能体，获取 AI 回答
     *
     * @param request 请求参数
     * @return AI 响应文本（content 字段）
     * @throws BusinessException 当 API 调用失败时抛出
     */
    public String callCozeChat(CozeChatRequestDTO request) {
        // 1. 校验配置
        String apiKey = cozeProperties.getApiKey();
        if (StrUtil.isBlank(apiKey)) {
            log.error("Coze API Key 未配置");
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "扣子AI服务未正确配置，请联系管理员");
        }

        // 2. 构建请求 URL
        String url = cozeProperties.getBaseUrl() + CHAT_COMPLETIONS_PATH;
        String requestBody = JSONUtil.toJsonStr(request);

        log.info("===== 调用扣子 AI 智能体 =====");
        log.info("请求地址: {}", url);
        log.info("Bot ID: {}", request.getBotId());
        log.info("User ID: {}", request.getUserId());
        log.info("请求内容: {}", request.getQuery());

        try {
            // 3. 发送 POST 请求（使用 Hutool）
            String responseBody = HttpRequest.post(url)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(cozeProperties.getTimeout())
                    .body(requestBody)
                    .execute()
                    .body();

            log.info("扣子原始响应: {}", responseBody);

            if (StrUtil.isBlank(responseBody)) {
                log.error("扣子 API 返回为空");
                throw new BusinessException(ResultCode.COZE_API_ERROR, "AI 服务无响应，请稍后重试");
            }

            // 4. 解析响应
            CozeChatResponseDTO response = JSONUtil.toBean(responseBody, CozeChatResponseDTO.class);

            // 5. 检查业务状态码
            if (response.getCode() != 0) {
                log.error("扣子 API 返回异常: code={}, msg={}", response.getCode(), response.getMsg());
                throw new BusinessException(ResultCode.COZE_API_ERROR,
                        "AI 服务异常: " + (StrUtil.isNotBlank(response.getMsg()) ? response.getMsg() : "未知错误"));
            }

            // 6. 提取 content 字段
            CozeChatData data = response.getData();
            if (data == null || StrUtil.isBlank(data.getContent())) {
                log.error("扣子返回数据为空: {}", responseBody);
                throw new BusinessException(ResultCode.COZE_API_ERROR, "AI 返回内容为空，请重新生成");
            }

            String content = data.getContent().trim();
            log.info("AI 响应内容长度: {} 字符", content.length());

            // 7. 清理可能的 markdown 代码块标记
            content = cleanContent(content);
            log.info("清理后的 JSON: {}", StrUtil.sub(content, 0, 500));

            return content;

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用扣子 API 发生异常", e);

            // 区分超时异常
            String msg = e.getMessage();
            if (msg != null && (msg.contains("timeout") || msg.contains("Timeout") || msg.contains("Read timed out"))) {
                throw new BusinessException(ResultCode.COZE_API_TIMEOUT, "AI 服务响应超时，请稍后重试");
            }
            throw new BusinessException(ResultCode.COZE_API_ERROR, "AI 服务调用失败: " + e.getMessage());
        }
    }

    /**
     * 清理 AI 返回内容中的 markdown 代码块包裹
     * 有些情况下 AI 会用 ```json ... ``` 包裹 JSON
     */
    private String cleanContent(String content) {
        if (content.startsWith("```")) {
            // 移除 ```json 或 ``` 开头
            int start = content.indexOf('\n');
            if (start != -1) {
                content = content.substring(start + 1);
            }
            // 移除结尾的 ```
            int end = content.lastIndexOf("```");
            if (end != -1) {
                content = content.substring(0, end);
            }
            content = content.trim();
        }
        return content;
    }
}
