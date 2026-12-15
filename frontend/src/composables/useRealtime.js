import { onUnmounted, watch } from 'vue'
import { ElNotification } from 'element-plus'
import http from '../api/http'
import { connectStream } from '../api/sse'
import { USE_MOCK } from '../api/config'
import { POPUP_TYPES } from '../utils/dict'
import { useSessionStore } from '../stores/session'

const POPUP_STYLE = {
  QUEUE_CALL: 'warning',
  QUEUE_SOON: 'warning',
  BOOKED: 'success',
  CANCELLED: 'info',
  REFUND: 'info',
  DAY_BEFORE: 'warning',
  HOUR_BEFORE: 'warning',
  PAY_TIMEOUT: 'warning',
  PASSED: 'warning',
  NO_SHOW: 'error'
}

function popup(message) {
  if (!message || !POPUP_TYPES.has(message.type)) return
  ElNotification({
    title: message.title || '门诊提醒',
    message: message.content || '',
    type: POPUP_STYLE[message.type] || 'info',
    duration: 6000,
    position: 'top-right'
  })
}

/** 患者和医生登录后订阅 SSE。token 更换或退出时断开并用新 token 重连。 */
export function useRealtime() {
  const session = useSessionStore()
  let current = null

  async function refreshUnread() {
    if (session.role !== 'PATIENT') {
      session.setUnread(0)
      return
    }
    try {
      const res = await http.get('/patient/messages/unread-count')
      session.setUnread(res.data?.count || 0)
    } catch {
      // 拦截器已经提示
    }
  }

  function start(token) {
    current?.close()
    current = null
    const role = session.role
    if (!token || (role !== 'PATIENT' && role !== 'DOCTOR')) return
    current = connectStream(role, {
      onMessage: async (message) => {
        popup(message)
        await refreshUnread()
        window.dispatchEvent(new CustomEvent('clinic-push', { detail: message }))
      },
      onQueue: (data) => {
        window.dispatchEvent(new CustomEvent('clinic-queue', { detail: data }))
      }
    })
    if (USE_MOCK && role === 'PATIENT' && !sessionStorage.getItem('clinic-demo-sse')) {
      sessionStorage.setItem('clinic-demo-sse', '1')
      window.setTimeout(() => {
        import('../mock/server.js').then((mod) => mod.demoQueueSoon())
      }, 1200)
    }
  }

  watch(() => session.token, (token) => start(token), { immediate: true })
  refreshUnread()
  onUnmounted(() => current?.close())

  return { refreshUnread }
}
