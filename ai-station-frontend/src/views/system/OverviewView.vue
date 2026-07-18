<template>
  <div class="system-page">
    <a-card title="系统信息" :loading="infoLoading">
      <a-descriptions :column="1" bordered>
        <a-descriptions-item label="系统名称">{{ sysInfo.name }}</a-descriptions-item>
        <a-descriptions-item label="版本">{{ sysInfo.version }}</a-descriptions-item>
        <a-descriptions-item label="描述">{{ sysInfo.description }}</a-descriptions-item>
        <a-descriptions-item label="Java 版本">{{ sysInfo.javaVersion }}</a-descriptions-item>
        <a-descriptions-item label="运行时间">{{ formatUptime(sysInfo.uptime) }}</a-descriptions-item>
      </a-descriptions>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import request from '../../api/index'

interface SystemInfo {
  name: string
  version: string
  description: string
  javaVersion: string
  uptime: number
}

const infoLoading = ref(false)
const sysInfo = ref<SystemInfo>({
  name: '-', version: '-', description: '-', javaVersion: '-', uptime: 0,
})

function formatUptime(ms: number) {
  if (!ms) return '-'
  const seconds = Math.floor(ms / 1000)
  const h = Math.floor(seconds / 3600)
  const m = Math.floor((seconds % 3600) / 60)
  const s = seconds % 60
  return `${h}h ${m}m ${s}s`
}

async function loadSystemInfo() {
  infoLoading.value = true
  try {
    sysInfo.value = await request.get<SystemInfo>('/v1/system/info')
  } catch (err: unknown) {
    Message.error('加载系统信息失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    infoLoading.value = false
  }
}

onMounted(() => {
  loadSystemInfo()
})
</script>

<style scoped>
.system-page { min-height: 100%; }
</style>
