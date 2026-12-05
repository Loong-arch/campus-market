// 订单模块 API
// 注意：下单/订单查询/确认收货的后端 Controller 待补，此处按 RESTful 文档路径对接
import request from './request'

/** 购物车一键下单（usePoints 表示是否使用积分抵扣） */
export function placeOrder(usePoints) {
  return request({ url: '/orders', method: 'post', data: { usePoints } })
}

/** 我的订单列表 */
export function listOrders(params) {
  return request({ url: '/orders', method: 'get', params })
}

/** 订单详情 */
export function orderDetail(id) {
  return request({ url: `/orders/${id}`, method: 'get' })
}

/** 商家发货：本店在该订单下的全部待发货明细一键发货 */
export function shipOrder(orderId, remark) {
  return request({ url: `/merchant/orders/${orderId}/ship`, method: 'put', data: { remark: remark || null } })
}

/** 手动确认收货（触发托管结算打款） */
export function confirmReceipt(id) {
  return request({ url: `/orders/${id}/confirm`, method: 'put' })
}
