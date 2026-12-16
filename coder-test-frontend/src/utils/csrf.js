// 当前会话的 CSRF Token：登录后从 /user/csrf 获取，由 request.js 与流式请求统一携带。
// 单独放在无依赖模块里，避免 request.js 与 Pinia store 互相循环引用。
let csrfToken = ''

// 需要 CSRF 校验的写方法（GET/HEAD/OPTIONS 属于安全方法）
const UNSAFE_METHODS = ['post', 'put', 'patch', 'delete']

export const setCsrfToken = (token) => {
  csrfToken = token || ''
}

export const getCsrfToken = () => csrfToken

// 给 axios 请求配置补齐 X-CSRF-Token 请求头（写方法且已有 Token 时）
export const attachCsrfHeader = (config) => {
  const method = (config.method || 'get').toLowerCase()
  if (UNSAFE_METHODS.includes(method) && csrfToken) {
    config.headers = config.headers || {}
    config.headers['X-CSRF-Token'] = csrfToken
  }
  return config
}
