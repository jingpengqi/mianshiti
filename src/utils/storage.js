/**
 * localStorage 工具封装
 * 统一管理存储键名和序列化
 */

const KEYS = {
  TOKEN: 'token',
  USER_INFO: 'userInfo',
}

/**
 * 存储 Token
 */
export function setToken(token) {
  localStorage.setItem(KEYS.TOKEN, token)
}

/**
 * 获取 Token
 */
export function getToken() {
  return localStorage.getItem(KEYS.TOKEN)
}

/**
 * 移除 Token
 */
export function removeToken() {
  localStorage.removeItem(KEYS.TOKEN)
}

/**
 * 存储用户信息
 */
export function setUserInfo(userInfo) {
  localStorage.setItem(KEYS.USER_INFO, JSON.stringify(userInfo))
}

/**
 * 获取用户信息
 */
export function getUserInfo() {
  const raw = localStorage.getItem(KEYS.USER_INFO)
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch {
    return null
  }
}

/**
 * 清除所有登录态
 */
export function clearAuth() {
  removeToken()
  localStorage.removeItem(KEYS.USER_INFO)
}
