// 店铺维度 API：首页店铺列表、店铺页、商家店铺工作台
import request from './request'

/** 店铺列表（公开）：keyword 店铺名/商家名，page/size 分页 */
export function listShops(params) {
  return request({ url: '/shops', method: 'get', params })
}

/** 店铺详情（公开） */
export function getShop(id) {
  return request({ url: `/shops/${id}`, method: 'get' })
}

/** 店内已发布商品（公开）：sort=price_asc/price_desc/sales */
export function listShopProducts(id, params) {
  return request({ url: `/shops/${id}/products`, method: 'get', params })
}

/** 店内商品评价（公开，带商品名） */
export function listShopProductReviews(id, params) {
  return request({ url: `/shops/${id}/product-reviews`, method: 'get', params })
}

/** 店铺评价（公开，买家对商家服务评价） */
export function listShopMerchantReviews(id, params) {
  return request({ url: `/shops/${id}/shop-reviews`, method: 'get', params })
}

/** 商家店铺工作台（需商家登录） */
export function getMerchantDashboard() {
  return request({ url: '/merchant/dashboard', method: 'get' })
}

/** 商家当前处罚状态（封禁截止时间 / 店铺是否暂停营业） */
export function getMerchantPunishmentStatus() {
  return request({ url: '/merchant/punishment-status', method: 'get' })
}

/** 商家买家黑名单分页 */
export function listMerchantBlacklist(params) {
  return request({ url: '/merchant/blacklist', method: 'get', params })
}

/** 本店生效中的被拉黑买家ID */
export function listMerchantBlacklistIds() {
  return request({ url: '/merchant/blacklist/ids', method: 'get' })
}

/** 拉黑买家（days 为空=永久） */
export function blacklistBuyer(data) {
  return request({ url: '/merchant/blacklist', method: 'post', data })
}

/** 解除拉黑 */
export function revokeBuyerBlacklist(id) {
  return request({ url: `/merchant/blacklist/${id}/revoke`, method: 'post' })
}
