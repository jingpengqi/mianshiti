package com.interview.dto.favorite;

import lombok.Data;

/**
 * 收藏分页查询请求 DTO
 */
@Data
public class FavoritePageReqDTO {

    /** 页码，默认 1 */
    private int pageNum = 1;

    /** 每页条数，默认 10 */
    private int pageSize = 10;
}
