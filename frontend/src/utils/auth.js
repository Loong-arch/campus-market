// 前端 Token 与身份信息管理工具
// 后端签发的 JWT 载荷包含 userId 与 role，前端解析以判断角色
//
// 存储位置：sessionStorage（按标签页/窗口隔离）
// - 同一浏览器多个窗口可各自登录不同账号，互不覆盖
// - 刷新页面仍保留登录态；关闭窗口后清除
// - 所有登录态读写都经过本文件的 getToken/setToken/removeToken，页面与 axios 不再直接访问存储

const TOKEN_KEY = 'campus_token'

/** 获取当前窗口的 Token */
export function getToken() {
  return sessionStorage.getItem(TOKEN_KEY) || ''
}

/** 保存 Token 到当前窗口（不影响其他窗口） */
export function setToken(token) {
  sessionStorage.setItem(TOKEN_KEY, token)
}

/** 清除当前窗口的 Token */
export function removeToken() {
  sessionStorage.removeItem(TOKEN_KEY)
}

/**
 * 解析 JWT 载荷（不做签名校验，仅读取 userId/role 用于前端展示与鉴权）
 * JWT 结构：header.payload.signature，三段以 '.' 分隔，载荷为 base64url 编码
 */
export function parseToken(token) {
  if (!token) return null
  try {
    const payload = token.split('.')[1]
    // base64url -> base64
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    // atob 解码为 UTF-8 字符串
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    )
    return JSON.parse(json)
  } catch (e) {
    return null
  }
}

/** 从当前 Token 解析角色（user/merchant/admin） */
export function getRole() {
  const payload = parseToken(getToken())
  return payload ? payload.role : ''
}

/** 从当前 Token 解析用户 ID */
export function getUserId() {
  const payload = parseToken(getToken())
  return payload ? payload.userId : null
}
