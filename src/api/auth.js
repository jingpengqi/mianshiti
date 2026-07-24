import request from './request'

/** 认证 API */

/**
 * 登录
 * POST /api/auth/login
 */
export function login(data) {
  return request({
    url: '/auth/login',
    method: 'post',
    data,
  })
}
