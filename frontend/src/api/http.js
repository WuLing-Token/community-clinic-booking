import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'
import { USE_MOCK } from './config'
import { mockAdapter } from '../mock/adapter'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000
})

if (USE_MOCK) {
  http.defaults.adapter = mockAdapter
}

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

/** 只取后端 message。空串、HTML 错误页都不算文案。 */
function readServerMessage(payload) {
  if (payload == null) return ''
  if (typeof payload === 'string') {
    const text = payload.trim()
    if (!text || text.startsWith('<')) return ''
    try {
      return readServerMessage(JSON.parse(text))
    } catch {
      return text
    }
  }
  if (typeof payload === 'object' && typeof payload.message === 'string') {
    return payload.message.trim()
  }
  return ''
}

function fallbackMessage(status) {
  if (!status) return '网络异常'
  return `请求失败（${status}）`
}

http.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && typeof body.code === 'number' && body.code !== 0) {
      ElMessage.error(readServerMessage(body) || fallbackMessage(body.code))
      return Promise.reject(body)
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const message = readServerMessage(error.response?.data) || fallbackMessage(status)
    if (status === 401) {
      import('../stores/session').then(({ useSessionStore }) => {
        useSessionStore().logout()
      })
      if (router.currentRoute.value.path !== '/login') {
        router.push('/login')
      }
    }
    ElMessage.error(message)
    return Promise.reject(error)
  }
)

export default http
