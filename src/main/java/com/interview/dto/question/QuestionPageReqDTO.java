package com.interview.dto.question;

import lombok.Data;

/**
 * 试题分页查询请求 DTO
 */
@Data
public class QuestionPageReqDTO {

    /** 页码，默认 1 */
    private int pageNum = 1;

    /** 每页条数，默认 10 */
    private int pageSize = 10;

    /** 岗位名称（可选筛选） */
    private String jobTitle;

    /** 难度（可选筛选）：easy / medium / hard */
    private String difficulty;
}
