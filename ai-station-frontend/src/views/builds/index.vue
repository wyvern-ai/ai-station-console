<template>
  <div class="pipelines-page">
    <page-header title="镜像构建">
      <template #actions>
        <a-button :loading="loading" @click="loadPage">
          <template #icon><icon-refresh /></template>
          刷新
        </a-button>
        <a-button type="primary" @click="$router.push('/builds/new')">
          <template #icon><icon-plus /></template>
          新建流水线
        </a-button>
      </template>
    </page-header>

    <a-table
      :columns="columns"
      :data="tableData"
      :loading="loading"
      :pagination="pagination"
      row-key="id"
      @page-change="onPageChange"
      @page-size-change="onPageSizeChange"
    >
      <template #name="{ record }">
        <a-tooltip :content="record.name" mini>
          <a-link class="cell-ellipsis" @click="$router.push(`/builds/${record.id}`)">{{ record.name }}</a-link>
        </a-tooltip>
      </template>
      <template #source="{ record }">
        <a-tag size="small" :color="record.sourceType === 'GIT' ? 'arcoblue' : 'orange'">
          {{ record.sourceType === 'GIT' ? 'Git' : 'ZIP' }}
        </a-tag>
      </template>
      <template #harbor="{ record }">
        <a-tooltip :content="`${record.harborName || ''} ${record.harborAddress || ''}`.trim() || String(record.harborRegistryId)" mini>
          <span class="cell-ellipsis">{{ record.harborAddress || record.harborName || record.harborRegistryId }}</span>
        </a-tooltip>
      </template>
      <!-- 最近一次运行：编号（可跳转）+ 状态 + 时间 + 时长 -->
      <template #latestRun="{ record }">
        <template v-if="record.latestRun">
          <div class="latest-run-cell">
            <a-link class="run-no-link" @click="gotoRun(record)">
              #{{ record.latestRun.runNumber }}
            </a-link>
            <a-tag :color="statusColor(record.latestRun.status)" size="small" class="run-status-tag">
              {{ record.latestRun.statusDisplayName }}
            </a-tag>
            <span class="run-meta text-muted">
              {{ formatTime(record.latestRun.createdAt) }}
              <template v-if="calcDuration(record.latestRun)">
                · {{ calcDuration(record.latestRun) }}
              </template>
            </span>
          </div>
        </template>
        <span v-else class="text-muted">—</span>
      </template>
      <!-- 工作流：最近一次运行的阶段 -->
      <template #stages="{ record }">
        <div v-if="record.latestRun?.pipelineStages?.length" class="mini-pipeline">
          <template v-for="(s, i) in record.latestRun.pipelineStages" :key="s.stageKey">
            <a-tooltip :content="`${s.title} · ${stageText(s.status)}`" mini>
              <span class="mini-node" :class="`mini-${s.status.toLowerCase()}`">
                <icon-loading v-if="s.status === 'RUNNING'" class="dot-spin" />
                <icon-check-circle-fill v-else-if="s.status === 'SUCCEEDED'" />
                <icon-close-circle-fill v-else-if="s.status === 'FAILED' || s.status === 'CANCELLED'" />
                <icon-minus-circle v-else />
              </span>
            </a-tooltip>
            <span v-if="i < record.latestRun!.pipelineStages!.length - 1"
              class="mini-line" :class="{ 'mini-line-done': s.status === 'SUCCEEDED' }" />
          </template>
        </div>
        <span v-else class="text-muted">—</span>
      </template>
      <!-- Kaniko Job：实际 phase 优先，Pod 已清理则从运行状态推导 -->
      <template #podPhase="{ record }">
        <template v-if="record.latestRun">
          <a-tag
            v-if="effectivePodPhase(record.latestRun)"
            size="small"
            :color="podPhaseColor(effectivePodPhase(record.latestRun)!)"
          >{{ effectivePodPhase(record.latestRun) }}</a-tag>
          <span v-else class="text-muted">—</span>
        </template>
        <span v-else class="text-muted">—</span>
      </template>
      <template #runs="{ record }">
        {{ record.totalRuns }}
      </template>
      <template #action="{ record }">
        <a-space size="mini">
          <a-tooltip content="执行" mini>
            <button class="btn-run" @click="router.push(`/builds/${record.id}/edit`)">
              <icon-play-arrow-fill class="btn-run-icon" />
            </button>
          </a-tooltip>
          <a-dropdown trigger="click" @select="(key: string) => handleAction(key, record)">
            <a-button type="text" size="small">
              <template #icon><icon-more /></template>
            </a-button>
            <template #content>
              <a-doption value="detail">详情</a-doption>
              <a-doption value="delete" class="option-danger">删除</a-doption>
            </template>
          </a-dropdown>
        </a-space>
      </template>
    </a-table>

  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { useRouter } from 'vue-router'
import { Message, Modal } from '@arco-design/web-vue'
import {
  IconPlus, IconRefresh, IconPlayArrowFill, IconMore,
  IconLoading, IconCheckCircleFill, IconCloseCircleFill, IconMinusCircle,
} from '@arco-design/web-vue/es/icon'
import PageHeader from '../../components/common/PageHeader.vue'
import { buildPipelineApi, type BuildPipeline, type BuildRunSummary } from '../../api/imageBuild'
import { formatTime } from '../../utils/k8sFormat'

const router = useRouter()
const loading = ref(false)
const tableData = ref<BuildPipeline[]>([])
const pagination = reactive({ current: 1, pageSize: 10, total: 0, showTotal: true, showPageSize: true })

const ACTIVE_STATUSES = new Set(['PENDING', 'RUNNING'])
let pollTimer: ReturnType<typeof setInterval> | null = null

const columns = [
  { title: '流水线名称', dataIndex: 'name', slotName: 'name', width: 200 },
  { title: '代码来源', dataIndex: 'sourceType', slotName: 'source', width: 80 },
  { title: 'Harbor 镜像仓', dataIndex: 'harborRegistryId', slotName: 'harbor', width: 170 },
  { title: '最近一次运行', slotName: 'latestRun', width: 280 },
  { title: '工作流', slotName: 'stages', width: 160 },
  { title: 'Kaniko Job', slotName: 'podPhase', width: 110 },
  { title: '运行次数', slotName: 'runs', width: 80 },
  { title: '操作', slotName: 'action', width: 80 },
]

function calcDuration(run: BuildRunSummary): string {
  if (!run.startedAt) return ''
  const start = new Date(run.startedAt).getTime()
  const end = run.finishedAt ? new Date(run.finishedAt).getTime() : Date.now()
  const s = Math.floor((end - start) / 1000)
  if (s < 60) return `${s}s`
  const m = Math.floor(s / 60)
  if (m < 60) return `${m}m ${s % 60}s`
  return `${Math.floor(m / 60)}h ${m % 60}m`
}

function stageText(s: string): string {
  const m: Record<string, string> = {
    PENDING: '等待中', RUNNING: '进行中', SUCCEEDED: '已完成', FAILED: '已失败', CANCELLED: '已取消',
  }
  return m[s] || s
}

function gotoRun(record: BuildPipeline) {
  if (record.latestRun) {
    router.push(`/builds/${record.id}/runs/${record.latestRun.id}`)
  }
}

function hasActiveRun(data: BuildPipeline[]) {
  return data.some(p => p.latestRun && ACTIVE_STATUSES.has(p.latestRun.status))
}

function stopPoll() {
  if (pollTimer) { clearInterval(pollTimer); pollTimer = null }
}

function startPollIfNeeded() {
  stopPoll()
  if (hasActiveRun(tableData.value)) {
    pollTimer = setInterval(() => silentRefresh(), 5000)
  }
}

async function silentRefresh() {
  try {
    const res = await buildPipelineApi.list(pagination.current, pagination.pageSize)
    tableData.value = res.items || []
    pagination.total = res.pagination?.totalItems ?? 0
    if (!hasActiveRun(tableData.value)) stopPoll()
  } catch { /* 静默忽略 */ }
}

async function loadPage() {
  loading.value = true
  try {
    const res = await buildPipelineApi.list(pagination.current, pagination.pageSize)
    tableData.value = res.items || []
    pagination.total = res.pagination?.totalItems ?? 0
    startPollIfNeeded()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    loading.value = false
  }
}

function handleAction(key: string, record: BuildPipeline) {
  if (key === 'detail') {
    router.push(`/builds/${record.id}`)
  } else if (key === 'delete') {
    Modal.confirm({
      title: '删除流水线',
      content: `确认删除「${record.name}」及所有运行记录？此操作不可逆。`,
      okText: '删除',
      okButtonProps: { status: 'danger' },
      onOk: () => handleDelete(record.id),
    })
  }
}

async function handleDelete(id: number) {
  try {
    await buildPipelineApi.delete(id)
    Message.success('已删除')
    loadPage()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

function statusColor(status: string) {
  const map: Record<string, string> = {
    PENDING: 'gray', RUNNING: 'arcoblue', SUCCEEDED: 'green', FAILED: 'red', CANCELLED: 'orange',
  }
  return map[status] || 'gray'
}

/** K8s Pod phase → Arco Design tag color */
function podPhaseColor(phase: string) {
  const map: Record<string, string> = {
    Pending: 'orange',
    Running: 'arcoblue',
    Succeeded: 'green',
    Failed: 'red',
    Cancelled: 'gray',
    Unknown: 'gray',
  }
  return map[phase] || 'gray'
}

/**
 * 返回要展示的 Pod Phase：
 * - 后端返回了实际 phase → 直接使用
 * - Pod 已被 K8s 清理（phase 为 null）→ 从运行状态推导终态
 */
function effectivePodPhase(run: BuildRunSummary): string | null {
  if (run.podPhase) return run.podPhase
  const derive: Record<string, string> = {
    PENDING: 'Pending',
    SUCCEEDED: 'Succeeded',
    FAILED: 'Failed',
    CANCELLED: 'Cancelled',
  }
  return derive[run.status] ?? null
}

function onPageChange(page: number) { pagination.current = page; loadPage() }
function onPageSizeChange(size: number) { pagination.pageSize = size; pagination.current = 1; loadPage() }

onMounted(loadPage)
onUnmounted(stopPoll)
</script>

<style scoped>
.text-muted { color: var(--color-text-3); }
.cell-ellipsis {
  display: block;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  max-width: 100%;
}

/* 最近一次运行 */
.latest-run-cell {
  display: flex;
  align-items: center;
  gap: 4px;
  flex-wrap: nowrap;
  min-width: 0;
  overflow: hidden;
}
.run-no-link { font-weight: 600; flex-shrink: 0; font-size: 12px; }
.run-status-tag { flex-shrink: 0; }
.run-meta { font-size: 11px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

/* 工作流小图标 */
.mini-pipeline { display: flex; align-items: center; }
.mini-node {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  flex-shrink: 0;
}
.mini-pending   { color: var(--color-text-4); }
.mini-running   { color: rgb(var(--primary-6)); }
.mini-succeeded { color: rgb(var(--green-6)); }
.mini-failed, .mini-cancelled { color: rgb(var(--red-6)); }
.mini-line {
  flex: 1;
  height: 2px;
  background: var(--color-border-2);
  min-width: 10px;
  max-width: 20px;
}
.mini-line-done { background: rgb(var(--green-6)); }
@keyframes spin { to { transform: rotate(360deg); } }
.dot-spin { animation: spin 1s linear infinite; }

/* 执行按钮 */
.btn-run {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  border: 1.5px solid transparent;
  background:
    linear-gradient(white, white) padding-box,
    linear-gradient(135deg, #4facfe 0%, #00f2fe 40%, #43e97b 100%) border-box;
  cursor: pointer;
  transition: transform 0.15s, box-shadow 0.15s;
  padding: 0;
  outline: none;
}
.btn-run:hover {
  transform: scale(1.15);
  box-shadow: 0 1px 6px rgba(79, 172, 254, 0.4);
}
.btn-run-icon { font-size: 11px; color: #1d7cf2; margin-left: 1px; }
:deep(.option-danger) { color: var(--color-danger-6) !important; }
</style>
