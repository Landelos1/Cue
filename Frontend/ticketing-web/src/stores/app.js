import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { api, getDataSource } from '../api'

export const useAppStore = defineStore('app', () => {
  const city = ref(localStorage.getItem('ticketing.city') || '杭州')
  const events = ref([])
  const loading = ref(false)
  const error = ref('')
  const user = ref(readUser())
  const toastMessage = ref('')
  const loginDialog = ref(false)
  const dataMode = ref('checking')
  const dataModeReason = ref('')
  let toastTimer

  const isLoggedIn = computed(() => Boolean(user.value))
  const isDemo = computed(() => dataMode.value === 'demo')

  function readUser() {
    try { return JSON.parse(localStorage.getItem('ticketing.auth.user') || 'null') } catch { return null }
  }
  function syncSource() {
    const source = getDataSource()
    dataMode.value = source.mode
    dataModeReason.value = source.reason
  }
  function notify(message) {
    toastMessage.value = message
    clearTimeout(toastTimer)
    toastTimer = setTimeout(() => { toastMessage.value = '' }, 3000)
  }
  async function refreshEvents(filters = {}) {
    loading.value = true
    error.value = ''
    try {
      events.value = await api.listEvents({ city: city.value, ...filters })
      syncSource()
    } catch (cause) {
      error.value = cause.message || '演出暂时加载失败'
      syncSource()
    } finally {
      loading.value = false
    }
  }
  async function initialize() {
    loading.value = true
    try {
      events.value = await api.initialize({ city: city.value })
      syncSource()
      if (localStorage.getItem('ticketing.auth.token') || user.value) {
        try {
          const current = await api.getCurrentUser()
          if (current) setUser(current)
          else user.value = null
        } catch {
          localStorage.removeItem('ticketing.auth.token')
          localStorage.removeItem('ticketing.auth.user')
          user.value = null
        }
        syncSource()
      }
    } catch (cause) {
      error.value = cause.message || '页面初始化失败'
      syncSource()
    } finally {
      loading.value = false
    }
  }
  function setUser(value) {
    const normalized = value ? {
      ...value,
      id: value.id,
      nickName: value.nickName || value.nickname || value.name || '现场用户',
      icon: value.icon || value.avatar || '',
    } : null
    user.value = normalized
    if (normalized) localStorage.setItem('ticketing.auth.user', JSON.stringify(normalized))
    else localStorage.removeItem('ticketing.auth.user')
  }
  async function login(phone, code) {
    const value = await api.login(phone, code)
    setUser(value)
    syncSource()
    notify('欢迎回来，' + (user.value.nickName || '现场用户'))
  }
  async function logout() {
    await api.logout()
    setUser(null)
    notify('已退出登录')
  }
  function setCity(value) {
    city.value = value
    localStorage.setItem('ticketing.city', value)
  }

  return { city, events, loading, error, user, toastMessage, loginDialog, dataMode, dataModeReason, isLoggedIn, isDemo, initialize, refreshEvents, login, logout, setCity, setUser, notify, syncSource }
})