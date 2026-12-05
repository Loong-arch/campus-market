// 首页轮播图 API：公开读取 + 管理员后台维护
import request from './request'

/** 首页轮播（公开）：仅返回生效中的前 5 条 */
export function listBanners() {
  return request({ url: '/banners', method: 'get' })
}

/** 管理员：轮播图分页列表 */
export function listAdminBanners(params) {
  return request({ url: '/admin/banners', method: 'get', params })
}

/** 管理员：新增轮播图 */
export function createBanner(data) {
  return request({ url: '/admin/banners', method: 'post', data })
}

/** 管理员：编辑轮播图 */
export function updateBanner(id, data) {
  return request({ url: `/admin/banners/${id}`, method: 'put', data })
}

/** 管理员：启用/停用 */
export function updateBannerStatus(id, status) {
  return request({ url: `/admin/banners/${id}/status`, method: 'put', data: { status } })
}

/** 管理员：删除（逻辑删除） */
export function deleteBanner(id) {
  return request({ url: `/admin/banners/${id}`, method: 'delete' })
}

/** 管理员：上传轮播图片，返回 /upload/banner/xxx */
export function uploadBannerImage(file) {
  const fd = new FormData()
  fd.append('file', file)
  return request({
    url: '/admin/banners/image',
    method: 'post',
    headers: { 'Content-Type': 'multipart/form-data' },
    data: fd
  })
}
