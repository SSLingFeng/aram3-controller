import { defineStore } from 'pinia'
import axios from 'axios'
import client from '../api/http'
import { readSecureJson, writeSecureJson, removeSecure } from '../utils/secureStorage'

// 登录态持久化到 localStorage（仅在勾选「自动登录」时），内容使用 AES 加密。
// accessToken 过期时由 http 拦截器用 refreshToken 自动续期并重试原请求；
// 未勾选自动登录时，token 只存在内存中，刷新 / 关闭页面后需要重新登录。
const STORAGE_KEY = 'aram3_session'
const API_BASE = import.meta.env.VITE_API_BASE || '/api/v1'

function readSession() {
  const data = readSecureJson(STORAGE_KEY)
  return data && data.accessToken ? data : null
}

const saved = readSession()
// 旧版本 / 未勾选「自动登录」的会话不恢复，避免绕过本次交互选择
const initial = saved && saved.autoLogin === true ? saved : null
if (saved && !initial) {
  removeSecure(STORAGE_KEY)
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: initial?.accessToken || '',
    refreshToken: initial?.refreshToken || '',
    user: initial?.user || null,
    autoLogin: !!initial
  }),
  getters: {
    isLogin: (s) => !!s.token,
    isSuperAdmin: (s) => !!s.user?.superAdmin,
    // 全局权限码判断：超管直接放行，普通用户看 user.perms 数组（登录/me() 时后端下发）
    hasPerm: (s) => (code) => !!s.user?.superAdmin || (s.user?.perms || []).includes(code)
  },
  actions: {
    persist() {
      if (!this.autoLogin || !this.token) {
        removeSecure(STORAGE_KEY)
        return
      }
      writeSecureJson(STORAGE_KEY, {
        accessToken: this.token,
        refreshToken: this.refreshToken,
        user: this.user,
        autoLogin: true
      })
    },
    setSession(data, autoLogin) {
      this.autoLogin = !!autoLogin
      this.token = data.accessToken || ''
      if (data.refreshToken) {
        this.refreshToken = data.refreshToken
      }
      if (data.user) {
        this.user = data.user
      }
      this.persist()
    },
    /**
     * @param {boolean} autoLogin 勾选自动登录时才持久化会话并允许自动续期
     */
    async login(username, password, autoLogin = false) {
      const data = await client.post('/auth/login', { username, password })
      this.setSession(data, autoLogin)
    },
    /**
     * 用 refreshToken 换取新的 accessToken。
     * 使用原生 axios，避免被响应拦截器再次拦截造成递归。
     * 仅在勾选「自动登录」时允许调用。
     */
    async refreshSession() {
      if (!this.autoLogin || !this.refreshToken) {
        throw new Error('登录已过期，请重新登录')
      }
      const { data } = await axios.post(`${API_BASE}/auth/refresh`, {
        refreshToken: this.refreshToken
      })
      const body = data && typeof data === 'object' && 'code' in data ? data.data : data
      if (!body || !body.accessToken) {
        throw new Error(body?.message || '登录已过期，请重新登录')
      }
      this.setSession(body, this.autoLogin)
      return body
    },
    /** 重新拉取当前用户（权限 / 显示名等），用于恢复会话时同步最新信息。 */
    async fetchMe() {
      const me = await client.get('/auth/me')
      this.user = me
      this.persist()
    },
    logout() {
      this.autoLogin = false
      this.token = ''
      this.refreshToken = ''
      this.user = null
      removeSecure(STORAGE_KEY)
    }
  }
})
