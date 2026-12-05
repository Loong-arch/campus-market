// 钱包与积分模块 API
import request from './request'

/** 查询当前用户钱包余额与积分 */
export function getWallet() {
  return request({ url: '/wallet', method: 'get' })
}

/** 用户自助充值（模拟支付），requestNo 为客户端幂等号 */
export function rechargeWallet(data) {
  return request({ url: '/wallet/recharge', method: 'post', data })
}

/** 钱包收支流水列表 */
export function listWalletRecords(params) {
  return request({ url: '/wallet/records', method: 'get', params })
}

/** 积分记录列表 */
export function listPointsRecords(params) {
  return request({ url: '/wallet/points', method: 'get', params })
}
