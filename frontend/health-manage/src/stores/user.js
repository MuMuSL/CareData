import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { login, register } from '@/api/auth'

export const useUserStore = defineStore('user', () => {
  const token    = ref(localStorage.getItem('token') || '')
  const userId   = ref(localStorage.getItem('userId') || null)
  const username = ref(localStorage.getItem('username') || '')
  const nickname = ref(localStorage.getItem('nickname') || '')

  const isLoggedIn = computed(() => !!token.value)

  function setUser(data) {
    token.value    = data.token
    userId.value   = data.userId
    username.value = data.username
    nickname.value = data.nickname
    localStorage.setItem('token',    data.token)
    localStorage.setItem('userId',   data.userId)
    localStorage.setItem('username', data.username)
    localStorage.setItem('nickname', data.nickname)
  }

  function logout() {
    token.value = username.value = nickname.value = ''
    userId.value = null
    localStorage.clear()
  }

  async function doLogin(form)    { const res = await login(form);    setUser(res.data); return res }
  async function doRegister(form) { const res = await register(form); setUser(res.data); return res }

  return { token, userId, username, nickname, isLoggedIn, logout, doLogin, doRegister }
})