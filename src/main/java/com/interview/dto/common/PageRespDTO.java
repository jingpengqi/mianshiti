package com.interview.dto.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 通用分页响应 DTO
 */
@Data
@AllArgsConstructor
public class PageRespDTO<T> {

    /** 总记录数 */
    private long total;

    /** 当前页码 */
    private long pageNum;

    /** 每页条数 */
    private long pageSize;

    /** 当前页数据 */
    private List<T> list;

    /**
     * 从 MyBatis-Plus IPage 构建
     */
    public static <T> PageRespDTO<T> of(IPage<?> page, List<T> list) {
        return new PageRespDTO<>(page.getTotal(), page.getCurrent(), page.getSize(), list);
    }
}
