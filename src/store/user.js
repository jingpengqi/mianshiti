import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getToken, setToken, removeToken } from '@/utils/storage'

/**
 * 用户状态管理
 */
export const useUserStore = defineStore('user', () => {
  // ============ 状态 ============
  const token = ref(getToken() || '')
  const userInfo = ref(null)

  // ============ 操作 ============

  /**
   * 登录成功，保存 Token
   */
  function login(tokenValue, info) {
    token.value = tokenValue
    userInfo.value = info
    setToken(tokenValue)
  }

  /**
   * 退出登录，清除状态
   */
  function logout() {
    token.value = ''
    userInfo.value = null
    removeToken()
  }

  /**
   * 是否已登录
   */
  function isLoggedIn() {
    return !!token.value
  }

  return {
    token,
    userInfo,
    login,
    logout,
    isLoggedIn,
  }
})
