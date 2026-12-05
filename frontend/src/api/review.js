// 评价模块 API
import request from './request'

/** 买家评价商品（文字 + 五星，影响商品好评率） */
export function reviewProduct(data) {
  return request({ url: '/reviews/product', method: 'post', data })
}

/** 买家评价商家服务 */
export function reviewMerchant(data) {
  return request({ url: '/reviews/merchant', method: 'post', data })
}

/** 商家评价买家（影响买家好评率） */
export function reviewBuyer(data) {
  return request({ url: '/reviews/buyer', method: 'post', data })
}

/** 商家修改已发表的买家评价（仅评分与内容） */
export function updateBuyerReview(id, data) {
  return request({ url: `/reviews/buyer/${id}`, method: 'put', data })
}

/** 商家待评价买家列表（购买 + 退货） */
export function listPendingBuyerReviews(params) {
  return request({ url: '/merchant/buyer-reviews/pending', method: 'get', params })
}

/** 商家已评价买家分组列表（groupBy=order|buyer） */
export function listMerchantBuyerReviewGroups(params) {
  return request({ url: '/merchant/buyer-reviews', method: 'get', params })
}

/** 商家端买家评价统计 */
export function getBuyerReviewStats() {
  return request({ url: '/merchant/buyer-reviews/stats', method: 'get' })
}

/** 用户端：商家对我的评价 */
export function listMyReceivedBuyerReviews(params) {
  return request({ url: '/reviews/buyer/mine', method: 'get', params })
}

/** 用户端：买家信用汇总（商家给我的好评率） */
export function getBuyerReviewSummary() {
  return request({ url: '/reviews/buyer/summary', method: 'get' })
}

/** 按商品查评价（公开，商品详情使用） */
export function listProductReviews(productId, params) {
  return request({ url: `/products/${productId}/reviews`, method: 'get', params })
}

/** 我写过的商品评价（含商品与商家信息） */
export function listMyReviews(params) {
  return request({ url: '/reviews/mine', method: 'get', params })
}

/** 修改自己写的商品评价（仅评分与内容） */
export function updateProductReview(id, data) {
  return request({ url: `/reviews/product/${id}`, method: 'put', data })
}

/** 按商家查收到的评价（公开，商品详情展示商家评价使用） */
export function listMerchantReviews(merchantId, params) {
  return request({ url: `/reviews/merchant/${merchantId}`, method: 'get', params })
}

/** 我写过的商家评价（含商家信息） */
export function listMyMerchantReviews(params) {
  return request({ url: '/reviews/merchant/mine', method: 'get', params })
}

/** 修改自己写的商家评价（仅评分与内容） */
export function updateMerchantReview(id, data) {
  return request({ url: `/reviews/merchant/${id}`, method: 'put', data })
}
