package com.interview.dto.coze;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 扣子 Chat Completions 响应 DTO（Coze API → 后端）
 */
@Data
public class CozeChatResponseDTO {

    /** 状态码，0 表示成功 */
    private int code;

    /** 提示信息 */
    private String msg;

    /** 响应数据 */
    private CozeChatData data;

    @Data
    public static class CozeChatData {

        /** 对话 ID */
        private String id;

        /** 会话 ID */
        @JsonProperty("conversation_id")
        private String conversationId;

        /** 智能体 ID */
        @JsonProperty("bot_id")
        private String botId;

        /** 角色：assistant */
        private String role;

        /** 回答内容（JSON 字符串，包含面试题数据） */
        private String content;

        /** 内容类型：text */
        @JsonProperty("content_type")
        private String contentType;
    }
}
