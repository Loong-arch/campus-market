// Axios 统一封装
// 1. 统一 baseURL（经 vite 代理转发到 SpringBoot 后端）
// 2. 请求拦截：自动携带 JWT Token（后端约定 Authorization 头直接放 token，不加 Bearer）
// 3. 响应拦截：统一处理后端 Result{code,message,data}，成功返回 data，失败弹错并处理登录态

import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, removeToken } from '@/utils/auth'

const request = axios.create({
  baseURL: '/api', // 由 vite.config.js 代理到 http://localhost:8080
  timeout: 15000
})

// ---------- 请求拦截器 ----------
request.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      // 后端 TokenInterceptor 直接读取 Authorization 头（无 Bearer 前缀）
      config.headers.Authorization = token
    }
    return config
  },
  (error) => Promise.reject(error)
)

// ---------- 响应拦截器 ----------
request.interceptors.response.use(
  (response) => {
    // 二进制流（如下载）直接返回原始响应
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    // 后端统一返回 { code, message, data }
    if (res && res.code === 200) {
      // 成功：直接返回业务数据 data，调用方无需再取 .data
      return res.data
    }
    // 未登录/登录过期：清除 token 并跳转登录页
    if (res && res.code === 401) {
      removeToken()
      ElMessage.error(res.message || '登录已过期，请重新登录')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
      return Promise.reject(new Error(res.message || '未登录'))
    }
    // 其他业务错误码（400/403/500/1005验证码错误/2002余额不足/3001超退货时限等）
    ElMessage.error(res?.message || '请求失败')
    return Promise.reject(new Error(res?.message || '请求失败'))
  },
  (error) => {
    // HTTP 层错误（网络异常、超时等）
    ElMessage.error(error.message || '网络异常，请稍后重试')
    return Promise.reject(error)
  }
)

export default request
