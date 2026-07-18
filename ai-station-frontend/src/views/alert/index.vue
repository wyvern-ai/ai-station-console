<template>
  <div class="alert-page">
    <a-tabs default-active-key="events">
      <a-tab-pane key="events" title="告警事件">
        <div class="tab-header">
          <a-space>
            <a-select v-model="eventStatus" placeholder="状态筛选" allow-clear style="width:140px">
              <a-option value="firing">告警中</a-option>
              <a-option value="resolved">已恢复</a-option>
            </a-select>
            <a-button @click="loadEvents">
              <template #icon><icon-refresh /></template>
              刷新
            </a-button>
            <a-button
              v-if="selectedEventKeys.length > 0"
              type="primary"
              status="warning"
              :loading="batchResolving"
              @click="handleBatchResolve"
            >
              批量恢复（{{ selectedEventKeys.length }}）
            </a-button>
          </a-space>
        </div>
        <a-table
          :columns="eventColumns"
          :data="eventData"
          :loading="eventLoading"
          :pagination="eventPagination"
          row-key="id"
          :row-selection="{
            type: 'checkbox',
            showCheckedAll: true,
            onlyCurrent: true,
            checkboxProps: (record: AlertEventResponse) => ({ disabled: record.status !== 'firing' }),
          }"
          v-model:selectedKeys="selectedEventKeys"
          @page-change="handleEventPageChange"
          @page-size-change="handleEventPageSizeChange"
        >
          <template #level="{ record }">
            <a-tag :color="levelColor(record.level)">{{ record.levelDisplayName || record.level }}</a-tag>
          </template>
          <template #status="{ record }">
            <a-badge
              :status="record.status === 'firing' ? 'danger' : 'success'"
              :text="record.status === 'firing' ? '告警中' : '已恢复'"
            />
          </template>
          <template #action="{ record }">
            <a-link
              v-if="record.status === 'firing'"
              @click="handleResolve(record)"
            >手动恢复</a-link>
          </template>
        </a-table>
      </a-tab-pane>

      <a-tab-pane key="rules" title="告警规则">
        <div class="tab-header">
          <a-button type="primary" @click="openCreateModal">
            <template #icon><icon-plus /></template>
            新建规则
          </a-button>
        </div>
        <a-table
          :columns="ruleColumns"
          :data="ruleData"
          :loading="ruleLoading"
          :pagination="false"
          row-key="id"
        >
          <template #ruleType="{ record }">
            <span>{{ record.ruleTypeDisplayName || record.ruleType }}</span>
          </template>
          <template #level="{ record }">
            <a-tag :color="levelColor(record.level)">{{ record.levelDisplayName || record.level }}</a-tag>
          </template>
          <template #enabled="{ record }">
            <a-switch
              :model-value="record.enabled"
              @change="(val: unknown) => handleToggle(record, val as boolean)"
            />
          </template>
          <template #action="{ record }">
            <a-space>
              <a-link @click="openEditModal(record)">编辑</a-link>
              <a-popconfirm content="确认删除该告警规则？" @ok="handleDeleteRule(record)">
                <a-link status="danger">删除</a-link>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>
    </a-tabs>

    <!-- 新建 / 编辑规则弹窗 -->
    <a-modal
      v-model:visible="ruleModalVisible"
      :title="isEdit ? '编辑告警规则' : '新建告警规则'"
      :ok-loading="ruleSubmitting"
      @before-ok="handleRuleSubmit"
      @cancel="resetRuleForm"
    >
      <a-form :model="ruleForm" layout="vertical">
        <a-form-item label="规则名称" required>
          <a-input v-model="ruleForm.name" />
        </a-form-item>
        <a-form-item label="规则类型" required>
          <a-select v-model="ruleForm.ruleType" :disabled="isEdit">
            <a-option v-for="opt in alertMeta.ruleTypes" :key="opt.code" :value="opt.code">
              {{ opt.displayName }}
            </a-option>
          </a-select>
          <template v-if="isEdit" #extra>
            <span style="color: var(--color-text-3); font-size: 12px;">规则类型创建后不可修改</span>
          </template>
        </a-form-item>
        <a-form-item label="告警级别">
          <a-select v-model="ruleForm.level">
            <a-option v-for="opt in alertMeta.levels" :key="opt.code" :value="opt.code">
              {{ opt.displayName }}
            </a-option>
          </a-select>
        </a-form-item>
        <a-form-item label="触发阈值（可选）">
          <a-input-number v-model="ruleForm.threshold" placeholder="如 85（百分比）" style="width:100%" />
        </a-form-item>
        <a-form-item label="持续触发秒数">
          <a-input-number v-model="ruleForm.durationSec" :min="0" style="width:100%" />
        </a-form-item>
        <a-form-item label="描述">
          <a-textarea v-model="ruleForm.description" :rows="2" />
        </a-form-item>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, watch } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconRefresh, IconPlus } from '@arco-design/web-vue/es/icon'
import { alertApi, type AlertEventResponse, type AlertRuleResponse, type AlertMeta } from '../../api/monitor'
import { useAlertStore } from '../../stores/alertStore'

const alertStore = useAlertStore()

const alertMeta = reactive<AlertMeta>({ levels: [], ruleTypes: [] })

const eventLoading = ref(false)
const ruleLoading = ref(false)
const ruleSubmitting = ref(false)
const batchResolving = ref(false)
const eventData = ref<AlertEventResponse[]>([])
const ruleData = ref<AlertRuleResponse[]>([])
const eventStatus = ref('')
const ruleModalVisible = ref(false)
const isEdit = ref(false)
const editingId = ref<number | null>(null)
const selectedEventKeys = ref<number[]>([])

const eventPagination = reactive({ total: 0, current: 1, pageSize: 20, showTotal: true, showPageSize: true })

const EMPTY_FORM = () => ({
  name: '',
  ruleType: '',
  level: 'medium',
  threshold: null as number | null,
  durationSec: 300,
  description: '',
})

const ruleForm = ref(EMPTY_FORM())

const eventColumns = [
  { title: '规则名称', dataIndex: 'ruleName', width: 150 },
  { title: '级别', slotName: 'level', width: 80 },
  { title: '资源类型', dataIndex: 'targetType', width: 120 },
  { title: '资源名称', dataIndex: 'targetName', ellipsis: true },
  { title: '告警内容', dataIndex: 'message', ellipsis: true },
  { title: '状态', slotName: 'status', width: 100 },
  { title: '触发时间', dataIndex: 'firedAt', width: 170 },
  { title: '操作', slotName: 'action', width: 100 },
]

const ruleColumns = [
  { title: '规则名称', dataIndex: 'name' },
  { title: '类型', slotName: 'ruleType', width: 160 },
  { title: '级别', slotName: 'level', width: 80 },
  { title: '阈值', dataIndex: 'threshold', width: 80 },
  { title: '持续秒数', dataIndex: 'durationSec', width: 90 },
  { title: '启用', slotName: 'enabled', width: 80 },
  { title: '操作', slotName: 'action', width: 120 },
]

function levelColor(level: string) {
  return { high: 'red', medium: 'orange', low: 'blue' }[level] || 'gray'
}

async function loadEvents() {
  eventLoading.value = true
  try {
    const params: Record<string, unknown> = {
      page: eventPagination.current,
      size: eventPagination.pageSize,
      orderBy: 'fired_at',
      orderDirection: 'desc',
    }
    if (eventStatus.value) params.status = eventStatus.value
    const res = await alertApi.getEventsPage(params)
    eventData.value = res.items
    eventPagination.total = res.pagination.totalItems
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    eventLoading.value = false
  }
}

async function loadRules() {
  ruleLoading.value = true
  try {
    const res = await alertApi.getRulesPage({ page: 1, size: 100 })
    ruleData.value = res.items
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    ruleLoading.value = false
  }
}

function handleEventPageChange(page: number) {
  eventPagination.current = page
  selectedEventKeys.value = []
  loadEvents()
}

function handleEventPageSizeChange(pageSize: number) {
  eventPagination.pageSize = pageSize
  eventPagination.current = 1
  selectedEventKeys.value = []
  loadEvents()
}

async function handleResolve(record: AlertEventResponse) {
  try {
    await alertApi.resolveEvent(record.id)
    Message.success('已标记为已恢复')
    alertStore.removeEvent(record.id)
    loadEvents()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

async function handleBatchResolve() {
  if (selectedEventKeys.value.length === 0) return
  batchResolving.value = true
  try {
    await alertApi.batchResolveEvents(selectedEventKeys.value)
    Message.success(`已批量恢复 ${selectedEventKeys.value.length} 条告警`)
    selectedEventKeys.value.forEach(id => alertStore.removeEvent(id))
    selectedEventKeys.value = []
    loadEvents()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    batchResolving.value = false
  }
}

async function handleToggle(record: AlertRuleResponse, enabled: boolean) {
  try {
    await alertApi.toggleRule(record.id, enabled)
    record.enabled = enabled
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

async function handleDeleteRule(record: AlertRuleResponse) {
  try {
    await alertApi.deleteRule(record.id)
    Message.success('删除成功')
    loadRules()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

function resetRuleForm() {
  ruleForm.value = EMPTY_FORM()
  isEdit.value = false
  editingId.value = null
}

function openCreateModal() {
  resetRuleForm()
  ruleModalVisible.value = true
}

function openEditModal(record: AlertRuleResponse) {
  ruleForm.value = {
    name: record.name,
    ruleType: record.ruleType,
    level: record.level,
    threshold: record.threshold,
    durationSec: record.durationSec ?? 300,
    description: record.description ?? '',
  }
  isEdit.value = true
  editingId.value = record.id
  ruleModalVisible.value = true
}

async function handleRuleSubmit(done: (closed: boolean) => void) {
  if (!ruleForm.value.name.trim()) {
    Message.warning('规则名称不能为空')
    done(false)
    return
  }
  if (!isEdit.value && !ruleForm.value.ruleType) {
    Message.warning('请选择规则类型')
    done(false)
    return
  }
  ruleSubmitting.value = true
  try {
    if (isEdit.value && editingId.value !== null) {
      await alertApi.updateRule(editingId.value, {
        name: ruleForm.value.name,
        level: ruleForm.value.level,
        threshold: ruleForm.value.threshold,
        durationSec: ruleForm.value.durationSec,
        description: ruleForm.value.description,
      })
      Message.success('更新成功')
    } else {
      await alertApi.createRule({ ...ruleForm.value })
      Message.success('创建成功')
    }
    resetRuleForm()
    loadRules()
    done(true)
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
    done(false)
  } finally {
    ruleSubmitting.value = false
  }
}

watch(eventStatus, () => {
  eventPagination.current = 1
  loadEvents()
})

async function loadAlertMeta() {
  try {
    const meta = await alertApi.getMeta() as AlertMeta
    alertMeta.levels = meta.levels || []
    alertMeta.ruleTypes = meta.ruleTypes || []
  } catch (err: unknown) {
    console.warn('加载告警元数据失败:', err)
  }
}

onMounted(() => {
  loadAlertMeta()
  loadEvents()
  loadRules()
})
</script>

<style scoped>
.alert-page { min-height: 100%; }
.tab-header { margin-bottom: 12px; }
</style>
