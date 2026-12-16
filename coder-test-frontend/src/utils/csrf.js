// 当前会话的 CSRF Token：登录后从 /user/csrf 获取，由 request.js 与流式请求统一携带。
// 单独放在无依赖模块里，避免 request.js 与 Pinia store 互相循环引用。
let csrfToken = ''

export const setCsrfToken = (token) => {
  csrfToken = token || ''
}

export const getCsrfToken = () => csrfToken
