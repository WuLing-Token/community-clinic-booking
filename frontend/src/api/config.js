/**
 * 运行开关。VITE_USE_MOCK=true 时不访问真实后端。
 * 默认 false，开发服务器把 /api 代理到 8080。
 */
export const USE_MOCK = import.meta.env.VITE_USE_MOCK === 'true'

/**
 * SSE 鉴权查询参数名。
 * EventSource 不能带 Authorization 头，文档约定为 access_token，
 * 例如 /api/patient/stream?access_token=<JWT>。
 * 若契约改名，只改这里或设置 VITE_SSE_TOKEN_QUERY。
 */
export const SSE_TOKEN_QUERY = import.meta.env.VITE_SSE_TOKEN_QUERY || 'access_token'

export const SSE_PATH = {
  PATIENT: '/api/patient/stream',
  DOCTOR: '/api/doctor/stream'
}
