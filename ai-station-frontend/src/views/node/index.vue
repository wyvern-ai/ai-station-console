<template>
  <div class="cluster-page">
    <page-header title="集群管理">
      <template #actions>
        <a-button :loading="currentLoading" @click="refreshCurrent">
          <template #icon><icon-refresh /></template>
          刷新
        </a-button>
      </template>
    </page-header>

    <a-tabs v-model:active-key="activeTab" @change="handleTabChange">

      <!-- ── 节点 ── -->
      <a-tab-pane key="nodes" title="节点">
        <a-table :columns="nodeColumns" :data="nodes" :loading="nodeLoading" :pagination="false" row-key="name">
          <template #status="{ record }">
            <a-badge :status="record.status === 'Ready' ? 'success' : 'danger'" :text="record.status as string" />
          </template>
          <template #capacity="{ record }">
            <span>CPU: {{ formatCpu(record.capacity?.cpu) }} / 内存: {{ formatMemory(record.capacity?.memory) }}</span>
          </template>
          <template #nodeTime="{ record }">{{ formatTime(record.creationTime) }}</template>
          <template #usage="{ record }">
            <span v-if="record.cpuUsage">
              CPU: {{ formatCpu(record.cpuUsage) }}
              <a-tag v-if="cpuPct(record) !== null" size="small" :color="usageColor(cpuPct(record)!)">{{ cpuPct(record) }}%</a-tag>
              &nbsp;/ 内存: {{ formatMemory(record.memoryUsage) }}
              <a-tag v-if="memPct(record) !== null" size="small" :color="usageColor(memPct(record)!)">{{ memPct(record) }}%</a-tag>
            </span>
            <span v-else class="text-gray">暂无数据</span>
          </template>
          <template #nodeActions="{ record }">
            <a-tooltip content="SSH 终端">
              <a-button size="small" type="text" @click="openNodeSsh(record)">
                <template #icon>
                  <svg viewBox="0 0 16 16" fill="none" xmlns="http://www.w3.org/2000/svg" style="width:14px;height:14px;display:block">
                    <rect x="1.5" y="2.5" width="13" height="11" rx="1.5" stroke="currentColor" stroke-width="1.3"/>
                    <path d="M4 6.5 L7 9 L4 11.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/>
                    <line x1="9" y1="11.5" x2="12.5" y2="11.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round"/>
                  </svg>
                </template>
              </a-button>
            </a-tooltip>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── 命名空间 ── -->
      <a-tab-pane key="namespaces" title="命名空间">
        <div class="toolbar">
          <a-button type="primary" @click="openCreateNsModal">
            <template #icon><icon-plus /></template>新建命名空间
          </a-button>
        </div>
        <a-table :columns="nsColumns" :data="namespaces" :loading="nsLoading" :pagination="false" row-key="name">
          <template #phase="{ record }">
            <a-badge :status="record.phase === 'Active' ? 'success' : 'warning'" :text="record.phase" />
          </template>
          <template #labels="{ record }">
            <a-space wrap>
              <a-tag v-for="(val, key) in record.labels" :key="key" size="small" color="arcoblue">{{ key }}={{ val }}</a-tag>
              <span v-if="!record.labels || !Object.keys(record.labels).length" class="text-gray">—</span>
            </a-space>
          </template>
          <template #nsTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-link @click="openEditNsModal(record)">编辑标签</a-link>
              <a-popconfirm
                v-if="!reservedNs.includes(record.name)"
                :content="`确认删除命名空间 ${record.name}？其下所有资源将被一并删除。`"
                type="warning" ok-text="确认删除" :ok-button-props="{ status: 'danger' }"
                @ok="handleDeleteNs(record.name)"
              >
                <a-link status="danger">删除</a-link>
              </a-popconfirm>
              <span v-else class="text-gray" style="font-size:12px">系统保留</span>
            </a-space>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── 工作负载（分组） ── -->
      <a-tab-pane key="workloads" title="工作负载">
        <workloads-pane ref="workloadsPaneRef" :namespace-names="namespaceNames" />
      </a-tab-pane>

      <!-- ── 网络（分组） ── -->
      <a-tab-pane key="network" title="网络">
        <network-pane ref="networkPaneRef" :namespace-names="namespaceNames" />
      </a-tab-pane>

      <!-- ── 存储（分组） ── -->
      <a-tab-pane key="storage" title="存储">
        <storage-pane ref="storagePaneRef" :namespace-names="namespaceNames" />
      </a-tab-pane>

      <!-- ── 配置（分组） ── -->
      <a-tab-pane key="config" title="配置">
        <config-pane ref="configPaneRef" :namespace-names="namespaceNames" />
      </a-tab-pane>

      <!-- ── 事件 ── -->
      <a-tab-pane key="events" title="事件">
        <div class="toolbar">
          <a-select v-model="evtNamespace" placeholder="命名空间" allow-clear style="width:180px" @change="loadEvents">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-select v-model="evtType" placeholder="类型（全部）" allow-clear style="width:140px" @change="loadEvents">
            <a-option value="Warning">Warning</a-option>
            <a-option value="Normal">Normal</a-option>
          </a-select>
          <a-input-search v-model="evtSearch" placeholder="关键词搜索..." allow-clear style="width:220px" />
        </div>
        <a-table :columns="evtColumns" :data="filteredEvents" :loading="evtLoading" :pagination="{ pageSize: 30, showTotal: true }" row-key="objectName">
          <template #evtNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #type="{ record }">
            <a-tag :color="record.type === 'Warning' ? 'orange' : 'green'" size="small">{{ record.type }}</a-tag>
          </template>
          <template #evtReason="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.reason" :mini="true"><span class="copy-text">{{ record.reason }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.reason)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #object="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="`${record.objectKind}/${record.objectName}`" :mini="true">
                <span class="copy-text">{{ record.objectKind }}/{{ record.objectName }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(`${record.objectKind}/${record.objectName}`)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #evtMessage="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.message" :mini="true">
                <span class="copy-text">{{ record.message }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.message)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #evtTime="{ record }">{{ formatTime(record.lastTime) }}</template>
        </a-table>
      </a-tab-pane>

    </a-tabs>

    <!-- ── 节点 SSH 抽屉（多会话） ── -->
    <a-drawer
      v-model:visible="sshDrawerVisible"
      :title="`SSH — ${sshDrawerNodeName}`"
      :width="860"
      :footer="false"
      unmount-on-close
      @close="onSshDrawerClose"
    >
      <div class="node-ssh-drawer">
        <!-- 会话 Tab 栏 -->
        <div class="ssh-session-bar">
          <div
            v-for="(s, i) in sshSessions"
            :key="s.id"
            class="ssh-session-tab"
            :class="{ active: i === sshActiveIdx }"
            @click="sshSwitchTo(i)"
            @contextmenu.prevent="sshOpenCtxMenu($event, i)"
          >
            <span class="ssh-tab-label">{{ s.label }}</span>
            <a-button class="ssh-tab-close" size="mini" type="text" @click.stop="sshCloseSession(i)">
              <template #icon><icon-close /></template>
            </a-button>
          </div>
          <a-button type="text" size="small" class="ssh-add-btn" @click="sshAddSession()">
            <template #icon><icon-plus /></template>
          </a-button>
        </div>

        <!-- 各会话内容 -->
        <div
          v-for="(s, i) in sshSessions"
          :key="s.id"
          v-show="i === sshActiveIdx"
          class="ssh-session-pane"
        >
          <!-- 未连接且未断开过：显示连接表单；已断开的保留在终端页展示原因 -->
          <div v-if="!s.connected && !s.disconnected" class="ssh-connect-form">
            <a-form layout="vertical">
              <a-form-item label="选择凭据">
                <a-select
                  v-model="s.selectedCredentialId"
                  allow-clear
                  placeholder="选择已保存凭据，或手动填写下方参数"
                  style="width: 100%"
                  @change="(v: number | null) => sshOnCredChange(i, v)"
                >
                  <a-optgroup v-if="sshPrivateCreds.length" label="我的凭据（私有）">
                    <a-option v-for="c in sshPrivateCreds" :key="c.id" :value="c.id">
                      {{ c.name }} — {{ c.username }}@{{ c.host }}:{{ c.port }}
                    </a-option>
                  </a-optgroup>
                  <a-optgroup v-if="sshSharedCreds.length" label="共享凭据">
                    <a-option v-for="c in sshSharedCreds" :key="c.id" :value="c.id">
                      {{ c.name }} — {{ c.username }}@{{ c.host }}:{{ c.port }}
                    </a-option>
                  </a-optgroup>
                </a-select>
              </a-form-item>
              <a-divider style="margin:8px 0">或手动填写</a-divider>
              <a-row :gutter="8">
                <a-col :span="16">
                  <a-form-item label="主机地址">
                    <a-input v-model="s.form.host" placeholder="IP 或域名" />
                  </a-form-item>
                </a-col>
                <a-col :span="8">
                  <a-form-item label="端口">
                    <a-input-number v-model="s.form.port" :min="1" :max="65535" style="width:100%" />
                  </a-form-item>
                </a-col>
              </a-row>
              <a-form-item label="用户名">
                <a-input v-model="s.form.username" placeholder="如 root、ubuntu" />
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
                  <a-textarea v-model="s.form.secret" :auto-size="{ minRows: 4, maxRows: 8 }" placeholder="-----BEGIN ... PRIVATE KEY-----" />
                </a-form-item>
                <a-form-item label="私钥口令（可选）">
                  <a-input-password v-model="s.form.passphrase" placeholder="加密私钥时填写" allow-clear />
                </a-form-item>
              </template>
              <a-form-item>
                <a-button type="primary" :loading="s.connecting" @click="sshConnect(i)">连接</a-button>
              </a-form-item>
            </a-form>
          </div>

          <!-- 已连接或已断开均显示终端（断开状态保留终端缓冲区和断开原因） -->
          <div v-show="s.connected || s.disconnected" class="ssh-term-wrap">
            <div class="ssh-term-toolbar" @contextmenu.prevent="sshOpenCtxMenu($event, i)">
              <a-space>
                <a-tag v-if="s.connected" color="green" size="small">● 已连接</a-tag>
                <a-tag v-else color="red" size="small">● 已断开{{ s.disconnectReason ? ` · ${s.disconnectReason}` : '' }}</a-tag>
                <span style="font-size:12px;color:var(--color-text-3)">{{ s.label }}</span>
                <a-button v-if="s.connected" size="mini" type="text" status="danger" @click="sshDisconnect(i)">断开</a-button>
                <a-button v-else size="mini" type="text" @click="sshBackToForm(i)">返回</a-button>
                <a-tooltip content="复制会话（使用相同凭据/参数新开一个 tab）">
                  <a-button size="mini" type="text" :disabled="!sshCanDuplicate(s)" @click="sshDuplicate(i)">复制</a-button>
                </a-tooltip>
              </a-space>
            </div>
            <div
              :ref="(el) => sshSetTermRef(i, el)"
              class="ssh-term-el"
              @click="sshFocusTerm(i)"
            />
          </div>
        </div>
      </div>
    </a-drawer>

    <!-- 新建命名空间弹窗 -->
    <a-modal v-model:visible="createNsVisible" title="新建命名空间" :ok-loading="submitting" @ok="handleCreateNs" @cancel="createNsVisible = false">
      <a-form ref="createNsFormRef" :model="createNsForm" layout="vertical">
        <a-form-item field="name" label="命名空间名称"
          :rules="[{ required: true, message: '请输入名称' }, { match: /^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$/, message: '须为小写字母、数字、连字符，不得以连字符开头或结尾' }]"
          validate-trigger="input"
        >
          <a-input v-model="createNsForm.name" placeholder="例如：platform" allow-clear />
          <template #extra>须符合 RFC 1123 规范</template>
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 编辑标签弹窗 -->
    <a-modal v-model:visible="editNsVisible" :title="`编辑标签 — ${editNsTarget?.name ?? ''}`" :ok-loading="submitting" @ok="handleUpdateLabels" @cancel="editNsVisible = false">
      <div class="label-editor">
        <div v-for="(pair, idx) in labelPairs" :key="idx" class="label-row">
          <a-input v-model="pair.key" placeholder="键" class="label-input" />
          <span class="label-sep">=</span>
          <a-input v-model="pair.value" placeholder="值" class="label-input" />
          <a-button type="text" status="danger" size="small" @click="labelPairs.splice(idx, 1)">
            <template #icon><icon-close /></template>
          </a-button>
        </div>
        <a-button type="dashed" size="small" style="width:100%;margin-top:8px" @click="labelPairs.push({ key:'', value:'' })">
          <template #icon><icon-plus /></template>添加标签
        </a-button>
      </div>
    </a-modal>

    <!-- SSH 自定义右键菜单：Teleport 到 body 避免被抽屉/表格容器裁剪 -->
    <Teleport to="body">
      <div
        v-if="sshCtxMenu.visible"
        class="ssh-ctx-menu"
        :style="{ top: sshCtxMenu.y + 'px', left: sshCtxMenu.x + 'px' }"
        @click.stop
      >
        <div
          class="ssh-ctx-item"
          :class="{ disabled: !sshCanDuplicate(sshSessions[sshCtxMenu.idx]) }"
          @click="sshOnCtxSelect('duplicate')"
        >复制会话</div>
        <div class="ssh-ctx-item" @click="sshOnCtxSelect('close')">关闭</div>
      </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, markRaw, onMounted, onUnmounted, nextTick } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconRefresh, IconPlus, IconClose, IconCopy } from '@arco-design/web-vue/es/icon'
import { Terminal } from 'xterm'
import { FitAddon } from 'xterm-addon-fit'
import 'xterm/css/xterm.css'
import { monitorApi, namespaceApi, type NodeInfo, type NamespaceInfo } from '../../api/monitor'
import { clusterApi, type ClusterEvent } from '../../api/cluster'
import { parseCpuCores, parseMemoryBytes, calcPercent, formatCpu, formatMemory, usageColor, formatTime } from '../../utils/k8sFormat'
import { sshCredentialApi, type SshCredential } from '../../api/ssh'
import PageHeader from '../../components/common/PageHeader.vue'
import WorkloadsPane from './WorkloadsPane.vue'
import NetworkPane from './NetworkPane.vue'
import StoragePane from './StoragePane.vue'
import ConfigPane from './ConfigPane.vue'

// ── 子组件 refs ──
const workloadsPaneRef = ref<InstanceType<typeof WorkloadsPane> | null>(null)
const networkPaneRef = ref<InstanceType<typeof NetworkPane> | null>(null)
const storagePaneRef = ref<InstanceType<typeof StoragePane> | null>(null)
const configPaneRef = ref<InstanceType<typeof ConfigPane> | null>(null)

// ── 共用 ──
const activeTab = ref('nodes')
const submitting = ref(false)
const reservedNs = ['default', 'kube-system', 'kube-public', 'kube-node-lease']

const currentLoading = computed(() => {
  const map: Record<string, boolean> = {
    nodes: nodeLoading.value,
    namespaces: nsLoading.value,
    events: evtLoading.value,
  }
  return map[activeTab.value] ?? false
})

const namespaceNames = computed(() =>
  namespaces.value.map(n => n.name).filter(n => !n.startsWith('kube-'))
)

function handleTabChange(key: string | number) {
  const k = key as string
  if (k === 'nodes' && !nodes.value.length) loadNodes()
  if (k === 'namespaces' && !namespaces.value.length) loadNamespaces()
  if (k === 'events' && !events.value.length) loadEvents()
}

function refreshCurrent() {
  const map: Record<string, () => void> = {
    nodes: loadNodes,
    namespaces: loadNamespaces,
    events: loadEvents,
    workloads: () => workloadsPaneRef.value?.refresh(),
    network: () => networkPaneRef.value?.refresh(),
    storage: () => storagePaneRef.value?.refresh(),
    config: () => configPaneRef.value?.refresh(),
  }
  map[activeTab.value]?.()
}

// ── 节点 ──
const nodeLoading = ref(false)
const nodes = ref<NodeInfo[]>([])
const nodeColumns = [
  { title: '节点名称', dataIndex: 'name' },
  { title: '状态', slotName: 'status', width: 110 },
  { title: '资源容量', slotName: 'capacity' },
  { title: '实时使用', slotName: 'usage' },
  { title: '创建时间', slotName: 'nodeTime', width: 180 },
  { title: '操作', slotName: 'nodeActions', width: 80 },
]
function cpuPct(r: NodeInfo) { return calcPercent(parseCpuCores(r.cpuUsage), parseCpuCores(r.capacity?.cpu)) }
function memPct(r: NodeInfo) { return calcPercent(parseMemoryBytes(r.memoryUsage), parseMemoryBytes(r.capacity?.memory)) }
async function loadNodes() {
  nodeLoading.value = true
  try { nodes.value = await monitorApi.listNodes() }
  catch (e: unknown) { Message.error('加载节点失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { nodeLoading.value = false }
}

// ── 命名空间 ──
const nsLoading = ref(false)
const namespaces = ref<NamespaceInfo[]>([])
const nsColumns = [
  { title: '名称', dataIndex: 'name', width: 200 },
  { title: '状态', slotName: 'phase', width: 100 },
  { title: '标签', slotName: 'labels' },
  { title: '创建时间', slotName: 'nsTime', width: 180 },
  { title: '操作', slotName: 'action', width: 160 },
]
async function loadNamespaces() {
  nsLoading.value = true
  try { namespaces.value = await namespaceApi.list() as NamespaceInfo[] }
  catch (e: unknown) { Message.error('加载命名空间失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { nsLoading.value = false }
}

const createNsVisible = ref(false)
const createNsFormRef = ref()
const createNsForm = reactive({ name: '' })
function openCreateNsModal() { createNsForm.name = ''; createNsVisible.value = true }
async function handleCreateNs() {
  try { await createNsFormRef.value?.validate() } catch { return }
  submitting.value = true
  try {
    await namespaceApi.create(createNsForm.name.trim())
    Message.success(`命名空间 ${createNsForm.name} 创建成功`)
    createNsVisible.value = false
    loadNamespaces()
  } catch (e: unknown) { Message.error(e instanceof Error ? e.message : '创建失败') }
  finally { submitting.value = false }
}

const editNsVisible = ref(false)
const editNsTarget = ref<NamespaceInfo | null>(null)
const labelPairs = ref<{ key: string; value: string }[]>([])
function openEditNsModal(record: NamespaceInfo) {
  editNsTarget.value = record
  labelPairs.value = Object.entries(record.labels ?? {}).map(([key, value]) => ({ key, value }))
  editNsVisible.value = true
}
async function handleUpdateLabels() {
  if (!editNsTarget.value) return
  const labels: Record<string, string> = {}
  labelPairs.value.forEach(p => { if (p.key.trim()) labels[p.key.trim()] = p.value.trim() })
  submitting.value = true
  try {
    await namespaceApi.updateLabels(editNsTarget.value.name, labels)
    Message.success('标签已更新')
    editNsVisible.value = false
    loadNamespaces()
  } catch (e: unknown) { Message.error(e instanceof Error ? e.message : '更新失败') }
  finally { submitting.value = false }
}
async function handleDeleteNs(name: string) {
  try {
    await namespaceApi.remove(name)
    Message.success(`命名空间 ${name} 已删除`)
    loadNamespaces()
  } catch (e: unknown) { Message.error(e instanceof Error ? e.message : '删除失败') }
}

// ── 事件 ──
const evtLoading = ref(false)
const evtNamespace = ref('')
const evtType = ref('')
const evtSearch = ref('')
const events = ref<ClusterEvent[]>([])
const filteredEvents = computed(() => {
  const kw = evtSearch.value.trim().toLowerCase()
  return kw ? events.value.filter(r =>
    r.reason.toLowerCase().includes(kw) || r.message.toLowerCase().includes(kw) || r.objectName.toLowerCase().includes(kw)
  ) : events.value
})
const evtColumns = [
  { title: '命名空间', slotName: 'evtNs', width: 150 },
  { title: '类型', slotName: 'type', width: 100 },
  { title: '原因', slotName: 'evtReason', width: 160 },
  { title: '关联对象', slotName: 'object', width: 220 },
  { title: '次数', dataIndex: 'count', width: 60 },
  { title: '内容', slotName: 'evtMessage' },
  { title: '最后发生', slotName: 'evtTime', width: 180 },
]
async function copyText(text: string) {
  try { await navigator.clipboard.writeText(text); Message.success('已复制') }
  catch { Message.error('复制失败') }
}
async function loadEvents() {
  evtLoading.value = true
  try {
    events.value = await clusterApi.listEvents(
      evtNamespace.value || undefined,
      evtType.value || undefined
    ) as ClusterEvent[]
  }
  catch (e: unknown) { Message.error('加载事件失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { evtLoading.value = false }
}

// ── 节点 SSH 多会话抽屉 ────────────────────────────────────────────────────

const WS_BASE = `${location.protocol === 'https:' ? 'wss' : 'ws'}://${location.host}`
const sshDrawerVisible = ref(false)
const sshDrawerNodeName = ref('')

const sshCredentials = ref<SshCredential[]>([])
const sshPrivateCreds = computed(() => sshCredentials.value.filter((c) => c.visibility !== 'SHARED'))
const sshSharedCreds = computed(() => sshCredentials.value.filter((c) => c.visibility === 'SHARED'))

interface SshForm {
  host: string
  port: number
  username: string
  authType: 'PASSWORD' | 'PRIVATE_KEY'
  secret: string
  passphrase: string
}
interface SshSessionNode {
  id: number
  label: string
  connected: boolean
  connecting: boolean
  /**
   * 曾连接成功、当前已断开的状态。被动断开（后端推 DISCONNECTED / WS 异常关闭）
   * 时置 true，用于把终端页保留在视图里展示断开原因，避免 UI 瞬切回表单。
   */
  disconnected: boolean
  /** 断开原因（reason / ws_closed / user_closed 等），展示在页签徽章里 */
  disconnectReason: string
  selectedCredentialId: number | null
  form: SshForm
  ws: WebSocket | null
  term: Terminal | null
  fitAddon: FitAddon | null
  resizeObserver: ResizeObserver | null
  termRef: HTMLElement | null
}
let sshCounter = 0
const sshSessions = ref<SshSessionNode[]>([])
const sshActiveIdx = ref(0)

function sshNewSession(defaultHost = ''): SshSessionNode {
  return {
    id: ++sshCounter,
    label: `会话 ${sshCounter}`,
    connected: false,
    connecting: false,
    disconnected: false,
    disconnectReason: '',
    selectedCredentialId: null,
    form: { host: defaultHost, port: 22, username: '', authType: 'PASSWORD', secret: '', passphrase: '' },
    ws: null,
    term: null,
    fitAddon: null,
    resizeObserver: null,
    termRef: null,
  }
}

function sshAddSession(host = '') {
  sshSessions.value.push(sshNewSession(host))
  sshActiveIdx.value = sshSessions.value.length - 1
}

/**
 * 判断会话是否可复制：凭据模式看 id；手动模式需要 host/user/secret 齐全。
 */
function sshCanDuplicate(s: SshSessionNode): boolean {
  if (s.selectedCredentialId) return true
  return !!(s.form.host && s.form.username && s.form.secret)
}

/**
 * 复制会话：基于源会话的 credentialId 或 form 参数新开一个 tab 并立即发起连接，
 * 不需要用户重新输账号密码。
 */
async function sshDuplicate(i: number) {
  const src = sshSessions.value[i]
  if (!src || !sshCanDuplicate(src)) {
    Message.warning('当前会话缺少可用的连接参数，无法复制')
    return
  }
  const copy = sshNewSession(src.form.host)
  copy.selectedCredentialId = src.selectedCredentialId
  copy.form = { ...src.form }
  copy.label = src.label
  sshSessions.value.push(copy)
  const newIdx = sshSessions.value.length - 1
  sshActiveIdx.value = newIdx
  await nextTick()
  sshConnect(newIdx)
}

/**
 * 右键菜单选项分发。
 */
// ── SSH 右键菜单（位置跟随鼠标，Teleport 到 body）──────────────────────────
const sshCtxMenu = reactive({ visible: false, x: 0, y: 0, idx: 0 })

function sshOpenCtxMenu(e: MouseEvent, i: number) {
  sshCtxMenu.idx = i
  sshCtxMenu.x = e.clientX
  sshCtxMenu.y = e.clientY
  sshCtxMenu.visible = true
  nextTick(() => {
    const menuEl = document.querySelector<HTMLElement>('.ssh-ctx-menu')
    if (!menuEl) return
    const { innerWidth: vw, innerHeight: vh } = window
    const rect = menuEl.getBoundingClientRect()
    if (sshCtxMenu.x + rect.width > vw) sshCtxMenu.x = Math.max(0, vw - rect.width - 4)
    if (sshCtxMenu.y + rect.height > vh) sshCtxMenu.y = Math.max(0, vh - rect.height - 4)
  })
}

function sshCloseCtxMenu() {
  sshCtxMenu.visible = false
}

function sshOnCtxSelect(action: string) {
  const i = sshCtxMenu.idx
  const s = sshSessions.value[i]
  sshCloseCtxMenu()
  if (action === 'duplicate') {
    if (!s || !sshCanDuplicate(s)) return
    sshDuplicate(i)
  } else if (action === 'close') {
    sshCloseSession(i)
  }
}

function sshOnDocClickForCtx() {
  if (sshCtxMenu.visible) sshCloseCtxMenu()
}

function sshOnEscForCtx(e: KeyboardEvent) {
  if (e.key === 'Escape' && sshCtxMenu.visible) sshCloseCtxMenu()
}

function sshSwitchTo(i: number) {
  sshActiveIdx.value = i
  nextTick(() => {
    const s = sshSessions.value[i]
    if (s?.connected && s.fitAddon) { s.fitAddon.fit(); sshFocusTerm(i) }
  })
}

function sshCloseSession(i: number) {
  sshDestroySession(sshSessions.value[i])
  sshSessions.value.splice(i, 1)
  if (sshSessions.value.length === 0) { sshAddSession(); sshActiveIdx.value = 0 }
  else sshActiveIdx.value = Math.min(sshActiveIdx.value, sshSessions.value.length - 1)
}

function sshDestroySession(s: SshSessionNode) {
  if (s.ws) { try { s.ws.onclose = null; s.ws.close() } catch { /* ignore */ } }
  if (s.resizeObserver) s.resizeObserver.disconnect()
  if (s.term) s.term.dispose()
}

function sshSetTermRef(i: number, el: unknown) {
  if (sshSessions.value[i]) sshSessions.value[i].termRef = el as HTMLElement | null
}

function sshFocusTerm(i: number) {
  const s = sshSessions.value[i]
  if (!s?.termRef) return
  const ta = s.termRef.querySelector<HTMLTextAreaElement>('.xterm-helper-textarea')
  if (ta) ta.focus({ preventScroll: true })
  else s.term?.focus()
}

function sshOnCredChange(i: number, credId: number | null) {
  const s = sshSessions.value[i]
  if (!credId) { s.form.host = sshDrawerNodeName.value; return }
  const cred = sshCredentials.value.find((c) => c.id === credId)
  if (cred) {
    s.form.host = cred.host
    s.form.port = cred.port
    s.form.username = cred.username
    s.form.authType = cred.authType as 'PASSWORD' | 'PRIVATE_KEY'
    s.form.secret = ''
    s.form.passphrase = ''
  }
}

async function sshConnect(i: number) {
  const s = sshSessions.value[i]
  const credId = s.selectedCredentialId

  if (!credId) {
    if (!s.form.host.trim() || !s.form.username.trim()) { Message.warning('请填写主机地址和用户名'); return }
    if (!s.form.secret.trim()) { Message.warning(s.form.authType === 'PASSWORD' ? '请填写密码' : '请填写 SSH 私钥'); return }
  }

  s.connecting = true
  const wsUrl = credId ? `${WS_BASE}/ws/ssh?credentialId=${credId}` : `${WS_BASE}/ws/ssh`
  const ws = markRaw(new WebSocket(wsUrl))
  s.ws = ws

  ws.onopen = () => {
    if (!credId) {
      ws.send(`CONNECT:${JSON.stringify({ host: s.form.host.trim(), port: s.form.port, username: s.form.username.trim(), authType: s.form.authType, secret: s.form.secret, passphrase: s.form.passphrase || undefined })}`)
    }
  }
  ws.onmessage = (evt) => {
    const text: string = evt.data
    if (text.startsWith('[SYSTEM] ')) {
      const body = text.slice('[SYSTEM] '.length)
      if (body.startsWith('CONNECTED:')) {
        sshMarkConnected(i)
      } else if (body === 'DISCONNECTED' || body.startsWith('DISCONNECTED:')) {
        const reason = body.includes(':') ? body.slice(body.indexOf(':') + 1) : ''
        sshMarkDisconnected(i, reason)
      } else {
        s.connecting = false
        Message.error(body)
        ws.close()
      }
      return
    }
    if (s.term) s.term.write(text)
  }
  ws.onerror = () => { s.connecting = false; Message.error('WebSocket 连接异常') }
  ws.onclose = () => {
    s.connecting = false
    if (s.connected) sshMarkDisconnected(i, 'ws_closed')
  }
}

function sshMarkDisconnected(i: number, reason: string) {
  const s = sshSessions.value[i]
  if (!s || s.disconnected) return
  s.connected = false
  s.disconnected = true
  s.disconnectReason = reason || ''
  const hint = reason ? `[SSH 会话已断开：${reason}]` : '[SSH 会话已断开]'
  if (s.term) s.term.write(`\r\n\x1b[33m${hint}\x1b[0m\r\n\x1b[90m（点击右上角"返回"重新配置连接，或关闭页签）\x1b[0m\r\n`)
}

async function sshMarkConnected(i: number) {
  const s = sshSessions.value[i]
  s.connecting = false; s.connected = true
  const cred = s.selectedCredentialId ? sshCredentials.value.find((c) => c.id === s.selectedCredentialId) : null
  s.label = cred ? `${cred.username}@${cred.host}` : s.form.host ? `${s.form.username}@${s.form.host}` : s.label
  await nextTick()
  sshInitTerm(i)
}

function sshInitTerm(i: number) {
  const s = sshSessions.value[i]
  if (!s.termRef) return
  if (s.term) { s.term.dispose(); s.term = null; s.fitAddon = null }
  const term = markRaw(new Terminal({
    cursorBlink: true, cursorStyle: 'bar', cursorInactiveStyle: 'bar',
    fontSize: 14, fontFamily: "'Cascadia Code','Fira Code','JetBrains Mono',Consolas,monospace",
    theme: { background: '#1a1a1f', foreground: '#e0e0e0', cursor: '#58a6ff' },
    scrollback: 5000,
  }))
  const fitAddon = markRaw(new FitAddon())
  term.loadAddon(fitAddon)
  term.open(s.termRef)
  s.term = term; s.fitAddon = fitAddon
  requestAnimationFrame(() => { fitAddon.fit(); sshFocusTerm(i); if (s.ws) s.ws.send(`RESIZE:${term.cols}:${term.rows}`) })
  term.onData((data) => { if (s.ws && s.ws.readyState === WebSocket.OPEN) s.ws.send(data) })
  const ro = markRaw(new ResizeObserver(() => { fitAddon.fit(); if (s.ws && s.ws.readyState === WebSocket.OPEN) s.ws.send(`RESIZE:${term.cols}:${term.rows}`) }))
  ro.observe(s.termRef)
  s.resizeObserver = ro
}

function sshDisconnect(i: number) {
  const s = sshSessions.value[i]
  if (s.ws) { s.ws.onclose = null; s.ws.close(); s.ws = null }
  s.connected = false
  s.disconnected = true
  s.disconnectReason = 'user_closed'
  if (s.term) s.term.write('\r\n\x1b[33m[已主动断开]\x1b[0m\r\n')
}

/**
 * 从"已断开"状态返回到连接表单，销毁当前 WS/Terminal，让 UI 回到表单视图。
 */
function sshBackToForm(i: number) {
  const s = sshSessions.value[i]
  if (s.ws) { try { s.ws.onclose = null; s.ws.close() } catch { /* ignore */ } }
  if (s.resizeObserver) { s.resizeObserver.disconnect(); s.resizeObserver = null }
  if (s.term) { s.term.dispose(); s.term = null; s.fitAddon = null }
  s.ws = null
  s.connected = false
  s.disconnected = false
  s.disconnectReason = ''
  s.label = `会话 ${s.id}`
}

async function openNodeSsh(node: NodeInfo) {
  sshDrawerNodeName.value = node.name
  sshSessions.value.forEach(sshDestroySession)
  sshSessions.value = []
  sshActiveIdx.value = 0

  // 加载凭据，并自动匹配节点名称
  try { sshCredentials.value = await sshCredentialApi.list() } catch { sshCredentials.value = [] }

  const matched = sshCredentials.value.find((c) => c.name === node.name)
  const s = sshNewSession(matched ? matched.host : node.name)
  if (matched) { s.selectedCredentialId = matched.id; s.form.host = matched.host; s.form.port = matched.port; s.form.username = matched.username; s.form.authType = matched.authType as 'PASSWORD' | 'PRIVATE_KEY' }
  sshSessions.value.push(s)
  sshDrawerVisible.value = true
}

function onSshDrawerClose() {
  sshSessions.value.forEach(sshDestroySession)
  sshSessions.value = []
}

onUnmounted(() => {
  sshSessions.value.forEach(sshDestroySession)
  document.removeEventListener('click', sshOnDocClickForCtx)
  document.removeEventListener('keydown', sshOnEscForCtx)
})

onMounted(() => {
  loadNodes()
  loadNamespaces()
  document.addEventListener('click', sshOnDocClickForCtx)
  document.addEventListener('keydown', sshOnEscForCtx)
})
</script>

<style scoped>
.cluster-page { min-height: 100%; }
.text-gray { color: #86909c; }
.copy-cell { display: flex; align-items: center; gap: 2px; min-width: 0; overflow: hidden; }
.copy-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; min-width: 0; cursor: default; }
.copy-btn { flex-shrink: 0; opacity: 0; transition: opacity 0.15s; }
.copy-cell:hover .copy-btn { opacity: 1; }
.toolbar { margin-bottom: 12px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.label-editor { display: flex; flex-direction: column; gap: 8px; }
.label-row { display: flex; align-items: center; gap: 6px; }
.label-input { flex: 1; }
.label-sep { color: #86909c; flex-shrink: 0; }

/* ── 节点 SSH 抽屉 ── */
.node-ssh-drawer { display: flex; flex-direction: column; height: 100%; }

.ssh-session-bar {
  display: flex; align-items: center; padding: 0 12px; height: 38px;
  background: var(--ai-frame-bg, #f4f5f9);
  border-bottom: 1px solid var(--ai-frame-border, #e5e6eb);
  flex-shrink: 0; gap: 4px;
}
.ssh-session-tab {
  display: flex; align-items: center; gap: 4px; padding: 0 10px 0 12px;
  height: 28px; border-radius: 6px; cursor: pointer; font-size: 12px;
  color: var(--color-text-3); background: transparent; transition: background 0.15s;
}
.ssh-session-tab:hover { background: rgba(0, 0, 0, 0.06); }
.ssh-session-tab.active { background: var(--ai-content-bg, #fff); color: var(--color-text-1); font-weight: 500; }
.ssh-tab-label { max-width: 140px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.ssh-tab-close { opacity: 0; transition: opacity 0.15s; }
.ssh-session-tab:hover .ssh-tab-close { opacity: 1; }
.ssh-add-btn { color: var(--color-text-3); }

.ssh-session-pane { flex: 1; overflow: hidden; display: flex; flex-direction: column; }

.ssh-connect-form {
  flex: 1; overflow-y: auto; padding: 24px;
  max-width: 480px; width: 100%;
}

.ssh-term-wrap { flex: 1; display: flex; flex-direction: column; overflow: hidden; }
.ssh-term-toolbar {
  padding: 6px 12px; flex-shrink: 0;
  background: var(--ai-frame-bg, #f4f5f9);
  border-bottom: 1px solid var(--ai-frame-border, #e5e6eb);
}
.ssh-term-el {
  flex: 1; background: #1a1a1f; overflow: hidden; padding: 4px;
}
.ssh-term-el :deep(.xterm) { height: 100%; }
.ssh-term-el :deep(.xterm-viewport) { height: 100% !important; }
.ssh-term-el :deep(.xterm-viewport)::-webkit-scrollbar { width: 5px; }
.ssh-term-el :deep(.xterm-viewport)::-webkit-scrollbar-track { background: transparent; }
.ssh-term-el :deep(.xterm-viewport)::-webkit-scrollbar-thumb { background: rgba(255,255,255,0.22); border-radius: 3px; }
.ssh-term-el :deep(.xterm-viewport)::-webkit-scrollbar-thumb:hover { background: rgba(255,255,255,0.4); }
.ssh-term-el :deep(.xterm-cursor-blink) {
  animation: node-ssh-blink 1s step-start 0s infinite !important;
  animation-play-state: running !important;
}
@keyframes node-ssh-blink { 50% { opacity: 0; } }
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
