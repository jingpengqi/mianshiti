package com.interview.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 面试试题表
 */
@Data
@TableName("question")
public class InterviewQuestion {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 所属用户ID
     */
    private Long userId;

    /**
     * 岗位名称，如"Java后端"
     */
    private String jobTitle;

    /**
     * 工作年限，如"3-5年"
     */
    private String yearsOfExp;

    /**
     * 难度：easy/medium/hard
     */
    private String difficulty;

    /**
     * 题型：multiple-choice / short-answer / coding / scenario
     */
    private String questionType;

    /**
     * 题目标题/题干
     */
    private String title;

    /**
     * 题目完整内容（含选项、代码等，JSON格式）
     */
    private String content;

    /**
     * 参考答案/解析
     */
    private String answer;

    /**
     * 标签，逗号分隔，如"JVM,并发"
     */
    private String tags;

    /**
     * 扣子对话ID（用于追溯）
     */
    private String cozeConversationId;

    /**
     * 生成时的原始参数（JSON）
     */
    private String generateParams;

    /**
     * 状态：0-草稿 1-正常 2-已删除
     */
    private Integer status;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 逻辑删除：0-未删 1-已删
     */
    @TableLogic
    private Integer isDeleted;
}
