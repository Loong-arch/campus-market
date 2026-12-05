// 手续费、费率门槛与商家等级评估相关接口
import request from './request'

// ---------- 管理员 ----------

/** 五档费率与门槛 */
export function listMerchantLevels() {
  return request({ url: '/admin/merchant-levels', method: 'get' })
}

/** 保存费率与门槛（仅影响之后结算） */
export function updateMerchantLevels(levels) {
  return request({ url: '/admin/merchant-levels', method: 'put', data: levels })
}

/** 商家列表 + 近90天指标 + 待确认建议 */
export function listLevelOverview() {
  return request({ url: '/admin/merchant-level/overview', method: 'get' })
}

/** 立即执行一次等级评估 */
export function runLevelEvaluate() {
  return request({ url: '/admin/merchant-level/evaluate', method: 'post' })
}

/** 评估记录（status=0 只看待确认） */
export function listLevelEvals(params) {
  return request({ url: '/admin/merchant-level/evals', method: 'get', params })
}

/** 确认/忽略等级建议 */
export function confirmLevelEval(id, approve) {
  return request({ url: `/admin/merchant-level/evals/${id}/confirm`, method: 'post', data: { approve } })
}

/** 评估全局配置 */
export function getCommissionConfig() {
  return request({ url: '/admin/commission/config', method: 'get' })
}

/** 保存评估全局配置 */
export function updateCommissionConfig(data) {
  return request({ url: '/admin/commission/config', method: 'put', data })
}

/** 平台手续费汇总（余额/总额/按商家/按月） */
export function getCommissionSummary() {
  return request({ url: '/admin/commission/summary', method: 'get' })
}

/** 平台手续费流水（type=5，含冲正负数） */
export function listCommissionRecords() {
  return request({ url: '/admin/commission/records', method: 'get' })
}

// ---------- 商家 ----------

/** 当前等级/费率、近90天指标、升级差距、待确认建议 */
export function getMerchantCommissionOverview() {
  return request({ url: '/merchant/commission/overview', method: 'get' })
}

/** 商家手续费明细（含退款冲正说明） */
export function listMerchantCommissionRecords() {
  return request({ url: '/merchant/commission/records', method: 'get' })
}
