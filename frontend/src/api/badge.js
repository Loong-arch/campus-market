// 导航红点计数 API
import request from './request'

/** 当前角色各模块待处理数量，key 为菜单路由路径 */
export function getBadgeCounts() {
  return request({ url: '/badge/counts', method: 'get' })
}
