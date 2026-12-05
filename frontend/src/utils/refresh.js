/**
 * 全局刷新通知：操作成功后广播一次事件，让导航红点等跨页面数据重拉。
 * 只做事件广播，由监听方（Layout）复用已有的 /api/badge/counts 接口，不新增轮询。
 */
const BADGE_REFRESH_EVENT = 'campus:badge-refresh'

let pending = false

// 合并短时间内的多次操作，避免同一批操作重复请求
export function triggerBadgeRefresh() {
  if (pending) return
  pending = true
  setTimeout(() => {
    pending = false
    window.dispatchEvent(new Event(BADGE_REFRESH_EVENT))
  }, 100)
}

// 返回取消监听函数，供组件卸载时调用
export function onBadgeRefresh(handler) {
  window.addEventListener(BADGE_REFRESH_EVENT, handler)
  return () => window.removeEventListener(BADGE_REFRESH_EVENT, handler)
}
