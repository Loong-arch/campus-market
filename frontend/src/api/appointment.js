// 交易约定 API（买家 / 商家）
import request from './request'

/** 买家：查看订单下各商家的约定 */
export function listOrderAppointments(orderId) {
  return request({ url: `/orders/${orderId}/appointments`, method: 'get' })
}

/** 买家：发起/改约（data 需含 merchantId、meetTime、meetPlace、remark） */
export function saveBuyerAppointment(orderId, data) {
  return request({ url: `/orders/${orderId}/appointments`, method: 'post', data })
}

/** 买家：确认商家改约 */
export function confirmBuyerAppointment(appointmentId) {
  return request({ url: `/orders/appointments/${appointmentId}/confirm`, method: 'put' })
}

/** 买家：拒绝商家改约 */
export function rejectBuyerAppointment(appointmentId, reason) {
  return request({
    url: `/orders/appointments/${appointmentId}/reject`,
    method: 'put',
    params: reason ? { reason } : {}
  })
}

/** 买家：取消约定 */
export function cancelBuyerAppointment(appointmentId) {
  return request({ url: `/orders/appointments/${appointmentId}/cancel`, method: 'put' })
}

/** 商家：发起/改约 */
export function saveMerchantAppointment(orderId, data) {
  return request({ url: `/merchant/orders/${orderId}/appointments`, method: 'post', data })
}

/** 商家：确认买家约定 */
export function confirmMerchantAppointment(appointmentId) {
  return request({ url: `/merchant/appointments/${appointmentId}/confirm`, method: 'put' })
}

/** 商家：拒绝买家约定 */
export function rejectMerchantAppointment(appointmentId, reason) {
  return request({
    url: `/merchant/appointments/${appointmentId}/reject`,
    method: 'put',
    params: reason ? { reason } : {}
  })
}
