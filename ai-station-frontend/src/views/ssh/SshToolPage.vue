<template>
  <div class="ssh-tool-page">
    <!-- 多会话 Tab 栏 -->
    <div class="session-bar">
      <div
        v-for="(s, i) in sessions"
        :key="s.id"
        class="session-tab"
        :class="{ active: i === activeIdx }"
        @click="switchTo(i)"
        @contextmenu.prevent="openCtxMenu($event, i)"
      >
        <span class="session-tab-label">{{ s.label }}</span>
        <a-button
          class="session-tab-close"
          size="mini"
          type="text"
          @click.stop="closeSession(i)"
        >
          <template #icon><icon-close /></template>
        </a-button>
      </div>
      <a-button class="session-add-btn" type="text" size="small" @click="addSession">
        <template #icon><icon-plus /></template>
      </a-button>
    </div>

    <!-- 各会话内容（用 v-show 保留 DOM，切换时不销毁终端） -->
    <div
      v-for="(s, i) in sessions"
      :key="s.id"
      v-show="i === activeIdx"
      class="session-pane"
    >
      <!-- 连接表单（仅在未连接且未断开过时显示；已断开的保留在终端页展示原因，避免 UI 瞬切丢失上下文） -->
      <div v-if="!s.connected && !s.disconnected" class="connect-form">
        <div class="connect-form-inner">
          <div class="connect-form-title">SSH 连接</div>

          <!-- 凭据选择 -->
          <a-form layout="vertical">
            <a-form-item label="选择凭据（可选）">
              <a-select
                v-model="s.selectedCredentialId"
                allow-clear
                placeholder="选择已保存凭据，或手动填写下方参数"
                style="width: 100%"
                @change="(v: number | null) => onCredentialChange(i, v)"
              >
                <a-optgroup v-if="privateCredentials.length" label="我的凭据（私有）">
                  <a-option v-for="c in privateCredentials" :key="c.id" :value="c.id">
                    {{ c.name }} — {{ c.username }}@{{ c.host }}:{{ c.port }}
                  </a-option>
                </a-optgroup>
                <a-optgroup v-if="sharedCredentials.length" label="共享凭据">
                  <a-option v-for="c in sharedCredentials" :key="c.id" :value="c.id">
                    {{ c.name }} — {{ c.username }}@{{ c.host }}:{{ c.port }}
                  </a-option>
                </a-optgroup>
              </a-select>
            </a-form-item>

            <a-divider style="margin: 8px 0">或手动填写</a-divider>

            <a-row :gutter="8">
              <a-col :span="16">
                <a-form-item label="主机地址">
                  <a-input v-model="s.form.host" placeholder="IP 或域名" />
                </a-form-item>
              </a-col>
              <a-col :span="8">
                <a-form-item label="端口">
                  <a-input-number v-model="s.form.port" :min="1" :max="65535" style="width: 100%" />
                </a-form-item>
              </a-col>
            </a-row>
            <a-form-item label="用户名">
              <a-input v-model="s.form.username" placeholder="如 root、ubuntu、deploy" />
            </a-form-item>
            <a-form-item label="认证方式">
              <a-radio-group v-model="s.form.authType" type="button">
                <a-radio value="PASSWORD">密码</a-radio>
                <a-radio value="PRIVATE_KEY">私钥</a-radio>
              </a-radio-group>
            </a-form-item>
            <a-form-item v-if="s.form.authType === 'PASSWORD'" label="密码">
              <a-input-password v-model="s.form.secret" placeholder="登录密码" />
            </a-form-item>
            <template v-else>
              <a-form-item label="SSH 私钥">
                <a-textarea
                  v-model="s.form.secret"
                  :auto-size="{ minRows: 4, maxRows: 10 }"
                  placeholder="-----BEGIN ... PRIVATE KEY-----"
                />
              </a-form-item>
              <a-form-item label="私钥口令（可选）">
                <a-input-password v-model="s.form.passphrase" placeholder="加密私钥时填写" allow-clear />
              </a-form-item>
            </template>

            <a-form-item>
              <a-button type="primary" :loading="s.connecting" @click="connectSession(i)">
                连接
              </a-button>
            </a-form-item>
          </a-form>
        </div>
      </div>

      <!-- 终端区域（已连接或已断开均显示：断开状态下也要让用户看到终端缓冲区和断开原因） -->
      <div v-show="s.connected || s.disconnected" class="term-wrap">
        <div class="term-toolbar" @contextmenu.prevent="openCtxMenu($event, i)">
          <a-space>
            <a-tag v-if="s.connected" color="green" size="small">● 已连接</a-tag>
            <a-tag v-else color="red" size="small">● 已断开{{ s.disconnectReason ? ` · ${s.disconnectReason}` : '' }}</a-tag>
            <span class="term-target">{{ s.label }}</span>
            <a-button v-if="s.connected" size="mini" type="text" status="danger" @click="disconnectSession(i)">
              断开
            </a-button>
            <a-button v-else size="mini" type="text" @click="backToForm(i)">
              返回
            </a-button>
            <a-tooltip content="复制会话（使用相同凭据/参数新开一个 tab）">
              <a-button size="mini" type="text" :disabled="!canDuplicate(s)" @click="duplicateSession(i)">
                复制
              </a-button>
            </a-tooltip>
          </a-space>
        </div>
        <div
          :ref="(el) => setTermRef(i, el)"
          class="term-container"
          @click="focusSessionTerm(i)"
        />
      </div>
    </div>

    <!-- 自定义右键菜单：Teleport 到 body 避免被父容器裁剪，位置跟随鼠标 -->
    <Teleport to="body">
      <div
        v-if="ctxMenu.visible"
        class="ssh-ctx-menu"
        :style="{ top: ctxMenu.y + 'px', left: ctxMenu.x + 'px' }"
        @click.stop
      >
        <div
          class="ssh-ctx-item"
          :class="{ disabled: !canDuplicate(sessions[ctxMenu.idx]) }"
          @click="onCtxSelect('duplicate')"
        >复制会话</div>
        <div class="ssh-ctx-item" @click="onCtxSelect('close')">关闭</div>
      </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, markRaw, onMounted, onUnmounted, nextTick } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconPlus, IconClose } from '@arco-design/web-vue/es/icon'
import { Terminal } from 'xterm'
import { FitAddon } from 'xterm-addon-fit'
import 'xterm/css/xterm.css'
import { sshCredentialApi, type SshCredential } from '../../api/ssh'

const WS_BASE = `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}`

// ── 凭据列表 ─────────────────────────────────────────────────────────────────
const credentials = ref<SshCredential[]>([])
const privateCredentials = computed(() => credentials.value.filter((c) => c.visibility !== 'SHARED'))
const sharedCredentials = computed(() => credentials.value.filter((c) => c.visibility === 'SHARED'))

async function loadCredentials() {
  try {
    credentials.value = await sshCredentialApi.list()
  } catch {
    // 静默失败，用户可以手动输入
  }
}

// ── 会话 ──────────────────────────────────────────────────────────────────────
interface SessionForm {
  host: string
  port: number
  username: string
  authType: 'PASSWORD' | 'PRIVATE_KEY'
  secret: string
  passphrase: string
}

interface SshSessionState {
  id: number
  label: string
  connected: boolean
  connecting: boolean
  /**
   * 曾连接成功、当前已断开的状态。用于"保留终端页签、显示断开原因"的 UX：
   * 被动断开（后端推 DISCONNECTED、WS 异常关闭）时将其置 true，避免 UI 瞬切回表单，
   * 用户只会在主动点"返回"按钮时清除这个标志。
   */
  disconnected: boolean
  /** 断开原因（来自后端的 reason 或 'ws_closed'），展示在页签徽章里 */
  disconnectReason: string
  selectedCredentialId: number | null
  form: SessionForm
  ws: WebSocket | null
  term: Terminal | null
  fitAddon: FitAddon | null
  resizeObserver: ResizeObserver | null
  termRef: HTMLElement | null
}

let sessionCounter = 0
const sessions = ref<SshSessionState[]>([])
const activeIdx = ref(0)

function newSession(): SshSessionState {
  return {
    id: ++sessionCounter,
    label: `会话 ${sessionCounter}`,
    connected: false,
    connecting: false,
    disconnected: false,
    disconnectReason: '',
    selectedCredentialId: null,
    form: { host: '', port: 22, username: '', authType: 'PASSWORD', secret: '', passphrase: '' },
    // markRaw：Terminal、WebSocket、FitAddon、ResizeObserver 均不应被 Vue 深度响应代理
    ws: null,
    term: null,
    fitAddon: null,
    resizeObserver: null,
    termRef: null,
  }
}

function addSession() {
  sessions.value.push(newSession())
  activeIdx.value = sessions.value.length - 1
}

/**
 * 判断一个会话是否具备"复制并直接连接"的能力：
 * - 凭据模式：有已选中的凭据 id 即可，后端会按 id 查库拿真实 host/auth/secret。
 * - 手动模式：需要原始表单里有完整 host/username/secret；secret 缺失时不允许复制
 *   （例如刷新页面后 form 已重置，只剩终端显示区）。
 */
function canDuplicate(s: SshSessionState): boolean {
  if (s.selectedCredentialId) return true
  return !!(s.form.host && s.form.username && s.form.secret)
}

/**
 * 基于现有会话的连接参数新开一个会话页签并立即发起连接，
 * 免去"再次填凭据/账号密码"的步骤。
 * 参数拷贝策略：
 *   - selectedCredentialId 直接复用（后端按 id 解析）
 *   - form 做浅拷贝（都是原始类型字段）
 */
async function duplicateSession(i: number) {
  const src = sessions.value[i]
  if (!src || !canDuplicate(src)) {
    Message.warning('当前会话缺少可用的连接参数，无法复制')
    return
  }
  const copy = newSession()
  copy.selectedCredentialId = src.selectedCredentialId
  copy.form = { ...src.form }
  copy.label = src.label
  sessions.value.push(copy)
  const newIdx = sessions.value.length - 1
  activeIdx.value = newIdx
  await nextTick()
  connectSession(newIdx)
}

/**
 * 右键菜单选项分发：duplicate 走复制，close 走关闭。
 */
// ── 右键菜单（位置跟随鼠标，Teleport 到 body）────────────────────────────
const ctxMenu = reactive({ visible: false, x: 0, y: 0, idx: 0 })

function openCtxMenu(e: MouseEvent, i: number) {
  ctxMenu.idx = i
  // 先让菜单渲染到 DOM，再用 nextTick 纠正可能超出视口的坐标
  ctxMenu.x = e.clientX
  ctxMenu.y = e.clientY
  ctxMenu.visible = true
  nextTick(() => {
    const menuEl = document.querySelector<HTMLElement>('.ssh-ctx-menu')
    if (!menuEl) return
    const { innerWidth: vw, innerHeight: vh } = window
    const rect = menuEl.getBoundingClientRect()
    if (ctxMenu.x + rect.width > vw) ctxMenu.x = Math.max(0, vw - rect.width - 4)
    if (ctxMenu.y + rect.height > vh) ctxMenu.y = Math.max(0, vh - rect.height - 4)
  })
}

function closeCtxMenu() {
  ctxMenu.visible = false
}

function onCtxSelect(action: string) {
  const i = ctxMenu.idx
  const s = sessions.value[i]
  closeCtxMenu()
  if (action === 'duplicate') {
    if (!s || !canDuplicate(s)) return
    duplicateSession(i)
  } else if (action === 'close') {
    closeSession(i)
  }
}

function onDocClickForCtx() {
  if (ctxMenu.visible) closeCtxMenu()
}

function onEscForCtx(e: KeyboardEvent) {
  if (e.key === 'Escape' && ctxMenu.visible) closeCtxMenu()
}

function switchTo(i: number) {
  activeIdx.value = i
  nextTick(() => {
    const s = sessions.value[i]
    if (s?.connected && s.fitAddon) {
      s.fitAddon.fit()
      focusSessionTerm(i)
    }
  })
}

function closeSession(i: number) {
  const s = sessions.value[i]
  destroySession(s)
  sessions.value.splice(i, 1)
  if (sessions.value.length === 0) {
    addSession()
    activeIdx.value = 0
  } else {
    activeIdx.value = Math.min(activeIdx.value, sessions.value.length - 1)
  }
}

// ── 凭据选择 ──────────────────────────────────────────────────────────────────
function onCredentialChange(i: number, credId: number | null) {
  const s = sessions.value[i]
  if (!credId) {
    s.form.host = ''
    s.form.port = 22
    s.form.username = ''
    return
  }
  const cred = credentials.value.find((c) => c.id === credId)
  if (cred) {
    s.form.host = cred.host
    s.form.port = cred.port
    s.form.username = cred.username
    s.form.authType = cred.authType as 'PASSWORD' | 'PRIVATE_KEY'
    s.form.secret = ''
    s.form.passphrase = ''
  }
}

// ── 终端 ref ──────────────────────────────────────────────────────────────────
function setTermRef(i: number, el: unknown) {
  if (sessions.value[i]) {
    sessions.value[i].termRef = el as HTMLElement | null
  }
}

// ── 连接 ──────────────────────────────────────────────────────────────────────
async function connectSession(i: number) {
  const s = sessions.value[i]
  const credId = s.selectedCredentialId

  if (!credId) {
    if (!s.form.host.trim() || !s.form.username.trim()) {
      Message.warning('请填写主机地址和用户名')
      return
    }
    if (!s.form.secret.trim()) {
      Message.warning(s.form.authType === 'PASSWORD' ? '请填写密码' : '请填写 SSH 私钥')
      return
    }
  }

  s.connecting = true

  const wsUrl = credId ? `${WS_BASE}/ws/ssh?credentialId=${credId}` : `${WS_BASE}/ws/ssh`
  // markRaw 阻止 Vue 对 WebSocket 实例进行深度响应代理
  const ws = markRaw(new WebSocket(wsUrl))
  s.ws = ws

  ws.onopen = () => {
    if (!credId) {
      const payload = JSON.stringify({
        host: s.form.host.trim(),
        port: s.form.port,
        username: s.form.username.trim(),
        authType: s.form.authType,
        secret: s.form.secret,
        passphrase: s.form.passphrase || undefined,
      })
      ws.send(`CONNECT:${payload}`)
    }
  }

  ws.onmessage = (evt) => {
    const text: string = evt.data
    if (text.startsWith('[SYSTEM] ')) {
      const body = text.slice('[SYSTEM] '.length)
      if (body.startsWith('CONNECTED:')) {
        // 后端协议：[SYSTEM] CONNECTED:user@host
        markConnected(i)
      } else if (body === 'DISCONNECTED' || body.startsWith('DISCONNECTED:')) {
        // 协议：[SYSTEM] DISCONNECTED[:<reason>]，reason 取值示例 eof / io_error / ws_closed
        const reason = body.includes(':') ? body.slice(body.indexOf(':') + 1) : ''
        markDisconnected(i, reason)
      } else {
        s.connecting = false
        Message.error(body)
        ws.close()
      }
      return
    }
    if (s.term) s.term.write(text)
  }

  ws.onerror = () => {
    s.connecting = false
    Message.error('WebSocket 连接异常')
  }

  ws.onclose = () => {
    s.connecting = false
    if (s.connected) {
      markDisconnected(i, 'ws_closed')
    }
  }
}

function markDisconnected(i: number, reason: string) {
  const s = sessions.value[i]
  if (!s || s.disconnected) return
  s.connected = false
  s.disconnected = true
  s.disconnectReason = reason || ''
  const hint = reason ? `[SSH 会话已断开：${reason}]` : '[SSH 会话已断开]'
  if (s.term) s.term.write(`\r\n\x1b[33m${hint}\x1b[0m\r\n\x1b[90m（点击右上角"返回"重新配置连接，或关闭页签）\x1b[0m\r\n`)
}

async function markConnected(i: number) {
  const s = sessions.value[i]
  s.connecting = false
  s.connected = true
  const cred = s.selectedCredentialId ? credentials.value.find((c) => c.id === s.selectedCredentialId) : null
  if (cred) {
    s.label = `${cred.username}@${cred.host}`
  } else if (s.form.host) {
    s.label = `${s.form.username}@${s.form.host}`
  }
  await nextTick()
  initTerminal(i)
}

function initTerminal(i: number) {
  const s = sessions.value[i]
  if (!s.termRef) return

  if (s.term) {
    s.term.dispose()
    s.term = null
    s.fitAddon = null
  }

  // markRaw：xterm Terminal 内部状态极复杂，不能被 Vue proxy 包装
  const term = markRaw(new Terminal({
    cursorBlink: true,
    cursorStyle: 'bar',
    cursorInactiveStyle: 'bar',
    fontSize: 14,
    fontFamily: "'Cascadia Code', 'Fira Code', 'JetBrains Mono', Consolas, monospace",
    theme: {
      background: '#1a1a1f',
      foreground: '#e0e0e0',
      cursor: '#58a6ff',
    },
    scrollback: 5000,
  }))
  const fitAddon = markRaw(new FitAddon())
  term.loadAddon(fitAddon)
  term.open(s.termRef)

  s.term = term
  s.fitAddon = fitAddon

  requestAnimationFrame(() => {
    fitAddon.fit()
    focusSessionTerm(i)
    if (s.ws) s.ws.send(`RESIZE:${term.cols}:${term.rows}`)
  })

  term.onData((data) => {
    if (s.ws && s.ws.readyState === WebSocket.OPEN) {
      s.ws.send(data)
    }
  })

  const ro = markRaw(new ResizeObserver(() => {
    fitAddon.fit()
    if (s.ws && s.ws.readyState === WebSocket.OPEN) {
      s.ws.send(`RESIZE:${term.cols}:${term.rows}`)
    }
  }))
  ro.observe(s.termRef)
  s.resizeObserver = ro
}

function focusSessionTerm(i: number) {
  const s = sessions.value[i]
  if (!s?.termRef) return
  const ta = s.termRef.querySelector<HTMLTextAreaElement>('.xterm-helper-textarea')
  if (ta) ta.focus({ preventScroll: true })
  else s.term?.focus()
}

function disconnectSession(i: number) {
  const s = sessions.value[i]
  if (s.ws) {
    s.ws.onclose = null
    s.ws.close()
    s.ws = null
  }
  s.connected = false
  s.disconnected = true
  s.disconnectReason = 'user_closed'
  if (s.term) s.term.write('\r\n\x1b[33m[已主动断开]\x1b[0m\r\n')
}

/**
 * 从"已断开"状态返回到连接表单，准备重新配置/重连。
 * 会销毁当前终端和 WS，让 v-if/v-show 切回到表单视图。
 */
function backToForm(i: number) {
  const s = sessions.value[i]
  if (s.ws) { try { s.ws.onclose = null; s.ws.close() } catch { /* ignore */ } }
  if (s.resizeObserver) { s.resizeObserver.disconnect(); s.resizeObserver = null }
  if (s.term) { s.term.dispose(); s.term = null; s.fitAddon = null }
  s.ws = null
  s.connected = false
  s.disconnected = false
  s.disconnectReason = ''
  s.label = `会话 ${s.id}`
}

function destroySession(s: SshSessionState) {
  if (s.ws) { try { s.ws.onclose = null; s.ws.close() } catch { /* ignore */ } }
  if (s.resizeObserver) s.resizeObserver.disconnect()
  if (s.term) s.term.dispose()
}

onMounted(() => {
  loadCredentials()
  addSession()
  // click 关闭菜单；contextmenu 再次触发时 openCtxMenu 会直接改位置/idx 刷新菜单
  document.addEventListener('click', onDocClickForCtx)
  document.addEventListener('keydown', onEscForCtx)
})

onUnmounted(() => {
  sessions.value.forEach(destroySession)
  document.removeEventListener('click', onDocClickForCtx)
  document.removeEventListener('keydown', onEscForCtx)
})
</script>

<style scoped>
.ssh-tool-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: var(--ai-content-bg, #fff);
}

/* ── 会话 Tab 栏 ── */
.session-bar {
  display: flex;
  align-items: center;
  padding: 0 12px;
  height: 38px;
  background: var(--ai-frame-bg, #f4f5f9);
  border-bottom: 1px solid var(--ai-frame-border, #e5e6eb);
  flex-shrink: 0;
  gap: 4px;
}
.session-tab {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 0 10px 0 12px;
  height: 28px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 12px;
  color: var(--color-text-3);
  background: transparent;
  transition: background 0.15s;
}
.session-tab:hover { background: rgba(0, 0, 0, 0.06); }
.session-tab.active {
  background: var(--ai-content-bg, #fff);
  color: var(--color-text-1);
  font-weight: 500;
}
.session-tab-label { max-width: 140px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.session-tab-close { opacity: 0; transition: opacity 0.15s; }
.session-tab:hover .session-tab-close { opacity: 1; }
.session-add-btn { color: var(--color-text-3); }

/* ── 会话内容区 ── */
.session-pane {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

/* ── 连接表单 ── */
.connect-form {
  flex: 1;
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 40px 20px;
  overflow-y: auto;
}
.connect-form-inner {
  width: 100%;
  max-width: 480px;
}
.connect-form-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--color-text-1);
  margin-bottom: 20px;
}

/* ── 终端区域 ── */
.term-wrap {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.term-toolbar {
  padding: 6px 12px;
  background: var(--ai-frame-bg, #f4f5f9);
  border-bottom: 1px solid var(--ai-frame-border, #e5e6eb);
  flex-shrink: 0;
}
.term-target {
  font-size: 12px;
  color: var(--color-text-2);
}
.term-container {
  flex: 1;
  background: #1a1a1f;
  overflow: hidden;
  padding: 4px;
}

/* ── 光标强制 blink ── */
.term-container :deep(.xterm-cursor-blink) {
  animation: ssh-cursor-blink 1s step-start 0s infinite !important;
  animation-play-state: running !important;
}
@keyframes ssh-cursor-blink { 50% { opacity: 0; } }

/* ── 滚动条 ── */
.term-container :deep(.xterm) { height: 100%; }
.term-container :deep(.xterm-viewport) { height: 100% !important; }
.term-container :deep(.xterm-viewport)::-webkit-scrollbar { width: 5px; }
.term-container :deep(.xterm-viewport)::-webkit-scrollbar-track { background: transparent; }
.term-container :deep(.xterm-viewport)::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.22);
  border-radius: 3px;
}
.term-container :deep(.xterm-viewport)::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.4);
}
</style>

<!-- 右键菜单使用 Teleport 到 body，需要非 scoped 样式才能命中 -->
<style>
.ssh-ctx-menu {
  position: fixed;
  z-index: 3000;
  min-width: 140px;
  padding: 4px 0;
  background: var(--color-bg-5, #fff);
  border: 1px solid var(--color-border-2, #e5e6eb);
  border-radius: 6px;
  box-shadow: 0 6px 20px rgba(0, 0, 0, 0.12);
  font-size: 13px;
  user-select: none;
}
.ssh-ctx-item {
  padding: 6px 14px;
  color: var(--color-text-1, #1d2129);
  cursor: pointer;
  white-space: nowrap;
}
.ssh-ctx-item:hover:not(.disabled) {
  background: var(--color-fill-2, #f2f3f5);
}
.ssh-ctx-item.disabled {
  color: var(--color-text-4, #c9cdd4);
  cursor: not-allowed;
}
</style>
