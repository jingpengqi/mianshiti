package com.interview.dto.question;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 试题生成请求 DTO（前端 → 后端）
 *
 * 【改造说明】
 * 新增 modelId 字段，用户从前端下拉选择大模型。
 */
@Data
public class QuestionGenerateReqDTO {

    /** 岗位名称，如 "Java后端开发工程师" */
    @NotBlank(message = "岗位名称不能为空")
    private String positionName;

    /** 工作年限，如 "3-5年" */
    @NotBlank(message = "工作年限不能为空")
    private String workYear;

    /** 难度：初级 / 中级 / 高级 */
    @NotBlank(message = "难度级别不能为空")
    private String level;

    /** 题型：选择题 / 简答题 / 编程题 */
    @NotBlank(message = "题型不能为空")
    private String questionType;

    /** 题目数量（1-20） */
    @NotNull(message = "题目数量不能为空")
    @Min(value = 1, message = "题目数量最少为1")
    @Max(value = 20, message = "题目数量最多为20")
    private Integer questionNum;

    /**
     * 【新增】选中的大模型标识
     * 对应 ai.models[].id，如 "deepseek-chat"、"qwen-plus"
     */
    @NotBlank(message = "请选择 AI 模型")
    private String modelId;
}
