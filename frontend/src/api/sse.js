import { SSE_PATH, SSE_TOKEN_QUERY, USE_MOCK } from './config'
import { parseToken, subscribeMock } from '../mock/server'

/**
 * 浏览器 EventSource 的替身，只在 mock 模式使用。
 * 同一页的业务动作和其它标签页的 BroadcastChannel 都会送到这里。
 */
class MockEventSource {
  constructor(url) {
    this.listeners = {}
    this.closed = false
    this.onerror = null
    const token = new URL(url, window.location.origin).searchParams.get(SSE_TOKEN_QUERY)
    const user = parseToken(token)
    if (!user) {
      queueMicrotask(() => {
        if (!this.closed) this.onerror?.()
      })
      return
    }
    this.userId = user.userId
    this.unsub = subscribeMock((packet) => {
      if (this.closed) return
      if (packet.audience && !packet.audience.includes(this.userId)) return
      this.fire(packet.event, packet.data)
    })
    queueMicrotask(() => {
      if (!this.closed) this.fire('ping', 'ok')
    })
  }

  addEventListener(type, fn) {
    if (!this.listeners[type]) this.listeners[type] = []
    this.listeners[type].push(fn)
  }

  fire(type, data) {
    const event = { data: typeof data === 'string' ? data : JSON.stringify(data) }
    const list = this.listeners[type] || []
    list.forEach((fn) => fn(event))
  }

  close() {
    this.closed = true
    this.unsub?.()
  }
}

function createSource(url) {
  if (USE_MOCK) return new MockEventSource(url)
  return new EventSource(url)
}

/**
 * 按角色订阅 SSE。token 变化时由调用方关掉旧连接再开新的。
 * 断线按 1s、2s、4s… 退避重连，最长 15 秒。
 */
export function connectStream(role, handlers) {
  let source = null
  let timer = null
  let stopped = false
  let attempt = 0

  function open() {
    if (stopped) return
    const token = localStorage.getItem('token')
    if (!token) return
    if (USE_MOCK && !parseToken(token)) return
    const path = role === 'DOCTOR' ? SSE_PATH.DOCTOR : SSE_PATH.PATIENT
    const url = `${path}?${SSE_TOKEN_QUERY}=${encodeURIComponent(token)}`
    const bound = token
    source = createSource(url)
    source.addEventListener('ping', () => {
      attempt = 0
    })
    source.addEventListener('message', (event) => {
      if (localStorage.getItem('token') !== bound) return
      try {
        handlers.onMessage?.(JSON.parse(event.data))
      } catch {
        // 忽略无法解析的推送
      }
    })
    source.addEventListener('queue', (event) => {
      if (localStorage.getItem('token') !== bound) return
      try {
        handlers.onQueue?.(JSON.parse(event.data || '{}'))
      } catch {
        handlers.onQueue?.({})
      }
    })
    source.onerror = () => {
      source.close?.()
      if (stopped) return
      const latest = localStorage.getItem('token')
      if (!latest || latest !== bound) return
      attempt += 1
      const delay = Math.min(15000, 1000 * 2 ** Math.min(attempt, 4))
      timer = window.setTimeout(open, delay)
    }
  }

  open()
  return {
    close() {
      stopped = true
      window.clearTimeout(timer)
      source?.close?.()
    }
  }
}
