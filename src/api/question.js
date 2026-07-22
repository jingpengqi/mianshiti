import request from './request'

/** 试题 API */

/**
 * AI 生成面试题
 * POST /api/question/generate?userId={userId}
 */
export function generateQuestions(userId, data) {
  return request({
    url: '/question/generate',
    method: 'post',
    params: { userId },
    data,
  })
}

/**
 * 分页查询我的历史试题
 * GET /api/question/page?userId={userId}&pageNum=&pageSize=&jobTitle=&difficulty=
 */
export function getQuestionPage(userId, params) {
  return request({
    url: '/question/page',
    method: 'get',
    params: { userId, ...params },
  })
}

/**
 * 查询试题详情
 * GET /api/question/{id}?userId={userId}
 */
export function getQuestionDetail(id, userId) {
  return request({
    url: `/question/${id}`,
    method: 'get',
    params: { userId },
  })
}
