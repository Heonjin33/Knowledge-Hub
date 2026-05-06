import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { LoginUserVO, UserInformationVO } from '@/types'
import * as userApi from '@/api'

export const useUserStore = defineStore('user', () => {
  const loginUser = ref<LoginUserVO | null>(null)
  const userProfile = ref<UserInformationVO | null>(null)
  const isLoading = ref(false)

  const isLoggedIn = computed(() => !!loginUser.value)
  const isAdmin = computed(() => loginUser.value?.role === 'admin')
  const isTeacher = computed(() => loginUser.value?.role === 'teacher' || loginUser.value?.role === 'admin')
  const userNickname = computed(() => loginUser.value?.nickname || loginUser.value?.account || '')
  const userAvatar = computed(() => loginUser.value?.avatar || null)

  async function fetchLoginUser() {
    isLoading.value = true
    try {
      const res = await userApi.getLoginUser()
      loginUser.value = res.data.data
    } catch {
      loginUser.value = null
    } finally {
      isLoading.value = false
    }
    return loginUser.value
  }

  async function fetchUserProfile() {
    isLoading.value = true
    try {
      const res = await userApi.getUserProfile()
      userProfile.value = res.data.data
      return userProfile.value
    } catch {
      userProfile.value = null
      return null
    } finally {
      isLoading.value = false
    }
  }

  async function handleLogin(data: LoginUserVO) {
    loginUser.value = data
  }

  async function handleLogout() {
    loginUser.value = null
    userProfile.value = null
    userApi.logout().catch(error => {
      console.error('Logout request failed:', error)
    })
  }

  function clearUser() {
    loginUser.value = null
    userProfile.value = null
  }

  return {
    loginUser,
    userProfile,
    isLoading,
    isLoggedIn,
    isAdmin,
    isTeacher,
    userNickname,
    userAvatar,
    fetchLoginUser,
    fetchUserProfile,
    handleLogin,
    handleLogout,
    clearUser
  }
})
