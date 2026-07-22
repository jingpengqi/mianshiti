package com.interview.dto.coze;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

/**
 * 扣子 AI 返回的面试题结构化内容（从 Coze 响应的 content 字段中解析）
 *
 * Coze 的 content 字段是一个 JSON 字符串，格式为：
 * {"questions":[{"title":"...","content":"...","answer":"...","questionType":"...","tags":"..."}]}
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CozeQuestionResultDTO {

    /** 面试题列表 */
    private List<QuestionItem> questions;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class QuestionItem {

        /** 题目标题 / 题干 */
        private String title;

        /** 题目完整内容（选择题含选项，编程题含代码模板） */
        private String content;

        /** 参考答案与解析 */
        private String answer;

        /** 题型（选择题 / 简答题 / 编程题） */
        private String questionType;

        /** 标签，逗号分隔 */
        private String tags;
    }
}
