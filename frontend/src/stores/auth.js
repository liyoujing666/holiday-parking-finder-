import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as api from '@/api'
import { clearSession, readToken, readUser, saveSession } from '@/utils/storage'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(readToken())
  const user = ref(readUser())
  const isLoggedIn = computed(() => Boolean(token.value && user.value))
  const isAdmin = computed(() => user.value?.role === 'ADMIN')
  const displayName = computed(() => user.value?.nickname || user.value?.username || '访客')

  function setSession(data) {
    token.value = data.token
    user.value = data.user
    saveSession(data.token, data.user)
  }

  async function login(payload) {
    const data = await api.login(payload)
    setSession(data)
    return data.user
  }

  async function register(payload) {
    const data = await api.register(payload)
    setSession(data)
    return data.user
  }

  async function fetchMe() {
    if (!token.value) return null
    try {
      const me = await api.getMe()
      user.value = me
      saveSession(token.value, me)
      return me
    } catch (error) {
      if (error.status === 401) logout(false)
      throw error
    }
  }

  function logout(clear = true) {
    if (clear) clearSession()
    token.value = ''
    user.value = null
  }

  function bindAuthEvents() {
    window.addEventListener('gusu:auth-expired', () => {
      const wasLoggedIn = Boolean(token.value)
      logout(false)
      if (wasLoggedIn) window.dispatchEvent(new CustomEvent('gusu:toast', { detail: { type: 'warning', message: '登录状态已失效，请重新登录' } }))
    })
  }

  return { token, user, isLoggedIn, isAdmin, displayName, login, register, fetchMe, logout, bindAuthEvents }
})
