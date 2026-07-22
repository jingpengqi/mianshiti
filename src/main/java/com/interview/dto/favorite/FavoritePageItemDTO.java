package com.interview.dto.favorite;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 收藏分页列表项 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FavoritePageItemDTO {

    /** 收藏记录 ID */
    private Long id;

    /** 试题 ID */
    private Long questionId;

    /** 岗位名称（冗余展示） */
    private String jobTitle;

    /** 难度 */
    private String difficulty;

    /** 题目标题 */
    private String title;

    /** 题型 */
    private String questionType;

    /** 标签 */
    private String tags;

    /** 收藏时间 */
    private LocalDateTime createTime;
}
