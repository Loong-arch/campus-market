// 议价模块 API
import request from './request'

/** 买家对商品出价（一次议价只买 1 件，成交价=出价） */
export function createBargain(data) {
  return request({ url: '/bargains', method: 'post', data })
}

/** 我的议价列表（分页，可按状态筛选） */
export function listMyBargains(params) {
  return request({ url: '/bargains/mine', method: 'get', params })
}

/** 按已接受的成交价下单 */
export function placeBargainOrder(id) {
  return request({ url: `/bargains/${id}/order`, method: 'post' })
}

/** 商家：本店收到的议价列表 */
export function listMerchantBargains(params) {
  return request({ url: '/merchant/bargains', method: 'get', params })
}

/** 商家：接受报价（成交价=买家出价，24小时内需下单） */
export function acceptBargain(id, data) {
  return request({ url: `/merchant/bargains/${id}/accept`, method: 'put', data })
}

/** 商家：拒绝报价 */
export function rejectBargain(id, data) {
  return request({ url: `/merchant/bargains/${id}/reject`, method: 'put', data })
}
