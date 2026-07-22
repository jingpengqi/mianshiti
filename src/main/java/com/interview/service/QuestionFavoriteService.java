package com.interview.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.interview.dto.common.PageRespDTO;
import com.interview.dto.favorite.FavoritePageItemDTO;
import com.interview.dto.favorite.FavoritePageReqDTO;
import com.interview.entity.QuestionFavorite;

/**
 * 试题收藏 Service 接口
 */
public interface QuestionFavoriteService extends IService<QuestionFavorite> {

    /**
     * 收藏 / 取消收藏（切换）
     *
     * @param userId     当前用户 ID
     * @param questionId 试题 ID
     * @return true=已收藏  false=已取消收藏
     */
    Boolean toggleFavorite(Long userId, Long questionId);

    /**
     * 分页查询收藏列表
     *
     * @param userId 当前用户 ID
     * @param req    分页参数
     * @return 收藏列表（含试题基本信息）
     */
    PageRespDTO<FavoritePageItemDTO> pageFavorites(Long userId, FavoritePageReqDTO req);
}
