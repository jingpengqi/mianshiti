package com.interview.dto.coze;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 扣子 Chat Completions 请求 DTO（后端 → Coze API）
 *
 * 对应 POST https://api.coze.cn/v1/chat/completions
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CozeChatRequestDTO {

    /** 智能体 ID */
    @JsonProperty("bot_id")
    private String botId;

    /** 用户标识（用于区分对话上下文） */
    @JsonProperty("user_id")
    private String userId;

    /** 提问内容（即组装后的 Prompt） */
    private String query;

    /** 是否流式返回，同步调用设为 false */
    private boolean stream = false;
}
