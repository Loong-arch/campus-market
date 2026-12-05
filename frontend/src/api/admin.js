// 管理员模块 API
// 说明：审核用户/商家/商品、钱包充值为后端已实现接口；
//       列表查询、封禁、商家等级调整等管理接口后端待补，路径按 RESTful 风格设计
import request from './request'

/** 审核普通用户（pass 通过 / 驳回） */
export function auditUser(id, data) {
  return request({ url: `/admin/user/audit/${id}`, method: 'post', data })
}

/** 审核商家 */
export function auditMerchant(id, data) {
  return request({ url: `/admin/merchant/audit/${id}`, method: 'post', data })
}

/** 审核商品 */
export function auditProduct(id, data) {
  return request({ url: `/admin/product/audit/${id}`, method: 'post', data })
}

/** 给用户钱包充值 */
export function recharge(data) {
  return request({ url: '/admin/wallet/recharge', method: 'post', data })
}

// ---------- 以下为后端待补的管理查询/操作接口，前端已按文档预留 ----------

/** 待审核用户列表（status=0） */
export function listPendingUsers(params) {
  return request({ url: '/admin/users', method: 'get', params: { ...params, status: 0 } })
}

/** 待审核商家列表（status=0） */
export function listPendingMerchants(params) {
  return request({ url: '/admin/merchants', method: 'get', params: { ...params, status: 0 } })
}

/** 待审核商品列表（status=1） */
export function listPendingProducts(params) {
  return request({ url: '/admin/products', method: 'get', params: { ...params, status: 1 } })
}

/** 用户管理列表（支持关键字/状态/分页，返回脱敏数据） */
export function listUsers(params) {
  return request({ url: '/admin/users', method: 'get', params })
}

/** 用户详情（手机号/银行卡脱敏，含钱包余额、积分、订单数、评价数） */
export function getUserDetail(id) {
  return request({ url: `/admin/users/${id}`, method: 'get' })
}

/** 修改用户资料（仅姓名/手机号/邮箱/城市/性别） */
export function updateUser(id, data) {
  return request({ url: `/admin/users/${id}`, method: 'put', data })
}

/** 注销用户（逻辑删除 + 匿名化，保留历史订单与评价） */
export function deleteUser(id, reason) {
  return request({
    url: `/admin/users/${id}`,
    method: 'delete',
    params: reason ? { reason } : {}
  })
}

/** 封禁/解封用户 */
export function banUser(id, banned) {
  return request({ url: `/admin/user/${id}/ban`, method: 'put', data: { banned } })
}

/** 调整商家等级 1~5 */
export function updateMerchantLevel(id, level) {
  return request({ url: `/admin/merchant/${id}/level`, method: 'put', data: { level } })
}

/** 商家列表（用于等级调整） */
export function listMerchants(params) {
  return request({ url: '/admin/merchants', method: 'get', params })
}

/** 处罚商家：type=1 限时封禁（需 days）/ type=2 关店下架 */
export function punishMerchant(id, data) {
  return request({ url: `/admin/merchants/${id}/punish`, method: 'post', data })
}

/** 提前解除商家处罚：type=1 解除封禁 / type=2 恢复营业 */
export function revokeMerchantPunishment(id, data) {
  return request({ url: `/admin/merchants/${id}/revoke`, method: 'post', data })
}

/** 商家处罚历史 */
export function listMerchantPunishments(id) {
  return request({ url: `/admin/merchants/${id}/punishments`, method: 'get' })
}

/** 平台级买家黑名单分页 */
export function listPlatformBlacklist(params) {
  return request({ url: '/admin/blacklist/platform', method: 'get', params })
}

/** 平台级被拉黑买家ID */
export function listPlatformBlacklistIds() {
  return request({ url: '/admin/blacklist/platform/ids', method: 'get' })
}

/** 平台拉黑买家（days 为空=永久） */
export function blacklistUserPlatform(id, data) {
  return request({ url: `/admin/users/${id}/blacklist`, method: 'post', data })
}

/** 解除平台拉黑 */
export function revokeUserPlatformBlacklist(id) {
  return request({ url: `/admin/users/${id}/blacklist/revoke`, method: 'post' })
}
