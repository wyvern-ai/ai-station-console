<template>
  <div class="system-page">
    <a-card title="系统配置">
      <template #extra>
        <a-button size="small" :loading="configLoading" @click="loadConfigs">
          <template #icon><icon-refresh /></template>
          刷新
        </a-button>
      </template>
      <a-table
        :columns="configColumns"
        :data="visibleConfigs"
        :loading="configLoading"
        :pagination="false"
        row-key="configKey"
        size="small"
        table-layout-fixed
      >
        <template #configValue="{ record }: { record: SystemConfig }">
          <a-input
            v-if="editingKey === record.configKey"
            v-model="editingValue"
            size="small"
            style="width: 100%"
            @press-enter="saveConfig(record)"
          />
          <span v-else>{{ record.configValue }}</span>
        </template>
        <template #actions="{ record }: { record: SystemConfig }">
          <template v-if="editingKey === record.configKey">
            <a-link status="success" @click="saveConfig(record)">保存</a-link>
            <a-link style="margin-left: 4px" @click="cancelEdit">取消</a-link>
          </template>
          <a-link v-else @click="startEdit(record)">编辑</a-link>
        </template>
      </a-table>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import request from '../../api/index'

interface SystemConfig {
  configKey: string
  configValue: string
  description: string
}

const configLoading = ref(false)
const configs = ref<SystemConfig[]>([])
const editingKey = ref<string | null>(null)
const editingValue = ref('')

const HIDDEN_CONFIG_KEYS = new Set(['k8s.kubeconfig-content'])
const visibleConfigs = computed(() =>
  configs.value.filter(c => !HIDDEN_CONFIG_KEYS.has(c.configKey))
)

const configColumns = [
  { title: '配置键', dataIndex: 'configKey', width: 220, ellipsis: true },
  { title: '配置值', slotName: 'configValue', width: 160 },
  { title: '说明', dataIndex: 'description', width: 540, ellipsis: true },
  { title: '操作', slotName: 'actions', width: 80 },
]

async function loadConfigs() {
  configLoading.value = true
  try {
    configs.value = (await request.get<SystemConfig[]>('/v1/system/configs')) || []
  } catch (err: unknown) {
    configs.value = []
    Message.error('系统配置加载失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    configLoading.value = false
  }
}

function startEdit(record: SystemConfig) {
  editingKey.value = record.configKey
  editingValue.value = record.configValue
}

function cancelEdit() {
  editingKey.value = null
  editingValue.value = ''
}

async function saveConfig(record: SystemConfig) {
  try {
    await request.put(`/v1/system/configs/${record.configKey}`, { configValue: editingValue.value })
    record.configValue = editingValue.value
    cancelEdit()
    Message.success('配置已保存')
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

onMounted(() => {
  loadConfigs()
})
</script>

<style scoped>
.system-page { min-height: 100%; }
</style>
