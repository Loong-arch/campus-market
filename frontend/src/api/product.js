// 商品模块 API：发布、列表、详情、下架
import request from './request'

/** 商家发布商品（multipart：商品表单字段 + images 多图） */
export function publishProduct(formData) {
  return request({
    url: '/products',
    method: 'post',
    headers: { 'Content-Type': 'multipart/form-data' },
    data: formData
  })
}

/**
 * 商品列表（公开）：支持名称搜索、类别筛选与排序
 * @param {Object} params { keyword, category, sort, page, size }
 * sort: price_asc / price_desc / sales / rate
 */
export function listProducts(params) {
  return request({ url: '/products', method: 'get', params })
}

/** 商品类别集合（公开，取自已发布商品，首页类别筛选下拉用） */
export function listProductCategories() {
  return request({ url: '/products/categories', method: 'get' })
}

/** 商品详情（公开，含图片列表） */
export function detailProduct(id) {
  return request({ url: `/products/${id}`, method: 'get' })
}

/** 商家下架商品 */
export function offShelf(id) {
  return request({ url: `/products/${id}/off-shelf`, method: 'put' })
}
