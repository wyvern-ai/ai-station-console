<template>
  <div class="terminal-page">
    <!-- Toolbar -->
    <div class="term-toolbar">
      <div class="term-toolbar-left">
        <a-button type="text" size="small" @click="$router.back()">
          <template #icon><icon-left /></template>
          返回
        </a-button>
        <a-divider direction="vertical" />
        <span class="term-label">实例名称：</span>
        <a-link @click.prevent="goDetail">{{ instanceName || '-' }}</a-link>
        <a-divider direction="vertical" />
        <span class="term-label">命名空间：</span>
        <span class="term-value">{{ namespace || '-' }}</span>
      </div>

      <div class="term-toolbar-center">
        <span class="term-label">Pod：</span>
        <a-select
          v-model="selectedPod"
          placeholder="选择 Pod"
          style="width: 230px"
          :loading="podsLoading"
          allow-clear
          @change="onPodChange"
        >
          <a-option v-for="p in pods" :key="p.name" :value="p.name">{{ p.name }}</a-option>
        </a-select>

        <template v-if="currentContainers.length > 1">
          <span class="term-label">容器：</span>
          <a-select
            v-model="selectedContainer"
            placeholder="选择容器"
            style="width: 160px"
            @change="connect"
          >
            <a-option v-for="c in currentContainers" :key="c" :value="c">{{ c }}</a-option>
          </a-select>
        </template>

        <a-tag :color="wsStatusColor" size="small">{{ wsStatusText }}</a-tag>
      </div>

      <div class="term-toolbar-right">
        <a-button size="small" :loading="reconnecting" @click="reconnect">
          <template #icon><icon-refresh /></template>
          重连
        </a-button>
        <a-button size="small" @click="clearTerminal">
          <template #icon><icon-delete /></template>
          清屏
        </a-button>
      </div>
    </div>

    <!-- xterm 容器 -->
    <div ref="xtermRef" class="term-container" @click="focusTerm" />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { IconLeft, IconRefresh, IconDelete } from '@arco-design/web-vue/es/icon'
import { Terminal } from 'xterm'
import { FitAddon } from 'xterm-addon-fit'
import { deploymentApi, type DeploymentDetail } from '../../api/deployment'
import { clusterApi, type PodInfo } from '../../api/cluster'
import 'xterm/css/xterm.css'

const route = useRoute()
const router = useRouter()

const deploymentId = computed(() => Number(route.params.id))

// 部署信息
const instanceName = ref('')
const namespace = ref('')

// Pod / 容器
const pods = ref<PodInfo[]>([])
const podsLoading = ref(false)
const selectedPod = ref('')
const selectedContainer = ref('')

const currentContainers = computed(() =>
  pods.value.find(p => p.name === selectedPod.value)?.containers ?? [],
)

// WebSocket 状态
type WsStatus = 'disconnected' | 'connecting' | 'connected'
const wsStatus = ref<WsStatus>('disconnected')
const reconnecting = ref(false)

const wsStatusColor = computed(() => {
  if (wsStatus.value === 'connected') return 'green'
  if (wsStatus.value === 'connecting') return 'orange'
  return 'red'
})
const wsStatusText = computed(() => {
  if (wsStatus.value === 'connected') return '● 已连接'
  if (wsStatus.value === 'connecting') return '○ 连接中'
  return '○ 未连接'
})

// xterm
const xtermRef = ref<HTMLElement | null>(null)
let term: Terminal | null = null
let fitAddon: FitAddon | null = null
let ws: WebSocket | null = null
let resizeObserver: ResizeObserver | null = null

// ── 工具：聚焦 xterm（直接操作内部 textarea，比 term.focus() 更可靠） ──────────
function focusTerm() {
  // 优先直接聚焦 xterm 内部的隐藏 textarea，触发 focus 事件启动 blink 定时器
  const ta = xtermRef.value?.querySelector<HTMLTextAreaElement>('.xterm-helper-textarea')
  if (ta) {
    ta.focus({ preventScroll: true })
  } else {
    term?.focus()
  }
}

// ── 初始化 xterm ──────────────────────────────────────────────────────────────

function initTerminal() {
  if (!xtermRef.value) return
  term = new Terminal({
    cursorBlink: true,
    cursorStyle: 'bar',
    cursorInactiveStyle: 'bar',
    fontSize: 14,
    fontFamily: "'Cascadia Code', 'Consolas', 'Menlo', monospace",
    theme: {
      background: '#0d1117',
      foreground: '#e6edf3',
      cursor: '#58a6ff',
    },
    scrollback: 5000,
  })
  fitAddon = new FitAddon()
  term.loadAddon(fitAddon)
  term.open(xtermRef.value)
  requestAnimationFrame(() => {
    fitAddon?.fit()
    focusTerm()
  })

  // 键盘输入 → WebSocket
  term.onData((data) => {
    if (ws && ws.readyState === WebSocket.OPEN) {
      ws.send(data)
    }
  })

  // 监听容器尺寸变化，通知后端调整 PTY
  resizeObserver = new ResizeObserver(() => {
    if (!fitAddon || !term || !ws) return
    fitAddon.fit()
    if (ws.readyState === WebSocket.OPEN) {
      ws.send(`RESIZE:${term.cols}:${term.rows}`)
    }
  })
  resizeObserver.observe(xtermRef.value)
}

// ── WebSocket ─────────────────────────────────────────────────────────────────

function connect() {
  if (!selectedPod.value || !namespace.value) return
  disconnectWs()
  wsStatus.value = 'connecting'

  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  const containerParam = selectedContainer.value
    ? `?container=${encodeURIComponent(selectedContainer.value)}`
    : ''
  const url = `${protocol}://${location.host}/ws/exec/${namespace.value}/${selectedPod.value}${containerParam}`

  ws = new WebSocket(url)

  ws.onopen = async () => {
    wsStatus.value = 'connected'
    if (term && ws) ws.send(`RESIZE:${term.cols}:${term.rows}`)
    // nextTick 等 Vue 状态更新完成后再聚焦，防止 DOM 重渲染抢走焦点
    await nextTick()
    focusTerm()
  }

  ws.onmessage = (e) => {
    term?.write(e.data as string)
  }

  ws.onclose = () => {
    wsStatus.value = 'disconnected'
    term?.write('\r\n\x1b[33m[连接已断开]\x1b[0m\r\n')
  }

  ws.onerror = () => {
    wsStatus.value = 'disconnected'
    term?.write('\r\n\x1b[31m[连接异常]\x1b[0m\r\n')
    // 先置空 onclose 再关闭，避免触发 onclose 的"连接已断开"提示造成双写
    if (ws) { ws.onclose = null; ws.close(); ws = null }
  }
}

function disconnectWs() {
  if (ws) {
    ws.onclose = null
    ws.onerror = null
    ws.close()
    ws = null
  }
  wsStatus.value = 'disconnected'
}

async function reconnect() {
  reconnecting.value = true
  try {
    term?.clear()
    disconnectWs()
    await loadPods()
    connect()
  } finally {
    reconnecting.value = false
  }
}

function clearTerminal() {
  term?.clear()
}

// ── 数据加载 ──────────────────────────────────────────────────────────────────

async function loadDetail() {
  try {
    const detail = await deploymentApi.getById(deploymentId.value) as DeploymentDetail
    instanceName.value = detail.instanceName
    namespace.value = detail.namespace
  } catch (err: unknown) {
    Message.error('加载部署信息失败: ' + (err instanceof Error ? err.message : String(err)))
  }
}

async function loadPods() {
  if (!namespace.value) return
  podsLoading.value = true
  try {
    const podList = await clusterApi.listPods(namespace.value) as PodInfo[]
    const name = instanceName.value
    pods.value = podList.filter(p => p.name === name || p.name.startsWith(name + '-'))

    // 自动选第一个 Running Pod
    if (!selectedPod.value || !pods.value.find(p => p.name === selectedPod.value)) {
      const running = pods.value.find(p => p.phase === 'Running') ?? pods.value[0]
      selectedPod.value = running?.name ?? ''
      if (selectedPod.value) {
        const containers = pods.value.find(p => p.name === selectedPod.value)?.containers ?? []
        selectedContainer.value = containers[0] ?? ''
      }
    }
  } catch (err: unknown) {
    Message.error('加载 Pod 列表失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    podsLoading.value = false
  }
}

function onPodChange(pod: string | undefined) {
  if (!pod) {
    selectedContainer.value = ''
    disconnectWs()
    return
  }
  const containers = pods.value.find(p => p.name === pod)?.containers ?? []
  selectedContainer.value = containers[0] ?? ''
  connect()
}

function goDetail() {
  router.push(`/deployments/${deploymentId.value}`)
}

// ── 生命周期 ──────────────────────────────────────────────────────────────────

onMounted(async () => {
  await loadDetail()
  await loadPods()
  await nextTick()
  initTerminal()
  if (selectedPod.value) connect()
})

onUnmounted(() => {
  disconnectWs()
  resizeObserver?.disconnect()
  term?.dispose()
})

watch(
  () => route.params.id,
  async () => {
    disconnectWs()
    term?.clear()
    await loadDetail()
    await loadPods()
    if (selectedPod.value) connect()
  },
)
</script>

<style scoped>
/*
 * BasicLayout: header=64px, content padding=24px
 * 用负 margin 抵消 padding，高度撑满内容区
 */
.terminal-page {
  display: flex;
  flex-direction: column;
  margin: -24px;
  height: calc(100vh - 64px);
  background: #0d1117;
  overflow: hidden;
}

.term-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 16px;
  background: #161b22;
  border-bottom: 1px solid #30363d;
  flex-shrink: 0;
  gap: 8px;
  min-height: 44px;
}

.term-toolbar-left,
.term-toolbar-center,
.term-toolbar-right {
  display: flex;
  align-items: center;
  gap: 6px;
}

.term-toolbar-left {
  flex: 0 0 auto;
}

.term-toolbar-center {
  flex: 1 1 auto;
  justify-content: center;
}

.term-toolbar-right {
  flex: 0 0 auto;
}

.term-label {
  font-size: 12px;
  color: #8b949e;
  white-space: nowrap;
}

.term-value {
  font-size: 13px;
  color: #e6edf3;
}

.term-container {
  flex: 1 1 0;
  overflow: hidden;
  padding: 4px;
}

/* xterm canvas 铺满容器 */
.term-container :deep(.xterm) {
  height: 100%;
}

.term-container :deep(.xterm-viewport) {
  overflow-y: auto !important;
}

/* 强制光标闪烁动画，防止全局 CSS 或 prefers-reduced-motion 静默抑制 */
.term-container :deep(.xterm-cursor-blink) {
  animation: xterm-cursor-blink 1s step-start 0s infinite !important;
  animation-play-state: running !important;
}
@keyframes xterm-cursor-blink {
  50% { opacity: 0; }
}
</style>
