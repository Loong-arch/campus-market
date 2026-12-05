// 身份编号统一格式：用户 U + 数字、商家 M + 数字、管理员 A + 数字（如 U12 / M3 / A1）
// 三张表各自自增，纯数字会撞号，因此所有展示与手填输入都走这里，保证全站只有一种写法。
// 注意：前缀只是展示层约定，提交给后端的始终是纯数字，数据库与接口协议不变。

/** 各角色前缀 */
export const ROLE_PREFIX = { user: 'U', merchant: 'M', admin: 'A' }

/** 各角色 ID 的中文名称（带前缀说明，用于列标题/提示） */
export const ROLE_ID_LABEL = { user: '用户ID（U）', merchant: '商家ID（M）', admin: '管理员ID（A）' }

/**
 * 把角色和数字 ID 格式化为展示用编号
 * @param {'user'|'merchant'|'admin'} role
 * @param {number|string|null} id
 * @returns {string} 如 U12；无值返回 '-'
 */
export function formatIdentity(role, id) {
  if (id === null || id === undefined || id === '') return '-'
  return `${ROLE_PREFIX[role] || ''}${id}`
}

/** 用户 ID 展示（U12） */
export function formatUserId(id) {
  return formatIdentity('user', id)
}

/** 商家 ID 展示（M3） */
export function formatMerchantId(id) {
  return formatIdentity('merchant', id)
}

/** 管理员 ID 展示（A1） */
export function formatAdminId(id) {
  return formatIdentity('admin', id)
}

/**
 * 解析手工输入的编号为纯数字，用于提交后端
 * 兼容：U12 / u12 / " U 12 " / 12（大小写不敏感、忽略空格）
 * 若带前缀但与期望角色不一致（如在用户ID处填 M3）则视为非法
 * @param {string|number} input
 * @param {'user'|'merchant'|'admin'} [expectedRole]
 * @returns {number|null} 纯数字 ID；非法返回 null
 */
export function parseIdentityId(input, expectedRole) {
  if (input === null || input === undefined || input === '') return null
  const text = String(input).replace(/\s+/g, '').toUpperCase()
  const matched = text.match(/^([UMA])?(\d+)$/)
  if (!matched || !matched[2]) return null
  const prefix = matched[1]
  if (prefix && expectedRole && prefix !== ROLE_PREFIX[expectedRole]) return null
  const id = Number(matched[2])
  return Number.isSafeInteger(id) && id > 0 ? id : null
}

/** 解析用户 ID 输入（U12 / 12） */
export function parseUserId(input) {
  return parseIdentityId(input, 'user')
}

/** 解析商家 ID 输入（M3 / 3） */
export function parseMerchantId(input) {
  return parseIdentityId(input, 'merchant')
}

/**
 * 商家展示名：优先店铺名，缺失时用商家名称拼“XXX店”
 * @param {string} shopName 店铺名
 * @param {string} merchantName 商家名称/账号
 * @returns {string}
 */
export function merchantShopName(shopName, merchantName) {
  const shop = (shopName || '').trim()
  if (shop) return shop
  const name = (merchantName || '').trim()
  return name ? `${name}店` : '未知店铺'
}
