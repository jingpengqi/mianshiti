import request from './request'

/** 收藏 API */

/**
 * 收藏 / 取消收藏
 * POST /api/favorite/toggle?userId={userId}&questionId={questionId}
 */
export function toggleFavorite(userId, questionId) {
  return request({
    url: '/favorite/toggle',
    method: 'post',
    params: { userId, questionId },
  })
}

/**
 * 分页查询收藏列表
 * GET /api/favorite/page?userId={userId}&pageNum=&pageSize=
 */
export function getFavoritePage(userId, params) {
  return request({
    url: '/favorite/page',
    method: 'get',
    params: { userId, ...params },
  })
}
