import { defineStore } from 'pinia'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem('user') || 'null')
  } catch {
    return null
  }
}

export const useSessionStore = defineStore('session', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    user: readUser(),
    unread: 0
  }),
  getters: {
    role: (state) => state.user?.role || '',
    realName: (state) => state.user?.realName || ''
  },
  actions: {
    setSession(data) {
      this.token = data.token
      this.user = {
        token: data.token,
        userId: data.userId,
        username: data.username,
        realName: data.realName,
        role: data.role
      }
      localStorage.setItem('token', data.token)
      localStorage.setItem('user', JSON.stringify(this.user))
    },
    patchUser(profile) {
      if (!this.user) return
      this.user = { ...this.user, ...profile, token: this.token }
      localStorage.setItem('user', JSON.stringify(this.user))
    },
    setUnread(count) {
      this.unread = Number(count) || 0
    },
    logout() {
      this.token = ''
      this.user = null
      this.unread = 0
      localStorage.removeItem('token')
      localStorage.removeItem('user')
    }
  }
})

export const ROLE_HOME = {
  PATIENT: '/patient/home',
  DOCTOR: '/doctor/queue',
  ADMIN: '/admin/dashboard'
}
