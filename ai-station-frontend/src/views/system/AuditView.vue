<template>
  <div class="system-page">
    <a-card title="操作审计">
      <template #extra>
        <a-space>
          <a-select
            v-model="auditFilter.operation"
            placeholder="操作类型"
            allow-clear
            style="width: 120px"
            @change="onAuditFilterChange"
          >
            <a-option v-for="opt in auditMeta.operations" :key="opt.code" :value="opt.code">
              {{ opt.displayName }}
            </a-option>
          </a-select>
          <a-select
            v-model="auditFilter.targetType"
            placeholder="对象类型"
            allow-clear
            style="width: 120px"
            @change="onAuditFilterChange"
          >
            <a-option v-for="opt in auditMeta.targetTypes" :key="opt.code" :value="opt.code">
              {{ opt.displayName }}
            </a-option>
          </a-select>
          <a-button size="small" :loading="auditLoading" @click="loadAuditLogs">
            <template #icon><icon-refresh /></template>
          </a-button>
        </a-space>
      </template>
      <a-table
        :columns="auditColumns"
        :data="auditLogs"
        :loading="auditLoading"
        :pagination="{ total: auditTotal, pageSize: auditPageSize, current: auditPage,
                       onChange: onAuditPageChange, showTotal: true }"
        row-key="id"
        size="small"
      >
        <template #operation="{ record }">
          <span>{{ record.operationDisplayName || record.operation }}</span>
        </template>
        <template #targetType="{ record }">
          <span>{{ record.targetTypeDisplayName || record.targetType }}</span>
        </template>
        <template #targetName="{ record }">
          <span v-if="record.targetName">{{ record.targetName }}</span>
          <span v-else-if="record.targetId" class="audit-target-id">#{{ record.targetId }}</span>
          <span v-else class="audit-target-empty">-</span>
        </template>
        <template #result="{ record }">
          <a-tag :color="record.result === 'success' ? 'green' : 'red'" size="small">
            {{ record.result === 'success' ? '成功' : '失败' }}
          </a-tag>
        </template>
        <template #auditTime="{ record }">{{ formatTime(record.createdAt) }}</template>
      </a-table>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import request from '../../api/index'
import { formatTime } from '../../utils/k8sFormat'

interface AuditLog {
  id: number
  operation: string
  operationDisplayName: string
  targetType: string
  targetTypeDisplayName: string
  targetName: string
  operator: string
  result: string
  createdAt: string
}

interface EnumOption {
  code: string
  displayName: string
}

interface AuditLogMeta {
  targetTypes: EnumOption[]
  operations: EnumOption[]
}

interface PageResult<T> {
  items: T[]
  pagination?: { totalItems?: number }
}

const auditLoading = ref(false)
const auditLogs = ref<AuditLog[]>([])
const auditPage = ref(1)
const auditPageSize = ref(20)
const auditTotal = ref(0)
const auditFilter = reactive({ targetType: '', operation: '' })
const auditMeta = reactive<AuditLogMeta>({ targetTypes: [], operations: [] })

const auditColumns = [
  { title: '操作类型', slotName: 'operation', width: 160, ellipsis: true, tooltip: true },
  { title: '对象类型', slotName: 'targetType', width: 120 },
  { title: '对象名称', slotName: 'targetName', ellipsis: true, tooltip: true },
  { title: '操作人', dataIndex: 'operator', width: 100 },
  { title: '结果', slotName: 'result', width: 80 },
  { title: '时间', slotName: 'auditTime', width: 180 },
]

async function loadAuditMeta() {
  try {
    const meta = await request.get<AuditLogMeta>('/v1/audit-logs/meta')
    auditMeta.targetTypes = meta.targetTypes || []
    auditMeta.operations = meta.operations || []
  } catch (err: unknown) {
    console.warn('加载审计日志元数据失败:', err)
  }
}

function onAuditFilterChange() {
  auditPage.value = 1
  loadAuditLogs()
}

async function loadAuditLogs() {
  auditLoading.value = true
  try {
    const params: Record<string, unknown> = {
      page: auditPage.value,
      size: auditPageSize.value,
    }
    // 与 AuditLogFilter 上 @FormProperty 的 URL 名一致（Spring 宽松绑定 → 驼峰字段 → FilterParser）
    if (auditFilter.targetType) { params.target_type_eq = auditFilter.targetType }
    if (auditFilter.operation) { params.operation_eq = auditFilter.operation }
    const res = await request.get<PageResult<AuditLog>>('/v1/audit-logs/page', { params })
    auditLogs.value = res.items || []
    auditTotal.value = res.pagination?.totalItems || 0
  } catch (err: unknown) {
    Message.error('加载审计日志失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    auditLoading.value = false
  }
}

function onAuditPageChange(page: number) {
  auditPage.value = page
  loadAuditLogs()
}

onMounted(() => {
  loadAuditMeta()
  loadAuditLogs()
})
</script>

<style scoped>
.system-page { min-height: 100%; }
.audit-target-id {
  color: var(--color-text-3, #86909c);
  font-family: var(--font-family-code, monospace);
}
.audit-target-empty {
  color: var(--color-text-4, #c9cdd4);
}
</style>
