<template>
  <div class="detail-page">
    <div class="page-header">
      <a-button type="text" @click="$router.back()">
        <template #icon><icon-left /></template>
        返回
      </a-button>
      <h2>部署详情</h2>
      <a-space v-if="detail">
        <status-badge :status="detail.status" />
        <a-button @click="syncStatus()" :loading="syncing">
          <template #icon><icon-refresh /></template>
          同步状态
        </a-button>
        <a-button
          v-if="detail.status === 'Running' || detail.status === 'Pending'"
          @click="openScaleDialog"
        >扩缩容</a-button>
        <a-button
          v-if="detail.status === 'Running'"
          type="primary"
          @click="handleRestart"
        >重启</a-button>
        <a-button @click="openConfigDrawer">修改配置</a-button>
        <a-popconfirm content="确认删除该部署？" @ok="handleDelete">
          <a-button status="danger">删除</a-button>
        </a-popconfirm>
      </a-space>
    </div>

    <a-spin v-if="loading" style="width:100%; padding: 60px 0; text-align:center" />

    <template v-else-if="detail">
      <a-row :gutter="16">
        <a-col :span="12">
          <a-card title="基本信息" class="info-card">
            <a-descriptions :column="2" bordered>
              <a-descriptions-item label="实例名称">{{ detail.instanceName }}</a-descriptions-item>
              <a-descriptions-item label="命名空间">{{ detail.namespace }}</a-descriptions-item>
              <a-descriptions-item label="模板">{{ detail.templateName }}</a-descriptions-item>
              <a-descriptions-item label="状态">
                <status-badge :status="detail.status" />
              </a-descriptions-item>
              <a-descriptions-item label="副本数">{{ detail.replicas }}</a-descriptions-item>
              <a-descriptions-item label="GPU 数量">{{ detail.gpuCount }}</a-descriptions-item>
              <a-descriptions-item label="CPU 限制">{{ detail.cpuLimit || '-' }}</a-descriptions-item>
              <a-descriptions-item label="内存限制">{{ detail.memoryLimit || '-' }}</a-descriptions-item>
              <a-descriptions-item label="部署节点">{{ detail.nodeName || '自动调度' }}</a-descriptions-item>
              <a-descriptions-item label="创建人">{{ detail.createdBy || '-' }}</a-descriptions-item>
              <a-descriptions-item label="创建时间" :span="2">{{ formatTime(detail.createdAt) }}</a-descriptions-item>
              <a-descriptions-item label="备注" :span="2">{{ detail.remark || '-' }}</a-descriptions-item>
            </a-descriptions>
          </a-card>
        </a-col>
        <a-col :span="12">
          <a-card :body-style="{ padding: 0 }" class="log-card">
            <a-tabs v-model:active-key="activeLogTab" size="small" @change="onLogTabChange">
              <a-tab-pane key="log" title="实时日志">
                <div class="log-tab-body">
                  <div class="log-toolbar">
                    <a-space>
                      <a-select v-model="selectedPod" placeholder="选择 Pod" style="width:220px" allow-clear>
                        <a-option
                          v-for="pod in pods"
                          :key="pod.name as string"
                          :value="pod.name as string"
                        >{{ pod.name }}</a-option>
                      </a-select>
                      <a-select
                        v-if="currentPodContainers.length > 1"
                        v-model="selectedContainer"
                        placeholder="选择容器"
                        style="width:180px"
                      >
                        <a-option v-for="c in currentPodContainers" :key="c" :value="c">{{ c }}</a-option>
                      </a-select>
                      <a-tag v-if="wsConnected" color="green" size="small">● 连接中</a-tag>
                      <a-button size="small" @click="clearLog">清空</a-button>
                    </a-space>
                  </div>
                  <div ref="terminalRef" class="log-terminal">
                    <div v-for="(line, idx) in logLines" :key="idx" class="log-line">{{ line }}</div>
                  </div>
                </div>
              </a-tab-pane>
              <a-tab-pane key="exec" title="终端">
                <div class="log-tab-body">
                  <div class="log-toolbar">
                    <a-space>
                      <a-select v-model="selectedPod" placeholder="选择 Pod" style="width:220px" allow-clear>
                        <a-option
                          v-for="pod in pods"
                          :key="pod.name as string"
                          :value="pod.name as string"
                        >{{ pod.name }}</a-option>
                      </a-select>
                      <a-select
                        v-if="currentPodContainers.length > 1"
                        v-model="selectedContainer"
                        placeholder="选择容器"
                        style="width:180px"
                      >
                        <a-option v-for="c in currentPodContainers" :key="c" :value="c">{{ c }}</a-option>
                      </a-select>
                      <a-tag :color="execWsConnected ? 'green' : 'orangered'" size="small">
                        {{ execWsConnected ? '● 已连接' : '○ 未连接' }}
                      </a-tag>
                    </a-space>
                  </div>
                  <div ref="execTermRef" class="exec-terminal" @click="focusExecTerminal" />
                </div>
              </a-tab-pane>
            </a-tabs>
          </a-card>
        </a-col>
      </a-row>

      <!-- Pod 列表 -->
      <a-card title="Pod 实例" style="margin-top: 16px">
        <a-table
          :columns="podColumns"
          :data="pods"
          :pagination="false"
          :row-key="(record: PodInfo) => `${record.namespace}/${record.name}`"
          size="small"
        >
          <template #podName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true">
                <span class="copy-text">{{ record.name }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #podNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true">
                <span class="copy-text">{{ record.namespace }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #podNode="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.nodeName" :mini="true">
                <span class="copy-text">{{ record.nodeName }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.nodeName)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #phase="{ record }">
            <a-badge :status="phaseBadge(record.phase)" :text="record.phase" />
          </template>
          <template #podReady="{ record }">
            <span :style="{ color: podReadyColor(record.ready) }">{{ record.ready }}</span>
          </template>
          <template #podTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #action="{ record }">
            <a-space>
              <a-popconfirm
                :content="`删除 Pod ${record.name}？（StatefulSet/Deployment 会自动重建）`"
                ok-text="删除"
                :ok-button-props="{ status: 'danger' }"
                @ok="deletePod(record)"
              >
                <a-tooltip content="删除（触发重建）">
                  <a-button size="small" type="text" status="danger">
                    <template #icon><icon-delete /></template>
                  </a-button>
                </a-tooltip>
              </a-popconfirm>
            </a-space>
          </template>
        </a-table>
      </a-card>

      <!-- K8s 事件 -->
      <a-card title="K8s 事件" style="margin-top: 16px">
        <template #extra>
          <a-button size="small" :loading="eventsLoading" @click="loadEvents()">
            <template #icon><icon-refresh /></template>
            刷新
          </a-button>
        </template>
        <a-spin v-if="eventsLoading" style="width:100%;text-align:center;padding:20px 0" />
        <a-empty v-else-if="events.length === 0" description="暂无事件记录" />
        <a-table
          v-else
          :columns="eventColumns"
          :data="events"
          :pagination="{ pageSize: 10 }"
          :scroll="{ x: 900 }"
          row-key="idx"
          size="small"
          :row-class="() => 'clickable-row'"
          @row-click="(record: Record<string, unknown>) => { selectedEvent = record; eventDetailVisible = true }"
        >
          <template #type="{ record }">
            <a-tag :color="record.type === 'Warning' ? 'orange' : 'green'" size="small">
              {{ record.type }}
            </a-tag>
          </template>
          <template #eventReason="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="String(record.reason ?? '')" :mini="true">
                <span class="copy-text">{{ record.reason }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click.stop="copyText(String(record.reason ?? ''))">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #eventObj="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="`${record.involvedObjectKind}/${record.involvedObjectName}`" :mini="true">
                <span class="copy-text">{{ record.involvedObjectKind }}/{{ record.involvedObjectName }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click.stop="copyText(`${record.involvedObjectKind}/${record.involvedObjectName}`)">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #eventMsg="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="String(record.message ?? '')" :mini="true">
                <span class="copy-text">{{ record.message }}</span>
              </a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click.stop="copyText(String(record.message ?? ''))">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </template>
          <template #eventTime="{ record }">
            <a-tooltip :content="String(record.lastTimestamp ?? '')" :mini="true">
              <span class="ellipsis-cell">{{ formatTime(record.lastTimestamp as string) }}</span>
            </a-tooltip>
          </template>
        </a-table>
      </a-card>

      <!-- 事件详情 Modal -->
      <a-modal
        v-model:visible="eventDetailVisible"
        title="事件详情"
        :footer="false"
        width="620px"
      >
        <a-descriptions v-if="selectedEvent" :column="1" bordered size="medium">
          <a-descriptions-item label="类型">
            <a-tag :color="selectedEvent.type === 'Warning' ? 'orange' : 'green'" size="small">
              {{ selectedEvent.type }}
            </a-tag>
          </a-descriptions-item>
          <a-descriptions-item label="原因">{{ selectedEvent.reason }}</a-descriptions-item>
          <a-descriptions-item label="对象">
            <span v-if="selectedEvent.involvedObjectKind">{{ selectedEvent.involvedObjectKind }} / </span>{{ selectedEvent.involvedObjectName }}
          </a-descriptions-item>
          <a-descriptions-item label="发生次数">{{ selectedEvent.count }}</a-descriptions-item>
          <a-descriptions-item label="最后发生时间">{{ formatTime(selectedEvent.lastTimestamp as string) }}</a-descriptions-item>
          <a-descriptions-item label="消息">
            <div class="event-msg-cell">
              <div style="white-space: pre-wrap; word-break: break-all; font-family: monospace; font-size: 12px; line-height: 1.6; flex: 1;">{{ selectedEvent.message }}</div>
              <a-button class="event-msg-copy-btn" size="mini" type="text" @click="copyText(String(selectedEvent?.message ?? ''))">
                <template #icon><icon-copy /></template>
              </a-button>
            </div>
          </a-descriptions-item>
        </a-descriptions>
      </a-modal>

      <!-- 部署配置参数 -->
      <a-card title="部署配置参数" style="margin-top: 16px">
        <yaml-code-editor
          v-if="prettyConfig"
          :model-value="prettyConfig"
          height="260px"
          readonly
        />
        <a-empty v-else description="暂无配置参数" />
      </a-card>
    </template>

    <!-- 扩缩容对话框 -->
    <a-modal
      v-model:visible="scaleVisible"
      title="调整副本数"
      :ok-loading="scaling"
      @ok="handleScale"
      @cancel="scaleVisible = false"
    >
      <a-form layout="vertical">
        <a-form-item label="目标副本数（1-10）">
          <a-input-number
            v-model="scaleReplicas"
            :min="1"
            :max="10"
            style="width: 100%"
          />
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 修改配置抽屉 -->
    <a-drawer
      v-model:visible="configDrawerVisible"
      title="修改配置"
      :width="680"
      :ok-loading="applyingConfig"
      ok-text="应用变更"
      @ok="handleApplyConfig"
      @cancel="configDrawerVisible = false"
    >
      <template v-if="detail">
        <a-tabs v-model:active-key="configTab">
          <a-tab-pane key="form" title="表单配置">
            <a-form :model="configForm" layout="vertical">
              <a-form-item label="副本数">
                <a-input-number v-model="configForm.replicas" :min="1" :max="10" style="width:100%" />
              </a-form-item>
              <a-form-item label="CPU 限制" extra="单位：m（毫核），1000m = 1核，如 500m = 0.5核">
                <a-input v-model="configForm.cpuLimit" placeholder="不填则使用默认值，如 1000m" />
              </a-form-item>
              <a-form-item label="内存限制" extra="单位：Mi（兆字节）或 Gi（吉字节），如 512Mi、1Gi、2Gi">
                <a-input v-model="configForm.memoryLimit" placeholder="不填则使用默认值，如 2Gi" />
              </a-form-item>
              <a-form-item label="GPU 数量">
                <a-input-number v-model="configForm.gpuCount" :min="0" :max="8" style="width:100%" />
              </a-form-item>
              <a-form-item label="指定节点（留空自动调度）">
                <a-select
                  v-model="configForm.nodeName"
                  placeholder="留空由调度器自动分配"
                  allow-clear
                  allow-search
                >
                  <a-option v-for="n in nodes" :key="n.name" :value="n.name">
                    <span>{{ n.name }}</span>
                    <a-tag
                      v-if="n.status !== 'Ready'"
                      color="orange"
                      size="small"
                      style="margin-left:6px;vertical-align:middle"
                    >{{ n.status }}</a-tag>
                  </a-option>
                </a-select>
              </a-form-item>
              <a-form-item label="容器镜像（可选）" extra="留空则不写入 image 字段；可选用最近成功构建产物">
                <a-space style="width: 100%" fill>
                  <a-input
                    v-model="configForm.image"
                    placeholder="registry/project/repo:tag"
                    allow-clear
                    style="flex: 1"
                  />
                  <a-button @click="openImagePicker">选用构建镜像</a-button>
                </a-space>
              </a-form-item>
            </a-form>
          </a-tab-pane>
          <a-tab-pane key="yaml" title="YAML 预览">
            <div class="yaml-preview">
              <a-spin v-if="previewLoading" style="width:100%;text-align:center;padding:60px 0" />
              <yaml-code-editor
                v-else-if="configYaml"

                v-model="configYaml"
                height="calc(100vh - 160px)"
              />
            </div>
          </a-tab-pane>
        </a-tabs>
      </template>
    </a-drawer>

    <!-- 镜像选择弹窗 -->
    <a-modal
      v-model:visible="pickerVisible"
      title="选用构建镜像"
      :footer="false"
      width="780px"
      @open="loadPicker"
    >
      <a-input-search
        v-model="pickerSearch"
        placeholder="搜索镜像名称或仓库路径"
        allow-clear
        style="margin-bottom:12px"
      />
      <div ref="pickerScrollRef" class="picker-scroll-wrap" @scroll="onPickerScroll">
        <a-table
          :data="filteredPickerRows"
          :loading="pickerLoading"
          :pagination="false"
          row-key="id"
          size="small"
        >
          <template #columns>
            <a-table-column title="流水线" :ellipsis="true" :tooltip="true" :width="150">
              <template #cell="{ record }">{{ record.pipelineName || '—' }}</template>
            </a-table-column>
            <a-table-column title="镜像" :ellipsis="true" :tooltip="true">
              <template #cell="{ record }">
                <span class="mono">{{ record.fullImageReference || '—' }}</span>
              </template>
            </a-table-column>
            <a-table-column title="完成时间" :width="180">
              <template #cell="{ record }">{{ formatTime(record.finishedAt) }}</template>
            </a-table-column>
            <a-table-column title="" :width="70" align="center">
              <template #cell="{ record }">
                <a-link :disabled="!record.fullImageReference" @click="selectImage(record)">选用</a-link>
              </template>
            </a-table-column>
          </template>
        </a-table>
        <div class="picker-bottom-hint">
          <a-spin v-if="pickerLoadingMore" size="small" /> <span v-if="pickerLoadingMore">加载中…</span>
          <span v-else-if="!pickerHasMore && pickerRows.length > 0" class="text-muted">已全部加载（共 {{ pickerRows.length }} 条）</span>
        </div>
      </div>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, nextTick, watch, onBeforeUnmount } from 'vue'
import { Message } from '@arco-design/web-vue'
import { useRouter, useRoute } from 'vue-router'
import { IconLeft, IconRefresh, IconCopy, IconDelete } from '@arco-design/web-vue/es/icon'
import { deploymentApi, type DeploymentDetail, type DeploymentCreateRequest } from '../../api/deployment'
import { buildPipelineApi, type BuildRunSummary } from '../../api/imageBuild'
import { clusterApi, type PodInfo } from '../../api/cluster'
import { monitorApi, type NodeInfo } from '../../api/monitor'
import { formatTime } from '../../utils/k8sFormat'
import StatusBadge from '../../components/common/StatusBadge.vue'
import YamlCodeEditor from '../../components/common/YamlCodeEditor.vue'
import { Terminal } from 'xterm'
import { FitAddon } from 'xterm-addon-fit'
import 'xterm/css/xterm.css'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const syncing = ref(false)
const detail = ref<DeploymentDetail | null>(null)
const pods = ref<PodInfo[]>([])
const selectedPod = ref('')
const selectedContainer = ref('')
const logLines = ref<string[]>([])
const terminalRef = ref<HTMLElement | null>(null)
const wsConnected = ref(false)
let ws: WebSocket | null = null

// 日志 / 终端 tab 切换
const activeLogTab = ref('log')

// exec 终端
const execTermRef = ref<HTMLElement | null>(null)
const execWsConnected = ref(false)
let execWs: WebSocket | null = null
let execTerm: Terminal | null = null
let execFitAddon: FitAddon | null = null
let execResizeObserver: ResizeObserver | null = null

const currentPodContainers = computed(() =>
  pods.value.find(p => p.name === selectedPod.value)?.containers ?? [],
)

// K8s Events
const events = ref<Record<string, unknown>[]>([])
const eventsLoading = ref(false)
const eventDetailVisible = ref(false)
const selectedEvent = ref<Record<string, unknown> | null>(null)

// Scale
const scaleVisible = ref(false)
const scaleReplicas = ref(1)
const scaling = ref(false)

// Config drawer
const configDrawerVisible = ref(false)
const configTab = ref('form')
const applyingConfig = ref(false)
const previewLoading = ref(false)
const configYaml = ref('')
const configForm = ref({ replicas: 1, cpuLimit: '', memoryLimit: '', gpuCount: 0, nodeName: '', image: '' })
const nodes = ref<NodeInfo[]>([])

// 镜像选择器
const PICKER_PAGE_SIZE = 30

const pickerVisible = ref(false)
const pickerSearch = ref('')
const pickerLoading = ref(false)
const pickerLoadingMore = ref(false)
const pickerRows = ref<BuildRunSummary[]>([])
const pickerPage = ref(1)
const pickerHasMore = ref(true)
const pickerScrollRef = ref<HTMLElement | null>(null)

// 搜索由服务端处理（full_image_reference_like），无需客户端二次过滤
const filteredPickerRows = computed(() => pickerRows.value)

watch(configTab, async (tab) => {
  if (tab !== 'yaml') return
  await loadConfigPreview()
})

const podColumns = [
  { title: '名称', slotName: 'podName', width: 250 },
  { title: '命名空间', slotName: 'podNs', width: 130 },
  { title: '节点', slotName: 'podNode', width: 160 },
  { title: '状态', slotName: 'phase', width: 110 },
  { title: '就绪/期望', slotName: 'podReady', width: 90 },
  { title: '重启', dataIndex: 'restarts', width: 60 },
  { title: '创建时间', slotName: 'podTime', width: 175 },
  { title: '操作', slotName: 'action', width: 80, fixed: 'right' },
]

const eventColumns = [
  { title: '类型', slotName: 'type', width: 100 },
  { title: '原因', slotName: 'eventReason', width: 160, ellipsis: true },
  { title: '关联对象', slotName: 'eventObj', width: 220, ellipsis: true },
  { title: '次数', dataIndex: 'count', width: 60 },
  { title: '内容', slotName: 'eventMsg', ellipsis: true },
  { title: '最后发生', slotName: 'eventTime', width: 180, ellipsis: true },
]

function copyText(text: string) {
  navigator.clipboard.writeText(text ?? '').then(
    () => Message.success('已复制'),
    () => Message.warning('复制失败，请手动选择'),
  )
}

const prettyConfig = computed(() => {
  if (!detail.value?.configJson) return ''
  try {
    return JSON.stringify(JSON.parse(detail.value.configJson), null, 2)
  } catch {
    return detail.value.configJson
  }
})

function parsedConfigSnapshot(): Record<string, unknown> {
  if (!detail.value?.configJson) return {}
  try {
    return JSON.parse(detail.value.configJson) as Record<string, unknown>
  } catch {
    return {}
  }
}

/** 合并当前部署快照与表单变更，避免仅提交资源字段时丢失 image 等模板参数 */
function buildMergedApplyConfig(): Record<string, unknown> {
  const base = { ...parsedConfigSnapshot() }
  base.cpuLimit = configForm.value.cpuLimit
  base.memoryLimit = configForm.value.memoryLimit
  base.gpuCount = configForm.value.gpuCount
  const trimmed = String(configForm.value.image || '').trim()
  if (trimmed !== '') {
    base.image = trimmed
  } else {
    Reflect.deleteProperty(base, 'image')
  }
  return base
}

function phaseBadge(phase: string) {
  if (phase === 'Running' || phase === 'Succeeded') return 'success'
  if (phase === 'Pending') return 'warning'
  if (phase === 'Failed') return 'danger'
  return 'default'
}

function podReadyColor(ready: string) {
  const [r, t] = (ready ?? '').split('/').map(Number)
  return !isNaN(r) && !isNaN(t) && r >= t && t > 0 ? '#00b42a' : '#ff7d00'
}

async function loadDetail(silent = false) {
  if (!silent) loading.value = true
  try {
    const id = Number(route.params.id)
    detail.value = await deploymentApi.getById(id) as DeploymentDetail

    // 获取该命名空间下的 Pod，按名称前缀过滤（StatefulSet: name-N，Deployment: name-xxxxx-xxx）
    const podList = await clusterApi.listPods(detail.value.namespace) as PodInfo[]
    const instanceName = detail.value.instanceName
    pods.value = podList.filter((p: PodInfo) =>
      p.name === instanceName || p.name.startsWith(instanceName + '-'),
    )
  } catch (err: unknown) {
    if (!silent) Message.error('加载失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    if (!silent) loading.value = false
  }
}

async function loadEvents(silent = false) {
  if (!silent) eventsLoading.value = true
  try {
    const id = Number(route.params.id)
    const raw = await deploymentApi.listEvents(id) as Record<string, unknown>[]
    events.value = raw.map((e, idx) => ({ ...e, idx }))
  } catch (err: unknown) {
    if (!silent) Message.error('获取事件失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    if (!silent) eventsLoading.value = false
  }
}

async function syncStatus(silent = false) {
  if (!silent) syncing.value = true
  try {
    const res = await deploymentApi.syncStatus(Number(route.params.id))
    if (detail.value) detail.value.status = res.status
    if (!silent) Message.success('状态已同步')
  } catch {
    // 静默失败，不打断用户
  } finally {
    if (!silent) syncing.value = false
  }
}

async function handleRestart() {
  try {
    await deploymentApi.restart(Number(route.params.id))
    Message.success('重启指令已发送')
    loadDetail(true)
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

async function handleDelete() {
  try {
    await deploymentApi.delete(Number(route.params.id))
    Message.success('删除成功')
    router.push('/deployments')
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

function openScaleDialog() {
  scaleReplicas.value = detail.value?.replicas ?? 1
  scaleVisible.value = true
}

async function handleScale() {
  scaling.value = true
  try {
    await deploymentApi.scale(Number(route.params.id), scaleReplicas.value)
    Message.success(`已调整副本数为 ${scaleReplicas.value}`)
    scaleVisible.value = false
    await loadDetail()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    scaling.value = false
  }
}

async function deletePod(pod: PodInfo) {
  try {
    await clusterApi.deletePod(pod.namespace, pod.name)
    Message.success(`Pod ${pod.name} 已删除，将自动重建`)
    pods.value = pods.value.filter(p => p.name !== pod.name)
  } catch (err: unknown) {
    Message.error('删除失败: ' + (err instanceof Error ? err.message : String(err)))
  }
}

async function openConfigDrawer() {
  if (!detail.value) return
  const snap = parsedConfigSnapshot()
  const img = snap.image != null && snap.image !== undefined ? String(snap.image) : ''
  configForm.value = {
    replicas: detail.value.replicas ?? 1,
    cpuLimit: detail.value.cpuLimit ?? '',
    memoryLimit: detail.value.memoryLimit ?? '',
    gpuCount: detail.value.gpuCount ?? 0,
    nodeName: detail.value.nodeName ?? '',
    image: img,
  }
  configYaml.value = ''
  configTab.value = 'form'
  configDrawerVisible.value = true
  try {
    nodes.value = await monitorApi.listNodes() as NodeInfo[]
  } catch {
    nodes.value = []
  }
}

async function loadConfigPreview() {
  if (!detail.value) return
  previewLoading.value = true
  try {
    const req: DeploymentCreateRequest = {
      instanceName: detail.value.instanceName,
      namespace: detail.value.namespace,
      templateKey: detail.value.templateKey,
      replicas: configForm.value.replicas,
      nodeName: configForm.value.nodeName || undefined,
      config: buildMergedApplyConfig(),
    }
    const yamlList = await deploymentApi.preview(req) as string[]
    configYaml.value = yamlList.join('\n---\n')
  } catch (err: unknown) {
    Message.error('预览失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    previewLoading.value = false
  }
}

async function handleApplyConfig() {
  if (!detail.value) return
  applyingConfig.value = true
  try {
    if (configTab.value === 'yaml') {
      await deploymentApi.applyRawYaml(Number(route.params.id), configYaml.value)
    } else {
      const req: DeploymentCreateRequest = {
        instanceName: detail.value.instanceName,
        namespace: detail.value.namespace,
        templateKey: detail.value.templateKey,
        replicas: configForm.value.replicas,
        nodeName: configForm.value.nodeName || undefined,
        config: buildMergedApplyConfig(),
      }
      await deploymentApi.applyConfig(Number(route.params.id), req)
    }
    Message.success('配置已更新并应用')
    configDrawerVisible.value = false
    await loadDetail()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    applyingConfig.value = false
  }
}

function openImagePicker() {
  pickerSearch.value = detail.value?.instanceName ?? ''
  pickerVisible.value = true
}

async function loadPicker() {
  pickerPage.value = 1
  pickerRows.value = []
  pickerHasMore.value = true
  pickerLoading.value = true
  try {
    const res = await buildPipelineApi.listSucceededRuns(1, PICKER_PAGE_SIZE, pickerSearch.value)
    pickerRows.value = res.items ?? []
    pickerHasMore.value = (res.items?.length ?? 0) >= PICKER_PAGE_SIZE
    if (pickerHasMore.value) pickerPage.value = 2
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    pickerLoading.value = false
    await nextTick()
    pickerScrollRef.value?.scrollTo(0, 0)
  }
}

async function fetchMorePicker() {
  if (pickerLoadingMore.value || !pickerHasMore.value) return
  pickerLoadingMore.value = true
  try {
    const res = await buildPipelineApi.listSucceededRuns(pickerPage.value, PICKER_PAGE_SIZE, pickerSearch.value)
    const items = res.items ?? []
    pickerRows.value = [...pickerRows.value, ...items]
    pickerHasMore.value = items.length >= PICKER_PAGE_SIZE
    if (pickerHasMore.value) pickerPage.value++
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    pickerLoadingMore.value = false
  }
}

function onPickerScroll(e: Event) {
  const el = e.target as HTMLElement
  if (el.scrollHeight - el.scrollTop - el.clientHeight < 80) {
    fetchMorePicker()
  }
}

// 搜索词变化时防抖重载（服务端过滤镜像路径）
let pickerSearchTimer: ReturnType<typeof setTimeout> | null = null
watch(pickerSearch, () => {
  if (!pickerVisible.value) return
  if (pickerSearchTimer) clearTimeout(pickerSearchTimer)
  pickerSearchTimer = setTimeout(() => { loadPicker() }, 400)
})
onBeforeUnmount(() => { if (pickerSearchTimer) clearTimeout(pickerSearchTimer) })

function selectImage(row: BuildRunSummary) {
  const ref = row.fullImageReference
  if (!ref) return
  configForm.value.image = ref
  pickerVisible.value = false
  Message.success('已选用镜像')
}

watch(selectedPod, async (pod) => {
  // ── 日志连接 ──
  if (ws) {
    ws.onclose = null
    ws.onerror = null
    ws.close()
    ws = null
  }
  wsConnected.value = false
  logLines.value = []
  const containers = pods.value.find(p => p.name === pod)?.containers ?? []
  selectedContainer.value = containers[0] ?? ''
  if (pod) connectLog()

  // ── 终端连接 ──
  disconnectExec()
  if (!pod) {
    // X 清除 Pod：清屏
    execTerm?.reset()
  } else if (activeLogTab.value === 'exec') {
    // 在终端 tab 选了新 Pod：自动重连
    await nextTick()
    initExecTerminal()
    connectExec()
  }
})

watch(selectedContainer, () => {
  if (selectedPod.value) {
    if (ws) { ws.onclose = null; ws.onerror = null; ws.close(); ws = null }
    wsConnected.value = false
    logLines.value = []
    connectLog()
  }
})

function clearLog() {
  logLines.value = []
}

function focusExecTerm() {
  const ta = execTermRef.value?.querySelector<HTMLTextAreaElement>('.xterm-helper-textarea')
  if (ta) {
    ta.focus({ preventScroll: true })
  } else {
    execTerm?.focus()
  }
}

function initExecTerminal() {
  if (!execTermRef.value || execTerm) return
  execTerm = new Terminal({
    cursorBlink: true,
    cursorStyle: 'bar',
    cursorInactiveStyle: 'bar',
    fontSize: 13,
    fontFamily: "'Cascadia Code', 'Consolas', 'Menlo', monospace",
    theme: { background: '#0d1117', foreground: '#e6edf3', cursor: '#58a6ff' },
    scrollback: 2000,
  })
  execFitAddon = new FitAddon()
  execTerm.loadAddon(execFitAddon)
  execTerm.open(execTermRef.value)
  requestAnimationFrame(() => {
    execFitAddon?.fit()
    focusExecTerm()
  })
  execTerm.onData((data) => {
    if (execWs && execWs.readyState === WebSocket.OPEN) execWs.send(data)
  })
  execResizeObserver = new ResizeObserver(() => {
    if (!execFitAddon || !execTerm) return
    execFitAddon.fit()
    if (execWs && execWs.readyState === WebSocket.OPEN) {
      execWs.send(`RESIZE:${execTerm.cols}:${execTerm.rows}`)
    }
  })
  execResizeObserver.observe(execTermRef.value)
}

function connectExec() {
  if (!selectedPod.value || !detail.value) return
  disconnectExec()
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  const containerParam = selectedContainer.value
    ? `?container=${encodeURIComponent(selectedContainer.value)}` : ''
  const url = `${protocol}://${location.host}/ws/exec/${detail.value.namespace}/${selectedPod.value}${containerParam}`
  execWs = new WebSocket(url)
  execWs.onopen = async () => {
    execWsConnected.value = true
    if (execTerm && execWs) execWs.send(`RESIZE:${execTerm.cols}:${execTerm.rows}`)
    await nextTick()
    focusExecTerm()
  }
  execWs.onmessage = (e) => { execTerm?.write(e.data as string) }
  execWs.onclose = () => {
    execWsConnected.value = false
    execTerm?.write('\r\n\x1b[33m[连接已断开]\x1b[0m\r\n')
  }
  execWs.onerror = () => {
    execWsConnected.value = false
    execTerm?.write('\r\n\x1b[31m[连接异常]\x1b[0m\r\n')
    if (execWs) { execWs.onclose = null; execWs.close(); execWs = null }
  }
}

function focusExecTerminal() { focusExecTerm() }

function disconnectExec() {
  if (execWs) {
    execWs.onclose = null
    execWs.onerror = null
    execWs.close()
    execWs = null
  }
  execWsConnected.value = false
}

async function onLogTabChange(tab: string | number) {
  if (tab === 'exec') {
    await nextTick()
    initExecTerminal()
    // 如果还没选 Pod，自动选第一个
    if (!selectedPod.value && pods.value.length > 0) {
      const firstPod = pods.value[0]
      selectedPod.value = firstPod.name as string
      selectedContainer.value = firstPod.containers?.[0] ?? ''
      // 等 watch 效果（disconnectExec + connectLog）运行完再连 exec
      await nextTick()
    }
    if (selectedPod.value) connectExec()
  }
}

function connectLog() {
  if (!selectedPod.value || !detail.value) return
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  // 注意：浏览器 WebSocket API 不支持设置自定义 HTTP 头。
  // 生产环境中，网关在 HTTP Upgrade 请求上自动注入 X-User-Id 头，后端通过
  // HeaderConfigurator 在握手阶段提取；开发环境下 auth-enabled=false，无需鉴权。
  const containerParam = selectedContainer.value ? `?container=${encodeURIComponent(selectedContainer.value)}` : ''
  const url = `${protocol}://${location.host}/ws/logs/${detail.value.namespace}/${selectedPod.value}${containerParam}`
  ws = new WebSocket(url)
  ws.onopen = () => {
    wsConnected.value = true
    logLines.value.push('[已连接到日志流...]')
  }
  ws.onmessage = (e) => {
    let line = e.data as string
    // 检测 K8s 返回的 JSON 错误体（如容器尚未就绪）
    if (line.trimStart().startsWith('{')) {
      try {
        const obj = JSON.parse(line)
        if (obj.status === 'Failure' || obj.code >= 400) {
          const msg: string = obj.message ?? ''
          if (msg.includes('ContainerCreating') || msg.includes('waiting to start')) {
            line = '[容器正在创建中，请稍等片刻后重试...]'
          } else if (msg.includes('PodInitializing') || msg.includes('Init:')) {
            line = '[容器正在初始化，请稍等片刻后重试...]'
          } else if (msg.includes('not found') || msg.includes('NotFound')) {
            line = '[Pod 不存在或已被删除]'
          } else {
            line = `[日志获取失败：${msg || obj.reason || '未知错误'}]`
          }
        }
      } catch { /* 不是 JSON，直接显示原文 */ }
    }
    logLines.value.push(line)
    if (logLines.value.length > 2000) logLines.value.splice(0, 200)
    nextTick(() => {
      if (terminalRef.value) {
        terminalRef.value.scrollTop = terminalRef.value.scrollHeight
      }
    })
  }
  ws.onclose = () => {
    wsConnected.value = false
    logLines.value.push('[连接已断开]')
  }
  ws.onerror = () => {
    logLines.value.push('[连接异常]')
    wsConnected.value = false
    ws?.close()
  }
}

let pollTimer: ReturnType<typeof setInterval> | null = null

onMounted(() => {
  loadDetail()
  loadEvents()
  pollTimer = setInterval(async () => {
    await syncStatus(true)
    loadDetail(true)
    loadEvents(true)
  }, 8000)
})
onUnmounted(() => {
  if (ws) {
    ws.onclose = null
    ws.onerror = null
    ws.close()
    ws = null
  }
  if (pollTimer) clearInterval(pollTimer)
  disconnectExec()
  if (execResizeObserver) { execResizeObserver.disconnect(); execResizeObserver = null }
  execTerm?.dispose()
  execTerm = null
  execFitAddon = null
})
</script>

<style scoped>
.detail-page {
  min-height: 100%;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}

.page-header h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  flex: 1;
}

.info-card {
  height: 360px;
  overflow: auto;
}

.log-card {
  height: 360px;
  overflow: hidden;
}

.log-tab-body {
  padding: 8px 12px;
  overflow-x: hidden;
}

.log-toolbar {
  margin-bottom: 8px;
}

.log-terminal {
  height: 236px;
  overflow-y: auto;
  background: #1a1a2e;
  border-radius: 4px;
  padding: 8px 12px;
  font-family: 'Cascadia Code', 'Consolas', monospace;
  font-size: 12px;
}

.log-line {
  color: #e0e0e0;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-all;
}

.exec-terminal {
  height: 236px;
  width: 100%;
  overflow: hidden;
  border-radius: 4px;
  background: #0d1117;
  box-sizing: border-box;
  position: relative;
}

/* xterm.js 内部元素撑满容器，让滚动条对齐底边 */
.exec-terminal :deep(.xterm) {
  height: 100%;
}
.exec-terminal :deep(.xterm-viewport) {
  height: 100% !important;
}

/* 强制光标闪烁动画，防止全局 CSS 或 prefers-reduced-motion 静默抑制 */
.exec-terminal :deep(.xterm-cursor-blink) {
  animation: exec-cursor-blink 1s step-start 0s infinite !important;
  animation-play-state: running !important;
}
@keyframes exec-cursor-blink {
  50% { opacity: 0; }
}

/* 滚动条适配暗色终端 */
.exec-terminal :deep(.xterm-viewport)::-webkit-scrollbar {
  width: 5px;
}
.exec-terminal :deep(.xterm-viewport)::-webkit-scrollbar-track {
  background: transparent;
}
.exec-terminal :deep(.xterm-viewport)::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.22);
  border-radius: 3px;
}
.exec-terminal :deep(.xterm-viewport)::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.40);
}


.yaml-preview {
  width: 100%;
}

.copy-cell {
  display: flex;
  align-items: center;
  gap: 2px;
  overflow: hidden;
}

.copy-text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
  min-width: 0;
}

.copy-btn {
  flex-shrink: 0;
  opacity: 0;
  transition: opacity 0.15s;
}

.copy-cell:hover .copy-btn {
  opacity: 1;
}

.ellipsis-cell {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

:deep(.clickable-row) {
  cursor: pointer;
}
:deep(.clickable-row:hover td) {
  background-color: var(--color-fill-2) !important;
}

.event-msg-cell {
  display: flex;
  align-items: flex-start;
  gap: 6px;
}
.event-msg-copy-btn {
  flex-shrink: 0;
  opacity: 0;
  transition: opacity 0.15s;
}
.event-msg-cell:hover .event-msg-copy-btn {
  opacity: 1;
}

.picker-scroll-wrap {
  max-height: 420px;
  overflow-y: auto;
}

.picker-bottom-hint {
  text-align: center;
  padding: 8px 0;
  min-height: 30px;
  font-size: 12px;
}

.text-muted {
  color: var(--color-text-3);
}
</style>
