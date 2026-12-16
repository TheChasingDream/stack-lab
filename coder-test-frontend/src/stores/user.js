import { defineStore } from 'pinia'
import { ref } from 'vue'
import * as userApi from '../api/user'
import { setCsrfToken } from '../utils/csrf'
import { ElMessage } from 'element-plus'

export const useUserStore = defineStore('user', () => {
  const user = ref(null)
  const isLoggedIn = ref(false)
  const userLoaded = ref(false) // 是否已尝试拉取过登录态，避免首屏重复请求

  // 拉取当前会话的 CSRF Token（登录/会话轮换后需要重新获取）
  const refreshCsrfToken = async () => {
    try {
      const token = await userApi.getCsrfToken()
      setCsrfToken(token)
      return token
    } catch (error) {
      setCsrfToken('')
      return ''
    }
  }

  // 登录
  const loginUser = async (loginData) => {
    try {
      const userData = await userApi.login(loginData)
      user.value = userData
      isLoggedIn.value = true
      userLoaded.value = true
      await refreshCsrfToken()
      ElMessage.success('登录成功')
      return userData
    } catch (error) {
      throw error
    }
  }

  // 注册
  const registerUser = async (registerData) => {
    try {
      await userApi.register(registerData)
      ElMessage.success('注册成功')
    } catch (error) {
      throw error
    }
  }

  // 注销
  const logoutUser = async () => {
    try {
      await userApi.logout()
      user.value = null
      isLoggedIn.value = false
      userLoaded.value = true
      setCsrfToken('')
      ElMessage.success('注销成功')
    } catch (error) {
      console.error('注销失败:', error)
    }
  }

  // 获取当前用户信息
  const getCurrentUser = async () => {
    try {
      const userData = await userApi.getCurrentUser()
      user.value = userData
      isLoggedIn.value = true
      await refreshCsrfToken()
      return userData
    } catch (error) {
      user.value = null
      isLoggedIn.value = false
      setCsrfToken('')
      return null
    } finally {
      userLoaded.value = true
    }
  }

  // 修改昵称
  const updateNickname = async (nickname) => {
    const updatedUser = await userApi.updateNickname({ nickname })
    user.value = updatedUser
    ElMessage.success('昵称已更新')
    return updatedUser
  }

  // 更新用户薪资
  const updateUserSalary = (newSalary) => {
    if (user.value) {
      user.value.salary = newSalary
    }
  }

  return {
    user,
    isLoggedIn,
    userLoaded,
    loginUser,
    registerUser,
    logoutUser,
    getCurrentUser,
    refreshCsrfToken,
    updateNickname,
    updateUserSalary
  }
})
