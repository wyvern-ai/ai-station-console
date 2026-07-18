<template>
  <a-badge :status="badgeStatus" :text="status" />
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  /** 状态字符串，如 Running / Pending / Failed 等 */
  status: string
}>()

/** 部署实例状态 → Arco Design Badge status 映射 */
const STATUS_MAP: Record<string, string> = {
  Running: 'success',
  Deleting: 'processing',
  Pending: 'warning',
  Failed: 'danger',
  Stopped: 'default',
  Completed: 'normal',
}

const badgeStatus = computed(() => STATUS_MAP[props.status] ?? 'default')
</script>
