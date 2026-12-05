// 用户登录态与角色状态（Pinia）
import { defineStore } from 'pinia'
import { getToken, setToken, removeToken, getRole, getUserId } from '@/utils/auth'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: getToken(),
    role: getRole(),
    userId: getUserId()
  }),

  getters: {
    isLogin: (state) => !!state.token,
    isUser: (state) => state.role === 'user',
    isMerchant: (state) => state.role === 'merchant',
    isAdmin: (state) => state.role === 'admin'
  },

  actions: {
    /** 登录成功后保存 Token 并同步解析角色与用户 ID */
    setLogin(token) {
      this.token = token
      setToken(token)
      this.role = getRole()
      this.userId = getUserId()
    },
    /** 退出登录：清空状态与本地 Token */
    logout() {
      this.token = ''
      this.role = ''
      this.userId = null
      removeToken()
    }
  }
})
