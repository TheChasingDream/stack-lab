import axios from 'axios'
import { ElMessage } from 'element-plus'
import { attachCsrfHeader } from './csrf'

// 创建axios实例
// 默认超时 60s；AI 生成/评分等长耗时接口在各自 api 里单独放宽到 300s
const request = axios.create({
  baseURL: '/api',
  timeout: 60000,
  withCredentials: true // 携带cookie
})

// 是否为调用方主动取消（AbortController.abort()），供业务层区分处理
export const isCanceledError = (error) =>
  axios.isCancel(error) || error?.code === 'ERR_CANCELED'

// 是否为超时
const isTimeoutError = (error) =>
  error?.code === 'ECONNABORTED' || /timeout/i.test(error?.message || '')


// 40100 未登录/登录过期：清登录态并跳登录页（动态 import 规避与 router/store 的循环依赖）
function handleUnauthorized() {
  import('../stores/user').then(({ useUserStore }) => {
    const store = useUserStore()
    store.user = null
    store.isLoggedIn = false
  }).catch(() => {})
  import('../router').then(({ default: router }) => {
    if (router.currentRoute.value.path !== '/login') {
      router.push('/login')
    }
  }).catch(() => {})
}

// 请求拦截器
request.interceptors.request.use(
  (config) => attachCsrfHeader(config),
  (error) => {
    return Promise.reject(error)
  }
)

// 响应拦截器
request.interceptors.response.use(
  (response) => {
    const { data } = response
    
    // 如果是文件下载等特殊请求，直接返回
    if (response.config.responseType === 'blob') {
      return response
    }
    
    // 根据后端接口文档，正常响应格式为 { code, data, message }
    if (data.code === 0) {
      return data.data
    }
    // 40100：未登录/登录过期。除启动时的 /user/current 静默检查外，统一清态并跳登录
    if (data.code === 40100) {
      const url = response.config.url || ''
      if (!url.includes('/user/current')) {
        ElMessage.warning('登录已过期，请重新登录')
        handleUnauthorized()
      }
      return Promise.reject(new Error(data.message || '未登录'))
    }
    // 40300：CSRF Token 失效（如其他标签页刷新了会话），刷新 Token 后自动重试一次
    if (data.code === 40300 && !response.config._csrfRetried) {
      response.config._csrfRetried = true
      return import('../stores/user')
        .then(({ useUserStore }) => useUserStore().refreshCsrfToken())
        .then((token) => {
          if (!token) {
            return Promise.reject(new Error(data.message || 'CSRF 校验失败，请刷新页面后重试'))
          }
          return request(response.config)
        })
    }
    ElMessage.error(data.message || '请求失败')
    return Promise.reject(new Error(data.message || '请求失败'))
  },
  (error) => {
    // 主动取消：不做任何全局提示，由调用方决定是否告知用户
    if (isCanceledError(error)) {
      return Promise.reject(error)
    }

    // 超时：与"网络连接失败"区分开，提示更准确
    if (isTimeoutError(error)) {
      console.error('请求超时:', error)
      ElMessage.error('请求超时，请稍后重试')
      return Promise.reject(error)
    }

    console.error('请求错误:', error)
    
    if (error.response) {
      const { status, data } = error.response
      
      switch (status) {
        case 401:
          // 除 /user/current 静默检查外，统一清态并跳登录
          if (!error.config.url?.includes('/user/current')) {
            ElMessage.error('未登录或登录已过期')
            handleUnauthorized()
          }
          break
        case 403:
          ElMessage.error('没有权限')
          break
        case 404:
          ElMessage.error('请求的资源不存在')
          break
        case 500:
          ElMessage.error('服务器内部错误')
          break
        default:
          ElMessage.error(data?.message || '请求失败')
      }
    } else if (error.request) {
      ElMessage.error('网络连接失败')
    } else {
      ElMessage.error('请求配置错误')
    }
    
    return Promise.reject(error)
  }
)

export default request
