import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

/**
 * 用户信息 Store
 * 从 Vite 环境变量中读取用户身份，提供给需要展示当前用户信息的组件使用。
 */
export const useUserStore = defineStore('user', () => {
  const userId = ref<string>(import.meta.env.VITE_USER_ID ?? 'dev-user')
  const userName = ref<string>(import.meta.env.VITE_USER_NAME ?? '开发者')

  /** 是否已登录（有 userId 即视为已登录） */
  const isLoggedIn = computed(() => Boolean(userId.value))

  /** 用于界面展示的用户简称（取用户名前 2 个字符） */
  const displayInitials = computed(() =>
    userName.value ? userName.value.slice(0, 2) : userId.value.slice(0, 2),
  )

  function setUser(id: string, name: string) {
    userId.value = id
    userName.value = name
  }

  return {
    userId,
    userName,
    isLoggedIn,
    displayInitials,
    setUser,
  }
})
