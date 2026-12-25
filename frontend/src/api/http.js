import axios from 'axios'
import { clearSession, readToken } from '@/utils/storage'

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 20000,
  headers: { Accept: 'application/json' },
})

http.interceptors.request.use((config) => {
  const token = readToken()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      return Promise.reject(new Error(body.message || '请求未能完成，请稍后再试'))
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const url = error.config?.url || ''
    const body = error.response?.data
    if (status === 401 && !url.includes('/auth/login') && !url.includes('/auth/register')) {
      clearSession()
      window.dispatchEvent(new Event('gusu:auth-expired'))
    }
    let message = body?.message || body?.error
    if (Array.isArray(body?.errors) && body.errors.length) message = body.errors[0]
    if (!message) {
      if (error.code === 'ECONNABORTED') message = '请求超时，请检查后端服务或稍后重试'
      else if (!error.response) message = '无法连接停车服务，请确认后端已在 8080 端口启动'
      else if (status === 403) message = '没有访问该功能的权限'
      else if (status === 404) message = '没有找到相关数据'
      else if (status >= 500) message = '服务暂时开小差了，请稍后再试'
      else message = '请求失败，请稍后再试'
    }
    const wrapped = new Error(message)
    wrapped.status = status
    wrapped.cause = error
    return Promise.reject(wrapped)
  },
)

export default http
