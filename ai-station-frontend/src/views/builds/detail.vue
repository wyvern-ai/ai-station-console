<template>
  <div class="pipeline-detail-page">
    <div class="page-head">
      <a-button type="text" @click="$router.push('/builds')">
        <template #icon><icon-left /></template>
        返回
      </a-button>
      <h2>{{ pipeline?.name || `流水线 #${route.params.id}` }}</h2>
      <a-space>
        <a-button :loading="loading" @click="load">刷新</a-button>
        <a-button type="primary" @click="router.push(`/builds/${pipelineId}/edit`)">触发构建</a-button>
      </a-space>
    </div>

    <a-spin v-if="loading && !pipeline" style="width:100%;padding:48px;text-align:center" />

    <template v-if="pipeline">
      <!-- 流水线配置摘要 -->
      <a-card title="流水线配置" style="margin-bottom:16px">
        <a-descriptions :column="2" bordered size="small">
          <a-descriptions-item label="来源类型">
            <a-tag :color="pipeline.sourceType === 'GIT' ? 'arcoblue' : 'orange'" size="small">
              {{ pipeline.sourceType }}
            </a-tag>
          </a-descriptions-item>
          <a-descriptions-item label="Harbor">
            <a-tooltip v-if="pipeline.harborAddress && pipeline.harborName" :content="pipeline.harborName" mini>
              {{ pipeline.harborAddress }}
            </a-tooltip>
            <template v-else>{{ pipeline.harborAddress || pipeline.harborName || pipeline.harborRegistryId }}</template>
          </a-descriptions-item>
          <a-descriptions-item v-if="pipeline.publicGitUrl" label="Git 地址" :span="2">
            <code>{{ pipeline.publicGitUrl }}</code>
          </a-descriptions-item>
          <a-descriptions-item v-if="pipeline.defaultGitRefName" label="默认分支/Tag">
            {{ pipeline.defaultGitRefType }} / {{ pipeline.defaultGitRefName }}
          </a-descriptions-item>
          <a-descriptions-item label="Dockerfile">{{ pipeline.dockerfilePath }}</a-descriptions-item>
          <a-descriptions-item label="镜像路径">{{ pipeline.userRepositoryPath || '（自动推导）' }}</a-descriptions-item>
          <a-descriptions-item label="总运行次数">{{ pipeline.totalRuns }}</a-descriptions-item>
        </a-descriptions>
      </a-card>

      <!-- 运行历史 -->
      <a-card title="运行记录">
        <a-table
          :columns="runColumns"
          :data="runs"
          :loading="runsLoading"
          :pagination="runPagination"
          row-key="id"
          @page-change="onRunPageChange"
          @page-size-change="onRunPageSizeChange"
        >
          <template #runNumber="{ record }">
            <a-link @click="openRunDetail(record)">#{{ record.runNumber }}</a-link>
          </template>
          <template #status="{ record }">
            <a-tag :color="statusColor(record.status)" size="small">{{ record.statusDisplayName }}</a-tag>
          </template>
          <template #stages="{ record }">
            <div v-if="record.pipelineStages?.length" class="mini-pipeline">
              <template v-for="(s, i) in record.pipelineStages" :key="s.stageKey">
                <a-tooltip :content="`${s.title} · ${stageText(s.status)}`" mini>
                  <span class="mini-node" :class="`mini-${s.status.toLowerCase()}`">
                    <icon-loading v-if="s.status === 'RUNNING'" class="dot-spin" />
                    <icon-check-circle-fill v-else-if="s.status === 'SUCCEEDED'" />
                    <icon-close-circle-fill v-else-if="s.status === 'FAILED' || s.status === 'CANCELLED'" />
                    <icon-minus-circle v-else />
                  </span>
                </a-tooltip>
                <span v-if="i < record.pipelineStages.length - 1"
                  class="mini-line" :class="{ 'mini-line-done': s.status === 'SUCCEEDED' }" />
              </template>
            </div>
            <span v-else class="text-muted">—</span>
          </template>
          <!-- Kaniko Job：实际 phase 优先，Pod 已清理则从运行状态推导 -->
          <template #podPhase="{ record }">
            <a-tag
              v-if="effectivePodPhase(record)"
              size="small"
              :color="podPhaseColor(effectivePodPhase(record)!)"
            >{{ effectivePodPhase(record) }}</a-tag>
            <span v-else class="text-muted">—</span>
          </template>
          <template #duration="{ record }">
            <span :class="record.status === 'RUNNING' ? 'text-running' : ''">
              {{ calcDuration(record) }}
            </span>
          </template>
          <template #ref="{ record }">
            <span v-if="record.gitRefName">{{ record.gitRefType }} / {{ record.gitRefName }}</span>
            <span v-else-if="record.zipOriginalFilename">{{ record.zipOriginalFilename }}</span>
            <span v-else>—</span>
          </template>
          <template #imageTag="{ record }">
            <a-tooltip v-if="record.fullImageReference" :content="record.fullImageReference" mini>
              <span class="mono cell-ellipsis">{{ record.fullImageReference }}</span>
            </a-tooltip>
            <span v-else-if="record.imageTag" class="mono">{{ record.imageTag }}</span>
            <span v-else class="text-muted">—</span>
          </template>
          <template #executor="{ record }">
            <span>{{ record.createdName || '—' }}</span>
          </template>
          <template #time="{ record }">
            <span>{{ formatTime(record.createdAt) }}</span>
          </template>
          <template #action="{ record }">
            <a-space>
              <a-link @click="openRunDetail(record)">详情</a-link>
              <a-popconfirm
                v-if="record.status === 'RUNNING'"
                content="确认取消该构建？"
                @ok="doCancel(record)"
              >
                <a-link status="warning">取消</a-link>
              </a-popconfirm>
              <a-popconfirm
                v-else
                content="确认删除该运行记录？"
                ok-status="danger"
                ok-text="删除"
                @ok="doDeleteRun(record)"
              >
                <a-link status="danger">删除</a-link>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import {
  IconLeft, IconLoading, IconCheckCircleFill, IconCloseCircleFill, IconMinusCircle,
} from '@arco-design/web-vue/es/icon'
import { buildPipelineApi, type BuildPipeline, type BuildRun } from '../../api/imageBuild'
import { formatTime } from '../../utils/k8sFormat'

const route = useRoute()
const router = useRouter()
const pipelineId = Number(route.params.id)

const loading = ref(false)
const pipeline = ref<BuildPipeline | null>(null)

const runsLoading = ref(false)
const runs = ref<BuildRun[]>([])
const runPagination = reactive({ current: 1, pageSize: 10, total: 0, showTotal: true, showPageSize: true })

const ACTIVE = new Set(['PENDING', 'RUNNING'])
let pollTimer: ReturnType<typeof setInterval> | null = null

const runColumns = [
  { title: '#', slotName: 'runNumber', width: 60 },
  { title: '状态', slotName: 'status', width: 90 },
  { title: '引用/文件', slotName: 'ref', width: 160 },
  { title: '镜像', slotName: 'imageTag' },
  { title: '工作流', slotName: 'stages', width: 200 },
  { title: 'Kaniko Job', slotName: 'podPhase', width: 110 },
  { title: '执行时长', slotName: 'duration', width: 100 },
  { title: '执行人', slotName: 'executor', width: 90 },
  { title: '触发时间', slotName: 'time', width: 180 },
  { title: '操作', slotName: 'action', width: 130 },
]

function calcDuration(run: BuildRun): string {
  if (run.status === 'PENDING') return '等待中'
  if (!run.startedAt) return '—'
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

function stopPoll() {
  if (pollTimer) { clearInterval(pollTimer); pollTimer = null }
}

function startPollIfNeeded() {
  stopPoll()
  if (runs.value.some(r => ACTIVE.has(r.status))) {
    pollTimer = setInterval(() => silentRefreshRuns(), 4000)
  }
}

async function silentRefreshRuns() {
  try {
    const res = await buildPipelineApi.listRuns(pipelineId, runPagination.current, runPagination.pageSize)
    runs.value = res.items || []
    runPagination.total = res.pagination?.totalItems ?? 0
    if (!runs.value.some(r => ACTIVE.has(r.status))) stopPoll()
  } catch { /* ignore */ }
}

async function load() {
  loading.value = true
  try {
    pipeline.value = await buildPipelineApi.get(pipelineId)
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    loading.value = false
  }
  await loadRuns()
}

async function loadRuns() {
  runsLoading.value = true
  try {
    const res = await buildPipelineApi.listRuns(pipelineId, runPagination.current, runPagination.pageSize)
    runs.value = res.items || []
    runPagination.total = res.pagination?.totalItems ?? 0
    startPollIfNeeded()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    runsLoading.value = false
  }
}

async function doCancel(run: BuildRun) {
  try {
    await buildPipelineApi.cancelRun(pipelineId, run.id)
    Message.success('已取消')
    await loadRuns()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

async function doDeleteRun(run: BuildRun) {
  try {
    await buildPipelineApi.deleteRun(pipelineId, run.id)
    Message.success('已删除')
    await loadRuns()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

function openRunDetail(run: BuildRun) {
  router.push(`/builds/${pipelineId}/runs/${run.id}`)
}

function statusColor(status: string) {
  const map: Record<string, string> = {
    PENDING: 'gray', RUNNING: 'arcoblue', SUCCEEDED: 'green', FAILED: 'red', CANCELLED: 'orange',
  }
  return map[status] || 'gray'
}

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
function effectivePodPhase(run: BuildRun): string | null {
  if (run.podPhase) return run.podPhase
  const derive: Record<string, string> = {
    PENDING: 'Pending',
    SUCCEEDED: 'Succeeded',
    FAILED: 'Failed',
    CANCELLED: 'Cancelled',
  }
  return derive[run.status] ?? null
}

function onRunPageChange(page: number) { runPagination.current = page; loadRuns() }
function onRunPageSizeChange(size: number) { runPagination.pageSize = size; runPagination.current = 1; loadRuns() }

onMounted(load)
onUnmounted(stopPoll)
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.page-head h2 { margin: 0; flex: 1; font-size: 18px; }
.mono { font-family: 'Menlo', 'Consolas', monospace; font-size: 12px; }
.cell-ellipsis { display: block; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; max-width: 100%; }
.text-muted { color: var(--color-text-3); }
.text-running { color: var(--color-primary-6); font-size: 12px; }

/* Mini pipeline stages */
.mini-pipeline {
  display: flex;
  align-items: center;
  gap: 0;
}
.mini-node {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  flex-shrink: 0;
}
.mini-pending  { color: var(--color-text-4); }
.mini-running  { color: rgb(var(--primary-6)); }
.mini-succeeded { color: rgb(var(--green-6)); }
.mini-failed, .mini-cancelled { color: rgb(var(--red-6)); }
.mini-line {
  flex: 1;
  height: 2px;
  background: var(--color-border-2);
  min-width: 12px;
  max-width: 24px;
}
.mini-line-done { background: rgb(var(--green-6)); }
@keyframes spin { to { transform: rotate(360deg); } }
.dot-spin { animation: spin 1s linear infinite; }
</style>
