import request from '../utils/request'

// 提交答案（AI 评分长耗时：超时放宽到 300s，支持传入 config.signal 取消）
export const submitAnswer = (data, config = {}) => {
  return request.post('/user-level/submit', data, { timeout: 300000, ...config })
}

// 获取闯关详情
export const getUserLevelDetail = (id) => {
  return request.get(`/user-level/${id}`)
}

// 分页获取闯关历史
export const getUserLevelHistory = (current = 1, pageSize = 10) => {
  return request.get('/user-level/history', { params: { current, pageSize } })
}

// 获取闯关统计
export const getUserLevelStats = () => {
  return request.get('/user-level/history/stats')
}
