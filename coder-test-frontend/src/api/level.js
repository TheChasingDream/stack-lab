import request from '../utils/request'

// 生成关卡（AI 长耗时：超时放宽到 300s，支持传入 config.signal 取消）
export const generateLevel = (data, config = {}) => {
  return request.post('/level/generate', data, { timeout: 300000, ...config })
}

// 获取关卡详情
export const getLevelDetail = (id) => {
  return request.get(`/level/${id}`)
}

// 分页获取精选关卡列表
export const getFeaturedLevels = (current = 1, pageSize = 10) => {
  return request.get('/level/featured', {
    params: { current, pageSize }
  })
}