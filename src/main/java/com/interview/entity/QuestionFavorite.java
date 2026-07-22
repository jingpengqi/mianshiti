package com.interview.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 试题收藏表
 */
@Data
@TableName("favorite")
public class QuestionFavorite {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 试题ID
     */
    private Long questionId;

    /**
     * 收藏备注/标签
     */
    private String remark;

    /**
     * 收藏时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 逻辑删除：0-未删 1-已删
     */
    @TableLogic
    private Integer isDeleted;
}
