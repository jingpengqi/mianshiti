import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

/**
 * Axios 实例 — 封装请求拦截 / 响应拦截
 *
 * 对接后端统一 Result 格式：
 * {
 *   code: number,    // 200=成功，其他=失败
 *   message: string,
 *   data: any
 * }
 */
const request = axios.create({
  // 所有请求以 /api 开头，开发环境通过 Vite proxy 转发到后端
  baseURL: '/api',
  // 请求超时时间：15 秒
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
})

// ======================== 请求拦截器 ========================

request.interceptors.request.use(
  (config) => {
    // 从 localStorage 读取 Token
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

// ======================== 响应拦截器 ========================

request.interceptors.response.use(
  (response) => {
    const res = response.data

    // 后端统一返回 Result 包裹，data 中必有 code 字段
    if (res.code === undefined || res.code === null) {
      // 非标准 Result 结构，直接返回原始数据
      return res
    }

    if (res.code !== 200) {
      // 业务错误：统一弹提示
      ElMessage.error(res.message || '请求失败')

      // Token 过期或未登录，跳回登录页
      if (res.code === 401) {
        localStorage.removeItem('token')
        router.push('/login')
      }

      return Promise.reject(new Error(res.message || '请求失败'))
    }

    // code === 200，返回 Result.data 部分给调用方
    return res.data
  },
  (error) => {
    // 网络错误 / 超时
    if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请检查网络后重试')
    } else if (error.response) {
      const status = error.response.status
      const messages = {
        400: '请求参数错误',
        401: '未登录或Token已过期',
        403: '无权限访问',
        404: '请求资源不存在',
        405: '请求方式不支持',
        500: '服务器内部错误',
        503: '服务暂不可用',
      }
      ElMessage.error(messages[status] || `请求失败(${status})`)
    } else {
      ElMessage.error('网络异常，请检查网络连接')
    }
    return Promise.reject(error)
  }
)

export default request
