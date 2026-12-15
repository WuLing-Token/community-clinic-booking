import { handleMock } from './server'

/** axios 适配器：mock 的错误码与真实后端一样走 HTTP 状态，好让拦截器统一提示。 */
export function mockAdapter(config) {
  return new Promise((resolve, reject) => {
    window.setTimeout(() => {
      try {
        const data = handleMock(config)
        if (data.code === 0) {
          resolve({ data, status: 200, statusText: 'OK', headers: {}, config })
          return
        }
        const error = new Error(data.message)
        error.config = config
        error.response = { status: data.code || 400, data, headers: {} }
        error.isAxiosError = true
        reject(error)
      } catch (error) {
        error.config = config
        error.response = {
          status: 500,
          data: { code: 500, message: '系统繁忙，请稍后再试', data: null }
        }
        reject(error)
      }
    }, 40)
  })
}
