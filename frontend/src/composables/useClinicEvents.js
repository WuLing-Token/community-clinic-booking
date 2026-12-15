import { onUnmounted } from 'vue'

/** 监听 SSE 转发出来的页面事件，离开页面时卸掉。 */
export function onClinic(name, handler) {
  const fn = (event) => handler(event.detail)
  window.addEventListener(name, fn)
  onUnmounted(() => window.removeEventListener(name, fn))
}
