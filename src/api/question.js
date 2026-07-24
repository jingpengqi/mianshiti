import request from './request'

/** 试题 API */

/**
 * 获取可用 AI 模型列表（供下拉框渲染）
 *
 * 【超时说明】模型列表只读内存，不涉及数据库，使用 5s 短超时。
 * 若超时说明后端负载高或服务异常，快速降级展示。
 * GET /api/question/models
 */
export function getModelList() {
  return request({
    url: '/question/models',
    method: 'get',
    // 模型列表接口只读内存，5s 足够
    timeout: 5000,
  })
}

/**
 * AI 生成面试题（大模型接口）
 *
 * 【超时说明】大模型生成耗时较长，使用 60s 超时。
 * 若超时可能是 AI 服务响应慢或网络问题。
 * POST /api/question/generate?userId={userId}
 */
export function generateQuestions(userId, data) {
  return request({
    url: '/question/generate',
    method: 'post',
    params: { userId },
    data,
    // 大模型生成接口：60s 超时（原 120s，根据实际测试调整）
    timeout: 60000,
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
