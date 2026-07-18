<template>
  <div class="run-detail-page">
    <div class="page-head">
      <a-button type="text" @click="$router.push(`/builds/${pipelineId}`)">
        <template #icon><icon-left /></template>
        返回
      </a-button>
      <h2>
        <span class="run-no">#{{ currentRun?.runNumber }}</span>
        <a-tag v-if="currentRun" :color="statusColor(currentRun.status)" size="small" style="margin-left:8px">
          {{ currentRun.statusDisplayName }}
        </a-tag>
      </h2>
      <a-space v-if="currentRun">
        <a-button :loading="refreshing" @click="doRefresh">刷新</a-button>
        <a-popconfirm
          v-if="currentRun.status === 'RUNNING'"
          content="确认取消该构建？"
          @ok="doCancel"
        >
          <a-button status="warning">取消</a-button>
        </a-popconfirm>
      </a-space>
    </div>

    <a-spin v-if="loading && !currentRun" style="width:100%;padding:48px;text-align:center" />

    <template v-if="currentRun">
      <!-- 构建流水线阶段 -->
      <a-card v-if="currentRun.pipelineStages?.length" title="构建进度" class="pipeline-card">
        <div class="pipeline-track">
          <template v-for="(s, i) in currentRun.pipelineStages" :key="s.stageKey">
            <div class="pipeline-node" :class="`node-${s.status.toLowerCase()}`">
              <div class="node-dot">
                <icon-loading v-if="s.status === 'RUNNING'" class="dot-spin" />
                <icon-check-circle-fill v-else-if="s.status === 'SUCCEEDED'" />
                <icon-close-circle-fill v-else-if="s.status === 'FAILED' || s.status === 'CANCELLED'" />
                <icon-minus-circle v-else />
              </div>
              <span class="node-label">{{ s.title }}</span>
              <span class="node-status-text">{{ stageText(s.status) }}</span>
            </div>
            <div v-if="i < currentRun.pipelineStages.length - 1"
              class="pipeline-connector"
              :class="{ 'connector-done': s.status === 'SUCCEEDED' }"
            />
          </template>
        </div>
      </a-card>

      <!-- 运行概要 -->
      <a-card title="运行概要" style="margin-bottom:16px">
        <a-descriptions :column="2" bordered size="small">
          <a-descriptions-item label="完整镜像" :span="2">
            <code>{{ currentRun.fullImageReference || '—' }}</code>
            <a-button v-if="currentRun.fullImageReference" type="text" size="mini"
              @click="copy(currentRun.fullImageReference)">复制</a-button>
          </a-descriptions-item>
          <a-descriptions-item label="引用/文件">
            <span v-if="currentRun.gitRefName">{{ currentRun.gitRefType }} / {{ currentRun.gitRefName }}</span>
            <span v-else-if="currentRun.zipOriginalFilename">{{ currentRun.zipOriginalFilename }}</span>
            <span v-else>—</span>
          </a-descriptions-item>
          <a-descriptions-item label="镜像 Tag">
            <code>{{ currentRun.imageTag }}</code>
          </a-descriptions-item>
          <a-descriptions-item label="K8s Job">{{ currentRun.k8sJobName || '—' }}</a-descriptions-item>
          <a-descriptions-item label="构建 Pod">{{ currentRun.k8sPodName || '—' }}</a-descriptions-item>
          <a-descriptions-item label="开始时间">{{ formatTime(currentRun.startedAt) }}</a-descriptions-item>
          <a-descriptions-item label="结束时间">{{ formatTime(currentRun.finishedAt) }}</a-descriptions-item>
          <a-descriptions-item v-if="currentRun.failureMessage" label="失败原因" :span="2">
            {{ currentRun.failureMessage }}
          </a-descriptions-item>
        </a-descriptions>
      </a-card>

      <!-- 构建日志 -->
      <a-card title="构建日志">
        <template v-if="!logPod">
          <div class="log-placeholder">
            <a-spin v-if="currentRun.status === 'PENDING' || currentRun.status === 'RUNNING'" />
            <span>{{ currentRun.status === 'PENDING' ? '等待构建 Pod 调度…' : '暂无 Pod 信息' }}</span>
          </div>
        </template>
        <template v-else>
          <div class="log-toolbar">
            <span class="log-meta"><icon-code /> Pod&nbsp;<code>{{ logPod }}</code></span>
            <a-button size="small" @click="reloadLog">
              <template #icon><icon-refresh /></template>
              重新加载
            </a-button>
          </div>
          <pre ref="logBoxRef" class="log-stream-box">{{ logContent || '（等待日志输出…）' }}</pre>
        </template>
      </a-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch, nextTick, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import {
  IconLeft, IconLoading, IconCheckCircleFill, IconCloseCircleFill,
  IconMinusCircle, IconRefresh, IconCode,
} from '@arco-design/web-vue/es/icon'
import { buildPipelineApi, type BuildRun } from '../../api/imageBuild'
import { formatTime } from '../../utils/k8sFormat'

const route = useRoute()
const pipelineId = Number(route.params.pipelineId)
const runId = Number(route.params.runId)

const loading = ref(false)
const refreshing = ref(false)
const currentRun = ref<BuildRun | null>(null)

const logPod = computed(() => currentRun.value?.k8sPodName || '')

// ── 日志 ──────────────────────────────────────────────────────────────────────
const logContent = ref('')
const logBoxRef = ref<HTMLElement | null>(null)
let logEventSource: EventSource | null = null
const LOG_MAX = 5000
let rawLines: string[] = []
let flushTimer: number | null = null
let logRetryTimer: number | null = null
let logRetryCount = 0
const LOG_RETRY_INTERVAL = 4000
const LOG_MAX_RETRIES = 40  // 最多重试 40 次 ≈ 2.7 分钟

let pollTimer: ReturnType<typeof setInterval> | null = null
const TERMINAL = new Set(['SUCCEEDED', 'FAILED', 'CANCELLED'])

function flushLogs() {
  if (rawLines.length > LOG_MAX) rawLines.splice(0, rawLines.length - LOG_MAX)
  logContent.value = rawLines.join('\n') || '（等待日志输出…）'
  nextTick(() => {
    if (logBoxRef.value) logBoxRef.value.scrollTop = logBoxRef.value.scrollHeight
  })
}

function appendLine(line: string) {
  rawLines.push(line)
  if (!flushTimer) {
    flushTimer = window.setTimeout(() => { flushLogs(); flushTimer = null }, 50)
  }
}

function stripAnsi(s: string): string {
  // eslint-disable-next-line no-control-regex
  return s.replace(/\x1B\[[\d;]*[A-Za-z]/g, '')
}

function closeLogStream() {
  logEventSource?.close()
  logEventSource = null
  if (flushTimer) { clearTimeout(flushTimer); flushTimer = null }
  if (logRetryTimer) { clearTimeout(logRetryTimer); logRetryTimer = null }
  logRetryCount = 0
}

async function fetchStaticLog(ns: string, pod: string, container: string, isInit: boolean): Promise<string> {
  const params = new URLSearchParams({ namespace: ns, pod, container, tail: '500' })
  if (isInit) params.set('init', 'true')
  const res = await fetch(`/api/v1/workloads/pods/logs?${params}`)
  if (!res.ok) return ''
  return res.text()
}

async function reloadLog() {
  closeLogStream()
  const run = currentRun.value
  const ns = run?.k8sNamespace
  const pod = logPod.value
  if (!ns || !pod) return

  rawLines = []
  logContent.value = ''

  const stages = run?.pipelineStages ?? []
  const initStages = stages.filter(s => s.loggable && s.containerName && s.stageKey !== 'BUILD')
  for (const stage of initStages) {
    try {
      const text = await fetchStaticLog(ns, pod, stage.containerName!, true)
      if (text.trim()) {
        appendLine(`▶ ${stage.title}`)
        text.split('\n').map(stripAnsi).forEach(l => appendLine(l))
        appendLine('')
      }
    } catch { /* ignore */ }
  }

  const buildStage = stages.find(s => s.stageKey === 'BUILD')
  if (rawLines.length > 0) appendLine(`▶ ${buildStage?.title ?? '构建并推送镜像'}`)
  flushLogs()

  startKanikoStream(ns, pod)
}

function startKanikoStream(ns: string, pod: string) {
  logEventSource?.close()
  logEventSource = null

  const params = new URLSearchParams({ namespace: ns, pod, container: 'kaniko', tail: '1000' })
  const es = new EventSource(`/api/v1/workloads/pods/logs/stream?${params}`)
  logEventSource = es

  es.onmessage = (ev) => {
    const line = stripAnsi(ev.data)
    // Pod 还在初始化时 K8s API 会返回 JSON 错误对象，过滤掉，等待重试
    if (line.startsWith('{"kind":"Status"')) return
    logRetryCount = 0
    appendLine(line)
  }

  es.onerror = () => {
    es.close()
    logEventSource = null
    const status = currentRun.value?.status ?? ''
    if (!TERMINAL.has(status) && logRetryCount < LOG_MAX_RETRIES) {
      logRetryCount++
      logRetryTimer = window.setTimeout(() => {
        logRetryTimer = null
        startKanikoStream(ns, pod)
      }, LOG_RETRY_INTERVAL)
    }
  }
}

// 监听 Pod 就绪后自动加载日志
watch(logPod, (pod) => {
  if (pod) reloadLog()
})

// 数据加载
async function load(silent = false) {
  if (!silent) loading.value = !currentRun.value
  try {
    currentRun.value = await buildPipelineApi.getRun(pipelineId, runId)
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    loading.value = false
  }
}

async function doRefresh() {
  refreshing.value = true
  try {
    currentRun.value = await buildPipelineApi.getRun(pipelineId, runId)
    if (logPod.value) await reloadLog()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    refreshing.value = false
  }
}

async function doCancel() {
  try {
    await buildPipelineApi.cancelRun(pipelineId, runId)
    Message.success('已取消')
    await doRefresh()
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

function copy(text: string) {
  navigator.clipboard.writeText(text).then(() => Message.success('已复制'))
}

function statusColor(status: string) {
  const map: Record<string, string> = {
    PENDING: 'gray', RUNNING: 'arcoblue', SUCCEEDED: 'green', FAILED: 'red', CANCELLED: 'orange',
  }
  return map[status] || 'gray'
}

function stageText(s: string): string {
  const m: Record<string, string> = {
    PENDING: '等待中', RUNNING: '进行中', SUCCEEDED: '已完成', FAILED: '已失败', CANCELLED: '已取消',
  }
  return m[s] || s
}

// 轮询：非终态时每 5s 静默刷新
watch(
  () => currentRun.value?.status,
  (status) => {
    if (pollTimer) { clearInterval(pollTimer); pollTimer = null }
    if (status && !TERMINAL.has(status)) {
      pollTimer = setInterval(() => load(true), 5000)
    }
  },
)

onMounted(async () => {
  await load()
  if (logPod.value) await reloadLog()
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
  closeLogStream()
})
</script>

<style scoped>
.page-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.page-head h2 {
  flex: 1;
  margin: 0;
  font-size: 18px;
  display: flex;
  align-items: center;
}
.run-no { font-weight: 600; }

/* Pipeline track */
.pipeline-card { margin-bottom: 16px; }
.pipeline-track {
  display: flex;
  align-items: flex-start;
  padding: 8px 4px;
  overflow-x: auto;
}
.pipeline-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  flex-shrink: 0;
  min-width: 96px;
}
.node-dot {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  border: 2px solid transparent;
}
.node-pending .node-dot  { background: var(--color-fill-3); color: var(--color-text-3); border-color: var(--color-border-2); }
.node-running .node-dot  { background: rgb(var(--primary-1)); color: rgb(var(--primary-6)); border-color: rgb(var(--primary-6)); }
.node-succeeded .node-dot { background: rgb(var(--green-1)); color: rgb(var(--green-6)); border-color: rgb(var(--green-6)); }
.node-failed .node-dot,
.node-cancelled .node-dot { background: rgb(var(--red-1)); color: rgb(var(--red-6)); border-color: rgb(var(--red-6)); }
.node-label { font-size: 13px; font-weight: 500; text-align: center; white-space: nowrap; }
.node-status-text { font-size: 11px; color: var(--color-text-3); white-space: nowrap; }
.pipeline-connector {
  flex: 1;
  height: 2px;
  background: var(--color-border-2);
  margin-top: 17px;
  min-width: 24px;
}
.connector-done { background: rgb(var(--green-6)); }
@keyframes spin { to { transform: rotate(360deg); } }
.dot-spin { animation: spin 1s linear infinite; }

/* Log */
.log-placeholder {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 24px;
  color: var(--color-text-2);
}
.log-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}
.log-meta { font-size: 13px; color: var(--color-text-2); }
.log-stream-box {
  margin: 0;
  display: block;
  width: 100%;
  box-sizing: border-box;
  min-height: 420px;
  max-height: calc(100vh - 300px);
  overflow-y: auto;
  padding: 12px 16px;
  background: #1a1a2e;
  color: #e0e0e0;
  border-radius: 6px;
  font-family: 'Consolas', 'Monaco', monospace;
  font-size: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
