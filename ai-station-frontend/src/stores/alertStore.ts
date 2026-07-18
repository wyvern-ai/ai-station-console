import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { alertApi, type AlertEventResponse } from '../api/monitor'

/**
 * 告警状态 Store
 * 维护当前活跃（firing）告警列表，供导航栏徽标和告警页面共享。
 */
export const useAlertStore = defineStore('alert', () => {
  const firingEvents = ref<AlertEventResponse[]>([])
  const loading = ref(false)
  const lastFetchedAt = ref<number | null>(null)

  /** 活跃告警数量，用于导航栏徽标 */
  const firingCount = computed(() => firingEvents.value.length)

  /** 是否有未处理告警 */
  const hasActiveAlerts = computed(() => firingEvents.value.length > 0)

  /**
   * 拉取最新活跃告警列表。
   * 若 30 秒内已拉取过，不重复请求（节流保护）。
   */
  async function fetchFiringEvents(force = false) {
    const now = Date.now()
    if (!force && lastFetchedAt.value && now - lastFetchedAt.value < 30_000) {
      return
    }
    loading.value = true
    try {
      const data = await alertApi.listFiringEvents()
      firingEvents.value = data ?? []
      lastFetchedAt.value = now
    } catch (e) {
      console.error('[AlertStore] 拉取活跃告警失败:', e)
    } finally {
      loading.value = false
    }
  }

  /** 从列表中移除已手动恢复的事件（乐观更新，避免等待下次轮询刷新） */
  function removeEvent(id: number) {
    firingEvents.value = firingEvents.value.filter((e) => e.id !== id)
  }

  /** 清空状态（登出或切换环境时调用） */
  function reset() {
    firingEvents.value = []
    lastFetchedAt.value = null
  }

  return {
    firingEvents,
    loading,
    firingCount,
    hasActiveAlerts,
    fetchFiringEvents,
    removeEvent,
    reset,
  }
})
