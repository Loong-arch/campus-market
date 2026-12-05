// 认证模块 API：登录、注册、验证码
import request from './request'

/** 登录：返回 JWT Token 字符串 */
export function login(data) {
  return request({ url: '/auth/login', method: 'post', data })
}

/** 普通用户注册（JSON body，含验证码） */
export function registerUser(data) {
  return request({ url: '/auth/register/user', method: 'post', data })
}

/** 商家注册（multipart：表单字段 + 营业执照/身份证图片 + 验证码） */
export function registerMerchant(formData) {
  return request({
    url: '/auth/register/merchant',
    method: 'post',
    headers: { 'Content-Type': 'multipart/form-data' },
    data: formData
  })
}

/**
 * 获取验证码图片地址（用于 <img src> 直接显示）
 * 后端返回 PNG 图片流，验证码文本存 session（同源代理下 cookie 自动携带）
 * 加时间戳强制刷新，避免浏览器缓存旧图
 */
export function getCaptchaUrl() {
  return '/api/captcha?t=' + Date.now()
}
