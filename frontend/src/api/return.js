// 退货模块 API
// 注意：退货后端 Controller 待补，此处按 RESTful 文档路径对接
import request from './request'

/** 发起退货申请（确认收货后 24 小时内） */
export function applyReturn(data) {
  return request({ url: '/returns', method: 'post', data })
}

/** 商家审核退货（approve 是否通过） */
export function auditReturn(id, data) {
  return request({ url: `/returns/${id}/audit`, method: 'post', data })
}
