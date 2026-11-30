import axios from 'axios'
import { useAuthStore } from '../stores/auth'
import router from '../router'

// 可通过 VITE_API_BASE 适配 Nginx 反代/子路径，默认 /api/v1
const API_BASE = import.meta.env.VITE_API_BASE || '/api/v1'

const client = axios.create({
  baseURL: API_BASE,
  timeout: 60000
})

// 多个请求同时 401 时只发起一次刷新，其余请求等待同一个结果
let refreshPromise = null

function refreshOnce(auth) {
  if (!refreshPromise) {
    refreshPromise = auth.refreshSession().finally(() => {
      refreshPromise = null
    })
  }
  return refreshPromise
}

function redirectToLogin() {
  if (router.currentRoute.value.name !== 'login') {
    router.push({ name: 'login' })
  }
}

client.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.token) {
    config.headers.Authorization = `Bearer ${auth.token}`
  }
  return config
})

client.interceptors.response.use(
  (resp) => {
    const body = resp.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code !== 0) {
        return Promise.reject(new Error(body.message || '请求失败'))
      }
      return body.data
    }
    return body
  },
  async (error) => {
    const auth = useAuthStore()
    const original = error.config || {}
    const status = error.response?.status
    const msg = error.response?.data?.message || error.message || '网络错误'
    const url = original.url || ''
    const isAuthApi = url.includes('/auth/login') || url.includes('/auth/refresh')

    // accessToken 过期：仅勾选「自动登录」时自动用 refreshToken 续期并重试原请求
    if (status === 401 && !isAuthApi && !original._retried && auth.autoLogin && auth.refreshToken) {
      original._retried = true
      try {
        await refreshOnce(auth)
        original.headers = {
          ...(original.headers || {}),
          Authorization: `Bearer ${auth.token}`
        }
        return client(original)
      } catch (e) {
        auth.logout()
        redirectToLogin()
        return Promise.reject(new Error('登录已过期，请重新登录'))
      }
    }

    if (status === 401 && !isAuthApi) {
      auth.logout()
      redirectToLogin()
    }

    return Promise.reject(new Error(status === 401 ? '未登录或登录已过期，请重新登录' : msg))
  }
)

export default client
