import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

/**
 * Axios 实例
 *
 * 【扩展超时支持】调用方传入 config.timeout 即可覆盖默认值。
 * 【修改原因 v2】全局超时从 15s 提升至 60s，兼容 AI 大模型较长响应时间。
 * 大模型生成接口（question/generate）使用 120s。
 */
const request = axios.create({
  baseURL: '/api',
  timeout: 60000,
  headers: {
    'Content-Type': 'application/json',
  },
})

// ======================== 请求拦截器 ========================

request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    console.log(`[HTTP] ${config.method?.toUpperCase()} ${config.url} timeout=${config.timeout}ms`)
    return config
  },
  (error) => {
    console.error('[HTTP] Request interceptor error:', error)
    return Promise.reject(error)
  }
)

// ======================== 响应拦截器 ========================

/**
 * 后端业务错误码 → 前端友好提示文案
 *
 * 【错误码映射 v3】2024-07
 * 1003 → 密码错误
 * 5000 → 数据库异常
 * 5001 → AI 网络/解析错误
 * 5002 → AI 超时
 * 5003 → AI 认证失败
 * 5004 → AI 请求超频
 */
const BUSINESS_ERROR_MESSAGES = {
  1003: '密码错误，请重新输入',
  5000: '数据库操作失败，请稍后重试',
  5001: 'AI 返回数据格式异常，请重新生成。如持续失败，建议更换 AI 模型或减少题目数量后重试',
  5002: 'AI 生成超时，请减少题目数量或稍后重试',
  5003: 'AI 服务认证失败，请联系管理员检查 API 密钥',
  5004: 'AI 服务请求过于频繁，请稍后重试',
}

const HTTP_STATUS_MESSAGES = {
  400: '请求参数错误',
  401: '未登录或Token已过期',
  403: '无权限访问',
  404: '请求资源不存在',
  405: '请求方式不支持',
  500: '服务器内部错误',
  502: '后端服务未启动或数据库配置错误，请检查服务运行状态',
  503: '服务暂不可用',
}

request.interceptors.response.use(
  (response) => {
    const res = response.data

    if (res.code === undefined || res.code === null) {
      return res
    }

    if (res.code !== 200) {
      // 打印完整错误到控制台
      console.error(`[HTTP] 业务错误: url=${response.config?.url}, code=${res.code}, message="${res.message}"`)
      console.error(`[HTTP] 完整响应数据:`, JSON.stringify(res, null, 2))

      // 优先使用后端返回的 message，若无则查前端映射表
      const displayMsg = res.message || BUSINESS_ERROR_MESSAGES[res.code] || '请求失败'
      ElMessage.error(displayMsg)

      if (res.code === 401) {
        localStorage.removeItem('token')
        router.push('/login')
      }

      return Promise.reject(new Error(displayMsg))
    }

    return res.data
  },
  (error) => {
    const config = error.config || {}
    const urlDesc = `${config.method?.toUpperCase() || '???'} ${config.url || '???'}`

    if (error.code === 'ECONNABORTED') {
      const timeout = config.timeout || 15000
      console.error(`[HTTP] 请求超时: ${urlDesc}, 超时时间=${timeout}ms`, error.message)
      ElMessage.error(`请求超时(${timeout / 1000}s)，请稍后重试`)
    } else if (error.response) {
      const status = error.response.status
      const responseData = error.response.data
      console.error(`[HTTP] 服务端错误: ${urlDesc}, status=${status}`, { responseData })

      const serverMsg = responseData?.message
      if (serverMsg) {
        ElMessage.error(serverMsg)
      } else if (status === 502) {
        console.error(`[HTTP] 502 Bad Gateway: 后端服务没有正常监听端口`)
        ElMessage.error('后端服务未启动或数据库配置错误，请检查服务运行状态')
      } else {
        ElMessage.error(HTTP_STATUS_MESSAGES[status] || `请求失败(${status})`)
      }
    } else if (error.message?.includes('timeout') || error.message?.includes('Timeout')) {
      console.error(`[HTTP] 请求超时(兜底): ${urlDesc}`, error.message)
      ElMessage.error('请求超时，请检查网络后重试')
    } else {
      console.error(`[HTTP] 网络异常: ${urlDesc}`, {
        message: error.message,
        code: error.code,
        stack: error.stack,
      })
      ElMessage.error('网络异常，请检查网络连接')
    }

    return Promise.reject(error)
  }
)

export default request
