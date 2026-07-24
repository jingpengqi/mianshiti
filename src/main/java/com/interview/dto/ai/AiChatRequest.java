package com.interview.dto.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 统一 AI 大模型请求体 DTO（兼容 OpenAI API 格式）
 *
 * 主流国产大模型（DeepSeek、Qwen、GLM、Doubao 等）均兼容此格式：
 * {
 *   "model": "model-name",
 *   "messages": [{"role": "user", "content": "..."}],
 *   "stream": false
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiChatRequest {

    /** 模型名称（如 deepseek-chat、qwen-plus） */
    private String model;

    /** 消息列表 */
    private List<Message> messages;

    /** 是否流式输出，同步调用固定 false */
    private boolean stream = false;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Message {
        /** 角色：user / assistant / system */
        private String role;

        /** 消息内容 */
        private String content;
    }
}
