package com.interview.dto.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * 统一 AI 大模型响应体 DTO（兼容 OpenAI API 格式）
 *
 * 主流国产大模型均返回此格式：
 * {
 *   "choices": [{"message": {"content": "..."}}]
 * }
 *
 * 使用 @JsonIgnoreProperties(ignoreUnknown = true) 忽略 id、usage 等无关字段。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class AiChatResponse {

    /** 响应选择列表 */
    private List<Choice> choices;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Choice {
        /** 选项索引 */
        private int index;

        /** 消息体 */
        private Message message;

        @Data
        @JsonIgnoreProperties(ignoreUnknown = true)
        public static class Message {
            /** 角色：assistant */
            private String role;

            /** AI 生成的文本内容（核心提取目标） */
            private String content;
        }
    }
}
