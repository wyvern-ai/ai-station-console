<template>
  <div class="deployment-page">
    <page-header title="部署管理">
      <template #actions>
        <a-space>
          <a-input-search v-model="searchText" placeholder="搜索实例名称..." style="width: 220px" />
          <template v-if="activeTab === 'service'">
            <a-select v-model="statusFilter" placeholder="状态筛选" allow-clear style="width: 140px">
              <a-option v-for="opt in deploymentMeta.statuses" :key="opt.code" :value="opt.code">
                {{ opt.displayName }}
              </a-option>
            </a-select>
          </template>
          <a-button :loading="loading" @click="loadPage">
            <template #icon><icon-refresh /></template>刷新
          </a-button>
        </a-space>
      </template>
    </page-header>

    <!-- Tab: 服务实例 / Job 任务 -->
    <a-tabs v-model:active-key="activeTab" @change="onTabChange">
      <a-tab-pane key="service" title="服务实例" />
      <a-tab-pane key="job" title="Job 任务" />
    </a-tabs>

    <!-- 服务实例表格 -->
    <template v-if="activeTab === 'service'">
      <a-table
        :columns="serviceColumns" :data="tableData" :loading="loading" :pagination="pagination"
        row-key="id" @page-change="handlePageChange" @page-size-change="handlePageSizeChange"
      >
        <template #instanceName="{ record }">
          <a-link @click="viewDetail(record)" style="font-size:13px">{{ record.instanceName }}</a-link>
        </template>
        <template #templateName="{ record }">
          <a-tooltip :content="record.templateName" position="top">
            <span style="display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;max-width:120px;">{{ record.templateName }}</span>
          </a-tooltip>
        </template>
        <template #status="{ record }"><status-badge :status="record.status" /></template>
        <template #createdAt="{ record }">{{ formatTime(record.createdAt) }}</template>
        <template #action="{ record }">
          <a-space>
            <!-- 主操作：升级 -->
            <a-tooltip content="升级" position="top">
              <a-button type="primary" size="small" shape="circle" @click="openUpgradeDialog(record)">
                <template #icon><icon-upload /></template>
              </a-button>
            </a-tooltip>
            <!-- 更多操作 -->
            <a-dropdown trigger="click">
              <a-button size="small">
                <template #icon><icon-more /></template>
              </a-button>
              <template #content>
                <a-doption @click="viewDetail(record)">详情</a-doption>
                <a-doption v-if="record.status === 'Running'" @click="openTerminal(record)">终端</a-doption>
                <a-doption v-if="record.status === 'Running'" @click="handleRestart(record)">重启</a-doption>
                <a-doption @click="openEditWizard(record)">编辑</a-doption>
                <a-doption class="danger-option" @click="confirmDelete(record)">删除</a-doption>
              </template>
            </a-dropdown>
          </a-space>
        </template>
      </a-table>
    </template>

    <!-- Job 任务表格 -->
    <template v-else-if="activeTab === 'job'">
      <a-table
        :columns="jobColumns" :data="jobTableData" :loading="loading" :pagination="jobPagination"
        row-key="id" @page-change="handleJobPageChange" @page-size-change="handleJobPageSizeChange"
      >
        <template #jobTemplateName="{ record }">
          <a-tooltip :content="record.templateName" position="top">
            <span style="display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;max-width:120px;">{{ record.templateName }}</span>
          </a-tooltip>
        </template>
        <template #jobCreatedAt="{ record }">{{ formatTime(record.createdAt) }}</template>
        <template #lastStatus="{ record }">
          <a-tag v-if="record.lastExecutionStatus" :color="execStatusColor(record.lastExecutionStatus)" size="small">
            {{ record.lastExecutionStatusDisplayName || record.lastExecutionStatus }}
          </a-tag>
          <span v-else style="color:#86909c">暂未执行</span>
        </template>
        <template #jobAction="{ record }">
          <a-space>
            <a-link @click="viewJobDetail(record)">详情</a-link>
            <a-popconfirm content="确认手动触发一次该 Job 任务？" @ok="handleRunJob(record)">
              <a-link>手动触发</a-link>
            </a-popconfirm>
            <a-popconfirm content="确认删除该 Job 任务定义？" @ok="handleDeleteJob(record)">
              <a-link status="danger">删除</a-link>
            </a-popconfirm>
          </a-space>
        </template>
      </a-table>
    </template>

    <!-- Job 任务详情抽屉 -->
    <a-drawer
      v-model:visible="jobDetailVisible"
      :title="`Job 任务详情 · ${selectedJob?.instanceName}`"
      width="720px"
      :footer="false"
    >
      <template v-if="selectedJobDetail">
        <a-descriptions :column="2" size="medium" bordered>
          <a-descriptions-item label="实例名称">{{ selectedJobDetail.instanceName }}</a-descriptions-item>
          <a-descriptions-item label="命名空间">{{ selectedJobDetail.namespace }}</a-descriptions-item>
          <a-descriptions-item label="模板">{{ selectedJobDetail.templateName }}</a-descriptions-item>
          <a-descriptions-item label="状态">
            <a-tag color="arcoblue" size="small">{{ selectedJobDetail.statusDisplayName || selectedJobDetail.status }}</a-tag>
          </a-descriptions-item>
          <a-descriptions-item label="创建时间" :span="2">{{ selectedJobDetail.createdAt }}</a-descriptions-item>
          <a-descriptions-item label="备注" :span="2">{{ selectedJobDetail.remark || '—' }}</a-descriptions-item>
        </a-descriptions>

        <a-divider>触发 API</a-divider>
        <a-alert type="info" style="margin-bottom: 12px">
          <template #title>其他服务可调用以下接口触发一次执行</template>
          <div style="margin-top:6px">
            <code style="font-size:13px">POST {{ selectedJobDetail.triggerApiPath }}</code>
          </div>
          <div v-if="selectedJobDetail.paramSchema" style="margin-top:8px;font-size:12px;color:#4e5969">
            Body（可选）：<code>{"input": {"batchId": "B-001", "dataPath": "/mnt/data"}}</code>
          </div>
        </a-alert>

        <template v-if="paramSchemaProperties">
          <a-divider>可覆盖参数（来自模板 Schema）</a-divider>
          <a-table
            :columns="paramColumns"
            :data="paramSchemaRows"
            :pagination="false"
            size="small"
            style="margin-bottom: 12px"
          >
            <template #required="{ record }">
              <a-tag v-if="record.required" color="red" size="small">必填</a-tag>
              <span v-else style="color:#86909c">可选</span>
            </template>
          </a-table>
        </template>

        <div style="margin-bottom:16px">
          <a-button type="primary" @click="openRunModal">手动触发一次执行</a-button>
        </div>

        <a-divider>近期执行记录</a-divider>
        <a-table
          :columns="executionColumns"
          :data="selectedJobDetail.recentExecutions || []"
          :pagination="false"
          row-key="id"
          size="small"
        >
          <template #execStatus="{ record }">
            <a-tag :color="execStatusColor(record.status)" size="small">
              {{ record.statusDisplayName || record.status }}
            </a-tag>
          </template>
          <template #execAction="{ record }">
            <a-link v-if="record.status === 'Running'" @click="syncExecStatus(record)">刷新状态</a-link>
          </template>
        </a-table>
      </template>
      <a-spin v-else style="display:block;text-align:center;padding:60px 0" />
    </a-drawer>

    <!-- 手动触发弹窗 -->
    <a-modal
      v-model:visible="runModalVisible"
      title="手动触发 Job 执行"
      width="560px"
      :ok-loading="runLoading"
      ok-text="确认触发"
      @ok="confirmRun"
      @cancel="runModalVisible = false"
    >
      <a-alert type="info" style="margin-bottom:16px">
        不填参数则使用注册时的默认值；填写的参数将覆盖对应字段本次执行。
      </a-alert>
      <a-form v-if="paramSchemaProperties" layout="vertical">
        <template v-for="(prop, key) in paramSchemaProperties" :key="key">
          <a-form-item
            v-if="!['instanceName','namespace','_resourceType'].includes(String(key))"
            :label="(prop as any).title || String(key)"
            :extra="(prop as any).description || undefined"
          >
            <a-select
              v-if="(prop as any).enum"
              v-model="runParams[String(key)]"
              allow-clear
              :placeholder="`默认：${(prop as any).default ?? '—'}`"
            >
              <a-option v-for="opt in (prop as any).enum" :key="opt" :value="opt">{{ opt }}</a-option>
            </a-select>
            <a-input-number
              v-else-if="(prop as any).type === 'integer' || (prop as any).type === 'number'"
              v-model="runParams[String(key)]"
              allow-clear
              :placeholder="`默认：${(prop as any).default ?? '—'}`"
              style="width:100%"
            />
            <a-input
              v-else
              v-model="runParams[String(key)]"
              allow-clear
              :placeholder="`默认：${(prop as any).default ?? '—'}`"
            />
          </a-form-item>
        </template>
      </a-form>
      <a-empty v-else description="该模板无可覆盖参数，将直接以默认配置触发" />
    </a-modal>

    <!-- 升级对话框 -->
    <a-modal
      v-model:visible="upgradeVisible"
      :title="`升级 · ${upgradeTarget?.instanceName}`"
      width="520px"
      :ok-loading="upgradeLoading"
      ok-text="确认升级"
      @ok="confirmUpgrade"
      @cancel="upgradeVisible = false"
    >
      <a-form :model="upgradeForm" layout="vertical">
        <a-form-item label="镜像">
          <a-space style="width:100%" fill>
            <a-input v-model="upgradeForm.image" placeholder="镜像地址，留空保持不变" allow-clear style="flex:1" />
            <a-button @click="openUpgradeImagePicker">选用构建镜像</a-button>
          </a-space>
        </a-form-item>
        <a-form-item label="副本数">
          <a-input-number v-model="upgradeForm.replicas" :min="1" :max="10" style="width:100%" />
        </a-form-item>
        <a-form-item label="备注">
          <a-textarea v-model="upgradeForm.remark" :rows="2" placeholder="备注信息（可选）" />
        </a-form-item>
      </a-form>
    </a-modal>

    <!-- 升级用镜像选取弹窗 -->
    <a-modal
      v-model:visible="upgradePickerVisible"
      title="选用构建镜像"
      :footer="false"
      width="780px"
      @open="loadUpgradePicker"
    >
      <a-input-search
        v-model="upgradePickerSearch"
        placeholder="搜索镜像名称或仓库路径"
        allow-clear
        style="margin-bottom:12px"
      />
      <div ref="upgradePickerScrollRef" class="picker-scroll-wrap" @scroll="onUpgradePickerScroll">
        <a-table
          :data="filteredUpgradePickerRows"
          :loading="upgradePickerLoading"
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
                <a-link :disabled="!record.fullImageReference" @click="selectUpgradeImage(record)">选用</a-link>
              </template>
            </a-table-column>
          </template>
        </a-table>
        <div class="picker-bottom-hint">
          <a-spin v-if="upgradePickerLoadingMore" size="small" /> <span v-if="upgradePickerLoadingMore">加载中…</span>
          <span v-else-if="!upgradePickerHasMore && upgradePickerRows.length > 0" class="text-muted">已全部加载（共 {{ upgradePickerRows.length }} 条）</span>
        </div>
      </div>
    </a-modal>

    <!-- 编辑向导（完整三步） -->
    <deploy-wizard
      v-model:visible="editWizardVisible"
      mode="edit"
      :template="editTemplate"
      :deployment-id="editTarget?.id"
      :initial-data="editDetail"
    />

    <!-- 删除确认 -->
    <a-modal
      v-model:visible="deleteConfirmVisible"
      title="确认删除"
      :ok-loading="deleteLoading"
      ok-status="danger"
      ok-text="确认删除"
      @ok="doDelete"
      @cancel="deleteConfirmVisible = false"
    >
      确认删除部署实例「{{ deleteTarget?.instanceName }}」及其 K8s 资源？此操作不可撤销。
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, watch, onMounted, onUnmounted, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { IconRefresh, IconMore, IconUpload } from '@arco-design/web-vue/es/icon'
import { deploymentApi, type Deployment, type DeploymentDetail, type PageResponse, type DeploymentMeta } from '../../api/deployment'
import { jobTaskApi, type JobTask, type JobTaskDetail, type JobExecution } from '../../api/jobTask'
import { templateApi, type AppTemplate } from '../../api/template'
import { buildPipelineApi, type BuildRunSummary } from '../../api/imageBuild'
import PageHeader from '../../components/common/PageHeader.vue'
import StatusBadge from '../../components/common/StatusBadge.vue'
import DeployWizard from '../../components/common/DeployWizard.vue'
import { formatTime } from '../../utils/k8sFormat'

const route = useRoute()
const router = useRouter()

const activeTab = ref<'service' | 'job'>('service')
const loading = ref(false)
const searchText = ref('')
const statusFilter = ref('')
const deploymentMeta = reactive<DeploymentMeta>({ statuses: [] })

// -- 服务实例 --
const tableData = ref<Deployment[]>([])
const pagination = reactive({ total: 0, current: 1, pageSize: 20, showTotal: true, showPageSize: true })

// -- Job 任务 --
const jobTableData = ref<JobTask[]>([])
const jobPagination = reactive({ total: 0, current: 1, pageSize: 20, showTotal: true, showPageSize: true })
const jobDetailVisible = ref(false)
const selectedJob = ref<JobTask | null>(null)
const selectedJobDetail = ref<JobTaskDetail | null>(null)

// 手动触发弹窗
const runModalVisible = ref(false)
const runLoading = ref(false)
const runParams = ref<Record<string, unknown>>({})

const paramSchemaProperties = computed(() => {
  if (!selectedJobDetail.value?.paramSchema) return null
  try {
    return JSON.parse(selectedJobDetail.value.paramSchema).properties || null
  } catch {
    return null
  }
})

const paramSchemaRows = computed(() => {
  if (!paramSchemaProperties.value) return []
  let requiredKeys: string[] = []
  try {
    requiredKeys = JSON.parse(selectedJobDetail.value!.paramSchema!).required || []
  } catch { /* ignore */ }
  return Object.entries(paramSchemaProperties.value)
    .filter(([key]) => !['instanceName', 'namespace', '_resourceType'].includes(key))
    .map(([key, prop]) => {
      const p = prop as Record<string, unknown>
      return {
        key,
        title: (p.title as string) || key,
        type: (p.type as string) || '—',
        default: p.default !== undefined ? String(p.default) : '—',
        description: (p.description as string) || '—',
        required: requiredKeys.includes(key),
      }
    })
})

// ── 升级对话框 ────────────────────────────────────────────────────────────────

const upgradeVisible = ref(false)
const upgradeLoading = ref(false)
const upgradeTarget = ref<Deployment | null>(null)
const upgradeForm = ref({ image: '', replicas: 1, remark: '' })

// 升级镜像选取
const PICKER_PAGE_SIZE = 30

const upgradePickerVisible = ref(false)
const upgradePickerSearch = ref('')
const upgradePickerLoading = ref(false)
const upgradePickerLoadingMore = ref(false)
const upgradePickerRows = ref<BuildRunSummary[]>([])
const upgradePickerPage = ref(1)
const upgradePickerHasMore = ref(true)
const upgradePickerScrollRef = ref<HTMLElement | null>(null)

// 搜索由服务端处理（full_image_reference_like），无需客户端二次过滤
const filteredUpgradePickerRows = computed(() => upgradePickerRows.value)

function openUpgradeDialog(record: Deployment) {
  upgradeTarget.value = record
  // 尝试从 configJson 取当前镜像
  let currentImage = ''
  try {
    const detail = record as unknown as DeploymentDetail
    if (detail.configJson) {
      const cfg = JSON.parse(detail.configJson) as Record<string, unknown>
      currentImage = (cfg.image as string) || ''
    }
  } catch { /* ignore */ }
  upgradeForm.value = {
    image: currentImage,
    replicas: record.replicas || 1,
    remark: record.remark || '',
  }
  upgradeVisible.value = true
}

function openUpgradeImagePicker() {
  upgradePickerSearch.value = upgradeTarget.value?.instanceName ?? ''
  upgradePickerVisible.value = true
}

async function loadUpgradePicker() {
  upgradePickerPage.value = 1
  upgradePickerRows.value = []
  upgradePickerHasMore.value = true
  upgradePickerLoading.value = true
  try {
    const res = await buildPipelineApi.listSucceededRuns(1, PICKER_PAGE_SIZE, upgradePickerSearch.value)
    upgradePickerRows.value = res.items ?? []
    upgradePickerHasMore.value = (res.items?.length ?? 0) >= PICKER_PAGE_SIZE
    if (upgradePickerHasMore.value) upgradePickerPage.value = 2
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    upgradePickerLoading.value = false
    await nextTick()
    upgradePickerScrollRef.value?.scrollTo(0, 0)
  }
}

async function fetchMoreUpgradePicker() {
  if (upgradePickerLoadingMore.value || !upgradePickerHasMore.value) return
  upgradePickerLoadingMore.value = true
  try {
    const res = await buildPipelineApi.listSucceededRuns(upgradePickerPage.value, PICKER_PAGE_SIZE, upgradePickerSearch.value)
    const items = res.items ?? []
    upgradePickerRows.value = [...upgradePickerRows.value, ...items]
    upgradePickerHasMore.value = items.length >= PICKER_PAGE_SIZE
    if (upgradePickerHasMore.value) upgradePickerPage.value++
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    upgradePickerLoadingMore.value = false
  }
}

function onUpgradePickerScroll(e: Event) {
  const el = e.target as HTMLElement
  if (el.scrollHeight - el.scrollTop - el.clientHeight < 80) {
    fetchMoreUpgradePicker()
  }
}

// 搜索词变化时防抖重载（服务端过滤镜像路径）
let upgradePickerSearchTimer: ReturnType<typeof setTimeout> | null = null
watch(upgradePickerSearch, () => {
  if (!upgradePickerVisible.value) return
  if (upgradePickerSearchTimer) clearTimeout(upgradePickerSearchTimer)
  upgradePickerSearchTimer = setTimeout(() => { loadUpgradePicker() }, 400)
})
onUnmounted(() => { if (upgradePickerSearchTimer) clearTimeout(upgradePickerSearchTimer) })

function selectUpgradeImage(row: BuildRunSummary) {
  const ref = row.fullImageReference
  if (!ref) return
  upgradeForm.value.image = ref
  upgradePickerVisible.value = false
  Message.success('已选用镜像')
}

async function confirmUpgrade() {
  if (!upgradeTarget.value) return
  upgradeLoading.value = true
  try {
    // 获取当前完整 config，在其上合并变更
    const detail = await deploymentApi.getById(upgradeTarget.value.id) as DeploymentDetail
    let config: Record<string, unknown> = {}
    try { config = JSON.parse(detail.configJson) as Record<string, unknown> } catch { /* ignore */ }

    if (upgradeForm.value.image.trim()) {
      config.image = upgradeForm.value.image.trim()
    }

    await deploymentApi.applyConfig(upgradeTarget.value.id, {
      instanceName: detail.instanceName,
      namespace: detail.namespace || 'platform',
      templateKey: detail.templateKey,
      replicas: upgradeForm.value.replicas,
      nodeName: detail.nodeName || undefined,
      remark: upgradeForm.value.remark || undefined,
      config,
    })
    Message.success('升级成功，K8s 资源已应用')
    upgradeVisible.value = false
    loadServicePage()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    upgradeLoading.value = false
  }
}

// ── 编辑向导 ──────────────────────────────────────────────────────────────────

const editWizardVisible = ref(false)
const editTarget = ref<Deployment | null>(null)
const editTemplate = ref<AppTemplate | null>(null)
const editDetail = ref<DeploymentDetail | null>(null)

async function openEditWizard(record: Deployment) {
  editTarget.value = record
  editDetail.value = null
  editTemplate.value = null
  editWizardVisible.value = true
  // 并行加载详情 + 模板
  try {
    const [detail, tmpl] = await Promise.all([
      deploymentApi.getById(record.id) as Promise<DeploymentDetail>,
      templateApi.getByKey(record.templateKey) as Promise<AppTemplate>,
    ])
    editDetail.value = detail
    editTemplate.value = tmpl
  } catch (err: unknown) {
    Message.error('加载编辑数据失败: ' + (err instanceof Error ? err.message : String(err)))
    editWizardVisible.value = false
  }
}

// ── 删除确认 ──────────────────────────────────────────────────────────────────

const deleteConfirmVisible = ref(false)
const deleteLoading = ref(false)
const deleteTarget = ref<Deployment | null>(null)

function confirmDelete(record: Deployment) {
  deleteTarget.value = record
  deleteConfirmVisible.value = true
}

async function doDelete() {
  if (!deleteTarget.value) return
  deleteLoading.value = true
  try {
    await deploymentApi.delete(deleteTarget.value.id)
    Message.success('删除成功')
    deleteConfirmVisible.value = false
    loadServicePage()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    deleteLoading.value = false
  }
}

// ── 表格列定义 ────────────────────────────────────────────────────────────────

const serviceColumns = [
  { title: '实例名称', slotName: 'instanceName', width: 180 },
  { title: '命名空间', dataIndex: 'namespace', width: 120 },
  { title: '模板', dataIndex: 'templateName', slotName: 'templateName', width: 140 },
  { title: '状态', slotName: 'status', width: 110 },
  { title: 'CPU 限制', dataIndex: 'cpuLimit', width: 100 },
  { title: '内存限制', dataIndex: 'memoryLimit', width: 100 },
  { title: 'GPU', dataIndex: 'gpuCount', width: 70 },
  { title: '副本数', dataIndex: 'replicas', width: 80 },
  { title: '创建时间', slotName: 'createdAt', width: 175 },
  { title: '操作', slotName: 'action', width: 140 },
]

const jobColumns = [
  { title: '任务名称', dataIndex: 'instanceName', width: 180 },
  { title: '命名空间', dataIndex: 'namespace', width: 120 },
  { title: '模板', dataIndex: 'templateName', slotName: 'jobTemplateName', width: 140 },
  { title: '最近执行状态', slotName: 'lastStatus', width: 120 },
  { title: '执行次数', dataIndex: 'executionCount', width: 90 },
  { title: '创建时间', slotName: 'jobCreatedAt', width: 175 },
  { title: '操作', slotName: 'jobAction', width: 180 },
]

const executionColumns = [
  { title: 'Job 名称', dataIndex: 'jobName', ellipsis: true },
  { title: '状态', slotName: 'execStatus', width: 100 },
  { title: '开始时间', dataIndex: 'startedAt', width: 160 },
  { title: '完成时间', dataIndex: 'completedAt', width: 160 },
  { title: '操作', slotName: 'execAction', width: 90 },
]

const paramColumns = [
  { title: '参数名', dataIndex: 'key', width: 140 },
  { title: '显示名', dataIndex: 'title', width: 120 },
  { title: '类型', dataIndex: 'type', width: 80 },
  { title: '默认值', dataIndex: 'default', width: 120 },
  { title: '是否必填', slotName: 'required', width: 90 },
  { title: '说明', dataIndex: 'description', ellipsis: true },
]

// ── 工具函数 ──────────────────────────────────────────────────────────────────

function execStatusColor(status: string): string {
  const map: Record<string, string> = {
    Running: 'arcoblue',
    Completed: 'green',
    Failed: 'red',
    Unknown: 'gray',
  }
  return map[status] || 'gray'
}

function onTabChange() {
  searchText.value = ''
  statusFilter.value = ''
  pagination.current = 1
  jobPagination.current = 1
  loadPage()
}

// ── 数据加载 ──────────────────────────────────────────────────────────────────

async function loadPage() {
  if (activeTab.value === 'service') {
    await loadServicePage()
  } else {
    await loadJobPage()
  }
}

async function loadServicePage() {
  loading.value = true
  try {
    const params: Record<string, unknown> = {
      page: pagination.current,
      size: pagination.pageSize,
      orderBy: 'created_at',
      orderDirection: 'desc',
      instance_type_eq: 'SERVICE',
    }
    if (searchText.value) params.instance_name_like = searchText.value
    if (statusFilter.value) params.status_eq = statusFilter.value
    const res = await deploymentApi.getPage(params) as PageResponse<Deployment>
    tableData.value = res.items
    pagination.total = res.pagination.totalItems
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    Message.error('加载失败: ' + (e.message || String(err)) + (e.details ? ` (${e.details})` : ''))
  } finally {
    loading.value = false
  }
}

async function loadJobPage() {
  loading.value = true
  try {
    const params: Record<string, unknown> = {
      page: jobPagination.current,
      size: jobPagination.pageSize,
    }
    if (searchText.value) params.instance_name_like = searchText.value
    const res = await jobTaskApi.getPage(params) as PageResponse<JobTask>
    jobTableData.value = res.items
    jobPagination.total = res.pagination.totalItems
  } catch (err: unknown) {
    Message.error('加载失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    loading.value = false
  }
}

function handlePageChange(page: number) { pagination.current = page; loadServicePage() }
function handlePageSizeChange(size: number) { pagination.pageSize = size; pagination.current = 1; loadServicePage() }
function handleJobPageChange(page: number) { jobPagination.current = page; loadJobPage() }
function handleJobPageSizeChange(size: number) { jobPagination.pageSize = size; jobPagination.current = 1; loadJobPage() }

function viewDetail(record: Deployment) { router.push(`/deployments/${record.id}`) }

function openTerminal(record: Deployment) { router.push(`/deployments/${record.id}/terminal`) }

async function handleRestart(record: Deployment) {
  try { await deploymentApi.restart(record.id); Message.success('重启指令已发送') }
  catch (err: unknown) { Message.error(err instanceof Error ? err.message : String(err)) }
}

async function viewJobDetail(record: JobTask) {
  selectedJob.value = record
  selectedJobDetail.value = null
  jobDetailVisible.value = true
  try {
    selectedJobDetail.value = await jobTaskApi.getById(record.id) as JobTaskDetail
  } catch (err: unknown) {
    Message.error('加载详情失败: ' + (err instanceof Error ? err.message : String(err)))
  }
}

async function handleRunJob(record: JobTask) {
  try {
    await jobTaskApi.run(record.id)
    Message.success('已触发执行，可在详情中查看执行记录')
    loadJobPage()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

function openRunModal() {
  runParams.value = {}
  runModalVisible.value = true
}

async function confirmRun() {
  if (!selectedJobDetail.value) return
  runLoading.value = true
  try {
    const input = Object.fromEntries(
      Object.entries(runParams.value).filter(([, v]) => v !== null && v !== undefined && v !== ''),
    )
    await jobTaskApi.run(selectedJobDetail.value.id, { input: Object.keys(input).length ? input : undefined })
    Message.success('已触发执行')
    runModalVisible.value = false
    selectedJobDetail.value = await jobTaskApi.getById(selectedJobDetail.value.id) as JobTaskDetail
    loadJobPage()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    runLoading.value = false
  }
}

async function handleDeleteJob(record: JobTask) {
  try { await jobTaskApi.delete(record.id); Message.success('删除成功'); loadJobPage() }
  catch (err: unknown) { Message.error(err instanceof Error ? err.message : String(err)) }
}

async function syncExecStatus(record: JobExecution) {
  try {
    const newStatus = await jobTaskApi.syncStatus(record.id) as string
    record.status = newStatus
    Message.success(`状态已更新: ${newStatus}`)
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

let searchDebounceTimer: ReturnType<typeof setTimeout>
watch([searchText, statusFilter], () => {
  clearTimeout(searchDebounceTimer)
  searchDebounceTimer = setTimeout(() => {
    pagination.current = 1
    jobPagination.current = 1
    loadPage()
  }, 300)
})

async function loadDeploymentMeta() {
  try {
    const meta = await deploymentApi.getMeta() as DeploymentMeta
    deploymentMeta.statuses = meta.statuses || []
  } catch (err: unknown) {
    console.warn('加载部署元数据失败:', err)
  }
}

onMounted(() => {
  if (route.query.tab === 'job') {
    activeTab.value = 'job'
  }
  loadDeploymentMeta()
  loadPage()
})
</script>

<style scoped>
.deployment-page { min-height: 100%; }

.mono {
  font-family: 'Menlo', 'Consolas', monospace;
  font-size: 12px;
}

:deep(.danger-option) {
  color: rgb(var(--danger-6));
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
