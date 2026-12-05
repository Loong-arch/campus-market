// 购物车模块 API
import request from './request'

/** 加入购物车 */
export function addToCart(data) {
  return request({ url: '/cart', method: 'post', data })
}

/** 查看购物车列表 */
export function listCart() {
  return request({ url: '/cart', method: 'get' })
}

/** 修改购物车项数量（query 传 quantity） */
export function updateQuantity(id, quantity) {
  return request({ url: `/cart/${id}`, method: 'put', params: { quantity } })
}

/** 删除单个购物车项 */
export function removeFromCart(id) {
  return request({ url: `/cart/${id}`, method: 'delete' })
}

/** 清空购物车 */
export function clearCart() {
  return request({ url: '/cart', method: 'delete' })
}
