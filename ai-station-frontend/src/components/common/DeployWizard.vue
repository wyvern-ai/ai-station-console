<template>
  <!-- 主向导 Modal -->
  <a-modal
    v-model:visible="innerVisible"
    :title="modalTitle"
    width="800px"
    :footer="false"
    :body-style="{ maxHeight: 'calc(85vh - 110px)', overflowY: 'auto', overflowX: 'hidden', paddingRight: '16px' }"
    @cancel="handleCancel"
    @open="onModalOpen"
  >
    <!-- 步骤条 -->
    <a-steps :current="currentStep + 1" size="small" style="margin-bottom: 24px">
      <a-step v-for="(title, idx) in wizardStepTitles" :key="`${title}-${idx}`" :title="title" />
    </a-steps>

    <!-- Step 0：基础配置 -->
    <template v-if="currentStep === 0">
      <a-form :model="deployForm" layout="vertical">
        <a-form-item label="实例名称" required>
          <a-input
            v-model="deployForm.instanceName"
            placeholder="小写字母、数字和连字符，如 my-ai-service"
            :disabled="props.mode === 'edit'"
          />
        </a-form-item>
        <a-form-item label="命名空间" required>
          <a-select
            v-model="deployForm.namespace"
            placeholder="请选择命名空间"
            :loading="namespacesLoading"
            :disabled="props.mode === 'edit'"
            allow-search
          >
            <a-option v-for="ns in availableNamespaces" :key="ns.name" :value="ns.name">
              {{ ns.name }}
              <a-tag v-if="ns.phase !== 'Active'" size="small" color="orange" style="margin-left:6px">
                {{ ns.phase }}
              </a-tag>
            </a-option>
          </a-select>
        </a-form-item>
        <a-divider>模板配置参数</a-divider>
        <template v-if="schemaProperties">
          <template v-for="(prop, key) in schemaProperties" :key="key">
            <a-form-item
              v-if="!['instanceName','namespace','replicas','nodeName','cpuLimit','memoryLimit','gpuCount','remark'].includes(String(key))"
              :label="(prop as any).title || key"
              :required="schemaRequired.includes(String(key)) && !isPasswordKey(String(key))"
              :extra="isPasswordKey(String(key))
                ? '留空则部署时自动生成安全随机密码'
                : ((prop as any).description && (prop as any).description !== String((prop as any).default ?? '')
                    ? (prop as any).description : undefined)"
            >
              <a-select
                v-if="(prop as any).enum"
                v-model="deployForm.config[key]"
                :placeholder="`请选择 ${(prop as any).title || key}`"
              >
                <a-option v-for="opt in (prop as any).enum" :key="opt" :value="opt">{{ opt }}</a-option>
              </a-select>
              <a-input-number
                v-else-if="(prop as any).type === 'integer' || (prop as any).type === 'number'"
                v-model="deployForm.config[key]"
                :min="(prop as any).minimum"
                :max="(prop as any).maximum"
                :placeholder="String((prop as any).default ?? '')"
                style="width:100%"
              />
              <a-space v-else-if="String(key) === 'image'" style="width:100%" fill>
                <a-input
                  v-model="deployForm.config[key]"
                  :placeholder="String((prop as any).default ?? '')"
                  allow-clear
                  style="flex:1"
                />
                <a-button @click="openImagePicker(String(key))">选用构建镜像</a-button>
              </a-space>
              <a-space v-else-if="isPasswordKey(String(key))" style="width:100%" fill>
                <a-input-password
                  v-model="deployForm.config[key]"
                  placeholder="留空自动生成"
                  allow-clear
                  style="flex:1"
                />
                <a-button @click="deployForm.config[key] = generatePassword()">生成密码</a-button>
              </a-space>
              <a-input
                v-else
                v-model="deployForm.config[key]"
                :placeholder="String((prop as any).default ?? '')"
              />
            </a-form-item>
          </template>
        </template>
        <a-form-item label="备注">
          <a-textarea v-model="deployForm.remark" :rows="2" placeholder="备注信息（可选）" />
        </a-form-item>
      </a-form>
      <div class="wizard-footer">
        <a-button @click="handleCancel">取消</a-button>
        <a-button
          type="primary"
          @click="goStep(1)"
          :disabled="!deployForm.instanceName.trim() || !deployForm.namespace.trim() || !step0ConfigValid"
        >
          下一步
        </a-button>
      </div>
    </template>

    <!-- Step 1：资源配置（仅常驻服务） -->
    <template v-else-if="currentStep === 1 && effectiveWorkloadType === 'service'">
      <a-form :model="deployForm" layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="副本数">
              <a-input-number v-model="deployForm.replicas" :min="1" :max="10" style="width:100%" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="GPU 数量">
              <a-input-number v-model="deployForm.gpuCount" :min="0" :max="8" style="width:100%" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="CPU 限制" extra="单位：m（毫核），1000m = 1核，如 500m = 0.5核">
              <a-input v-model="deployForm.cpuLimit" :placeholder="resourceCpuLimitPlaceholder" />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="内存限制" extra="单位：Mi（兆字节）或 Gi（吉字节），1Gi = 1024Mi">
              <a-input v-model="deployForm.memoryLimit" :placeholder="resourceMemoryLimitPlaceholder" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item label="指定部署节点（可选，留空自动调度）">
          <a-select
            v-model="deployForm.nodeName"
            placeholder="从节点列表选择，或留空自动分配"
            allow-clear
            :loading="nodesLoading"
          >
            <a-option
              v-for="n in availableNodes"
              :key="(n.name as string)"
              :value="(n.name as string)"
            >
              {{ n.name }}（{{ n.status === 'Ready' ? '就绪' : '异常' }}）
            </a-option>
          </a-select>
        </a-form-item>
      </a-form>
      <div class="wizard-footer">
        <a-button @click="goStep(0)">上一步</a-button>
        <a-button type="primary" :loading="previewLoading" @click="goStep(2)">
          下一步
        </a-button>
      </div>
    </template>

    <!-- 最后一步：预览 & 确认 -->
    <template v-else-if="isPreviewStep">
      <a-alert v-if="effectiveWorkloadType === 'job'" type="info" style="margin-bottom:16px">
        <template #title>发布后不会立即启动 Pod</template>
        Job 任务以"按需触发"方式运行。发布成功后，可在「部署管理 → Job 任务」页面查看任务定义，并通过「手动触发」或调用 API 启动执行。
      </a-alert>
      <a-row :gutter="16">
        <a-col :span="10">
          <a-card title="配置摘要" size="small">
            <a-descriptions :column="1" size="small">
              <a-descriptions-item label="实例名称">{{ deployForm.instanceName }}</a-descriptions-item>
              <a-descriptions-item label="命名空间">{{ deployForm.namespace || 'platform' }}</a-descriptions-item>
              <template v-if="effectiveWorkloadType === 'service'">
                <a-descriptions-item label="副本数">{{ deployForm.replicas }}</a-descriptions-item>
                <a-descriptions-item label="CPU 限制">{{ summaryCpuLimitDisplay }}</a-descriptions-item>
                <a-descriptions-item label="内存限制">{{ summaryMemoryLimitDisplay }}</a-descriptions-item>
                <a-descriptions-item label="GPU 数量">{{ deployForm.gpuCount }}</a-descriptions-item>
                <a-descriptions-item label="部署节点">{{ deployForm.nodeName || '自动调度' }}</a-descriptions-item>
              </template>
              <a-descriptions-item label="任务类型">
                {{ effectiveWorkloadType === 'job' ? 'Job 任务（按需触发）' : '常驻服务' }}
              </a-descriptions-item>
            </a-descriptions>
          </a-card>
        </a-col>
        <a-col :span="14">
          <a-card size="small">
            <template #title>
              <span>YAML 预览</span>
              <span class="yaml-card-title-hint">
                {{
                  effectiveWorkloadType === 'service'
                    ? '（可编辑后确认部署）'
                    : '（可编辑；发布写入库，触发/API 执行时按此清单创建 Job）'
                }}
              </span>
            </template>
            <div class="yaml-preview-box">
              <a-spin v-if="previewLoading" style="width:100%;text-align:center;padding:40px 0" />
              <template v-else-if="previewYaml">
                <yaml-code-editor ref="previewYamlEditorRef" v-model="previewYaml" height="420px" />
                <p v-if="effectiveWorkloadType === 'job'" class="yaml-preview-footnote">
                  发布时保存当前 YAML；手动触发或外部调用执行接口时，将按此清单应用集群（每次执行的 Job 名称会自动加唯一后缀）。
                </p>
              </template>
              <a-empty v-else description="预览生成失败" />
            </div>
          </a-card>
        </a-col>
      </a-row>
      <div class="wizard-footer">
        <a-button @click="goStep(effectiveWorkloadType === 'job' ? 0 : 1)">上一步</a-button>
        <a-button type="primary" :loading="submitting" @click="handleSubmit">
          {{ submitButtonText }}
        </a-button>
      </div>
    </template>
  </a-modal>

  <!-- 镜像选取弹窗 -->
  <a-modal
    v-model:visible="imagePickerVisible"
    title="选用构建镜像"
    :footer="false"
    width="780px"
    @open="loadImagePicker"
  >
    <a-input-search
      v-model="imagePickerSearch"
      placeholder="搜索镜像名称或仓库路径"
      allow-clear
      style="margin-bottom:12px"
    />
    <div ref="imagePickerScrollRef" class="picker-scroll-wrap" @scroll="onImagePickerScroll">
      <a-table
        :data="filteredPickerRows"
        :loading="imagePickerLoading"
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
              <span class="mono" style="font-size:12px">{{ record.fullImageReference || '—' }}</span>
            </template>
          </a-table-column>
          <a-table-column title="完成时间" :width="180">
            <template #cell="{ record }">{{ formatTime(record.finishedAt) }}</template>
          </a-table-column>
          <a-table-column title="" :width="70" align="center">
            <template #cell="{ record }">
              <a-link :disabled="!record.fullImageReference" @click="selectPickerImage(record)">选用</a-link>
            </template>
          </a-table-column>
        </template>
      </a-table>
      <div class="picker-bottom-hint">
        <a-spin v-if="imagePickerLoadingMore" size="small" /> <span v-if="imagePickerLoadingMore">加载中…</span>
        <span v-else-if="!imagePickerHasMore && imagePickerRows.length > 0" class="text-muted">已全部加载（共 {{ imagePickerRows.length }} 条）</span>
      </div>
    </div>
  </a-modal>
</template>

<script setup lang="ts">
import { ref, computed, watch, nextTick, onUnmounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import { useRouter } from 'vue-router'
import { deploymentApi, type DeploymentDetail } from '../../api/deployment'
import { buildPipelineApi, type BuildRunSummary } from '../../api/imageBuild'
import { jobTaskApi } from '../../api/jobTask'
import { monitorApi, namespaceApi, type NodeInfo, type NamespaceInfo } from '../../api/monitor'
import YamlCodeEditor from './YamlCodeEditor.vue'
import { formatTime } from '../../utils/k8sFormat'
import type { AppTemplate } from '../../api/template'

// ── Props & Emits ────────────────────────────────────────────────────────────

interface Props {
  /** 控制 Modal 显隐 */
  visible: boolean
  /** create=从应用市场新建；edit=从部署管理编辑已有实例 */
  mode: 'create' | 'edit'
  /** 模板（含 schemaJson），两种模式均需传入 */
  template: AppTemplate | null
  /** 工作负载类型；edit 模式下会从 template.resourceType 自动推导 */
  workloadType?: 'service' | 'job'
  /** edit 模式：要更新的部署实例 ID */
  deploymentId?: number
  /** edit 模式：已有实例数据，用于回填表单 */
  initialData?: DeploymentDetail | null
}

const props = withDefaults(defineProps<Props>(), {
  workloadType: 'service',
  deploymentId: undefined,
  initialData: null,
})

const emit = defineEmits<{
  'update:visible': [val: boolean]
  /** 操作成功；新建时返回新 id，编辑时返回原 id */
  success: [id?: number]
}>()

const router = useRouter()

// ── 内部可见态（v-model 代理） ───────────────────────────────────────────────

const innerVisible = computed({
  get: () => props.visible,
  set: (v) => emit('update:visible', v),
})

// ── 核心推导 ─────────────────────────────────────────────────────────────────

/** edit 模式自动从 resourceType 推导；create 模式使用 prop */
const effectiveWorkloadType = computed<'service' | 'job'>(() => {
  if (props.mode === 'edit') {
    return props.template?.resourceType === 'Job' ? 'job' : 'service'
  }
  return props.workloadType ?? 'service'
})

const modalTitle = computed(() => {
  const name = props.template?.name ?? ''
  if (props.mode === 'edit') return `编辑部署 · ${name}`
  return effectiveWorkloadType.value === 'job' ? `发布 Job 任务 · ${name}` : `部署 ${name}`
})

const submitButtonText = computed(() => {
  if (props.mode === 'edit') return '确认更新'
  return effectiveWorkloadType.value === 'job' ? '确认发布' : '确认部署'
})

// ── 步骤 ──────────────────────────────────────────────────────────────────────

const currentStep = ref(0)

const wizardStepTitles = computed(() =>
  effectiveWorkloadType.value === 'service'
    ? ['基础配置', '资源配置', '预览确认']
    : ['基础配置', '预览确认'],
)

const isPreviewStep = computed(() =>
  effectiveWorkloadType.value === 'job' ? currentStep.value === 1 : currentStep.value === 2,
)

// ── 表单数据 ──────────────────────────────────────────────────────────────────

const deployForm = ref({
  instanceName: '',
  namespace: 'platform',
  replicas: 1,
  gpuCount: 0,
  cpuLimit: '',
  memoryLimit: '',
  nodeName: '',
  remark: '',
  config: {} as Record<string, unknown>,
})

// ── Schema ────────────────────────────────────────────────────────────────────

const schemaProperties = computed(() => {
  if (!props.template?.schemaJson) return null
  try {
    return JSON.parse(props.template.schemaJson).properties || null
  } catch {
    return null
  }
})

const schemaRequired = computed<string[]>(() => {
  if (!props.template?.schemaJson) return []
  try {
    const s = JSON.parse(props.template.schemaJson)
    return Array.isArray(s.required) ? s.required : []
  } catch {
    return []
  }
})

const step0ConfigValid = computed(() => {
  const required = schemaRequired.value
  const props_ = schemaProperties.value
  const config = deployForm.value.config
  const skip = ['instanceName', 'namespace', 'replicas', 'nodeName', 'cpuLimit', 'memoryLimit', 'gpuCount', 'remark']
  for (const key of required) {
    if (skip.includes(key) || isPasswordKey(key)) continue
    const prop = props_?.[key] as Record<string, unknown> | undefined
    if (prop?.default !== undefined && prop.default !== '') continue
    const val = config[key]
    if (val === undefined || val === null || String(val).trim() === '') return false
  }
  return true
})

function schemaPropertyDefault(key: string): string | null {
  const props_ = schemaProperties.value
  if (!props_) return null
  const p = props_[key] as Record<string, unknown> | undefined
  if (!p || p.default === undefined || p.default === null) return null
  return String(p.default)
}

const resourceCpuLimitPlaceholder = computed(() => {
  const d = schemaPropertyDefault('cpuLimit')
  return d != null ? `留空采用模板默认：${d}` : '不填则使用模板默认值'
})

const resourceMemoryLimitPlaceholder = computed(() => {
  const d = schemaPropertyDefault('memoryLimit')
  return d != null ? `留空采用模板默认：${d}` : '不填则使用模板默认值'
})

const summaryCpuLimitDisplay = computed(() => {
  const v = deployForm.value.cpuLimit?.trim()
  if (v) return v
  const d = schemaPropertyDefault('cpuLimit')
  return d != null ? `${d}（模板默认）` : '默认'
})

const summaryMemoryLimitDisplay = computed(() => {
  const v = deployForm.value.memoryLimit?.trim()
  if (v) return v
  const d = schemaPropertyDefault('memoryLimit')
  return d != null ? `${d}（模板默认）` : '默认'
})

// ── 命名空间 & 节点 ───────────────────────────────────────────────────────────

const namespacesLoading = ref(false)
const availableNamespaces = ref<NamespaceInfo[]>([])
const nodesLoading = ref(false)
const availableNodes = ref<NodeInfo[]>([])

async function loadNamespaces() {
  namespacesLoading.value = true
  try {
    availableNamespaces.value = await namespaceApi.list()
  } catch {
    availableNamespaces.value = []
  } finally {
    namespacesLoading.value = false
  }
}

async function loadNodes() {
  nodesLoading.value = true
  try {
    availableNodes.value = await monitorApi.listNodes()
  } catch {
    availableNodes.value = []
  } finally {
    nodesLoading.value = false
  }
}

// ── 镜像选取 ──────────────────────────────────────────────────────────────────

const PICKER_PAGE_SIZE = 30

const imagePickerVisible = ref(false)
const imagePickerFieldKey = ref('')
const imagePickerSearch = ref('')
const imagePickerLoading = ref(false)
const imagePickerLoadingMore = ref(false)
const imagePickerRows = ref<BuildRunSummary[]>([])
const imagePickerPage = ref(1)
const imagePickerHasMore = ref(true)
const imagePickerScrollRef = ref<HTMLElement | null>(null)

// 搜索由服务端处理（full_image_reference_like），无需客户端二次过滤
const filteredPickerRows = computed(() => imagePickerRows.value)

function openImagePicker(key: string) {
  imagePickerFieldKey.value = key
  imagePickerSearch.value = deployForm.value.instanceName.trim()
  imagePickerVisible.value = true
}

async function loadImagePicker() {
  imagePickerPage.value = 1
  imagePickerRows.value = []
  imagePickerHasMore.value = true
  imagePickerLoading.value = true
  try {
    const res = await buildPipelineApi.listSucceededRuns(1, PICKER_PAGE_SIZE, imagePickerSearch.value)
    imagePickerRows.value = res.items ?? []
    imagePickerHasMore.value = (res.items?.length ?? 0) >= PICKER_PAGE_SIZE
    if (imagePickerHasMore.value) imagePickerPage.value = 2
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    imagePickerLoading.value = false
    await nextTick()
    imagePickerScrollRef.value?.scrollTo(0, 0)
  }
}

async function fetchMoreImagePicker() {
  if (imagePickerLoadingMore.value || !imagePickerHasMore.value) return
  imagePickerLoadingMore.value = true
  try {
    const res = await buildPipelineApi.listSucceededRuns(imagePickerPage.value, PICKER_PAGE_SIZE, imagePickerSearch.value)
    const items = res.items ?? []
    imagePickerRows.value = [...imagePickerRows.value, ...items]
    imagePickerHasMore.value = items.length >= PICKER_PAGE_SIZE
    if (imagePickerHasMore.value) imagePickerPage.value++
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    imagePickerLoadingMore.value = false
  }
}

function onImagePickerScroll(e: Event) {
  const el = e.target as HTMLElement
  if (el.scrollHeight - el.scrollTop - el.clientHeight < 80) {
    fetchMoreImagePicker()
  }
}

// 搜索词变化时防抖重载（服务端过滤镜像路径）
let imagePickerSearchTimer: ReturnType<typeof setTimeout> | null = null
watch(imagePickerSearch, () => {
  if (!imagePickerVisible.value) return
  if (imagePickerSearchTimer) clearTimeout(imagePickerSearchTimer)
  imagePickerSearchTimer = setTimeout(() => { loadImagePicker() }, 400)
})
onUnmounted(() => { if (imagePickerSearchTimer) clearTimeout(imagePickerSearchTimer) })

function selectPickerImage(row: BuildRunSummary) {
  const ref = row.fullImageReference
  if (!ref) return
  deployForm.value.config[imagePickerFieldKey.value] = ref
  imagePickerVisible.value = false
  Message.success('已选用镜像')
}

// ── 密码工具 ──────────────────────────────────────────────────────────────────

const PASSWORD_CHARS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789'

function generatePassword(length = 16): string {
  const arr = new Uint8Array(length)
  crypto.getRandomValues(arr)
  return Array.from(arr).map(b => PASSWORD_CHARS[b % PASSWORD_CHARS.length]).join('')
}

function isPasswordKey(key: string): boolean {
  return key.toLowerCase().includes('password')
}

// ── YAML 预览 ─────────────────────────────────────────────────────────────────

const previewLoading = ref(false)
const previewYaml = ref('')
const previewYamlEditorRef = ref<InstanceType<typeof YamlCodeEditor> | null>(null)

async function generatePreview() {
  previewLoading.value = true
  previewYaml.value = ''
  try {
    const config: Record<string, unknown> = { ...deployForm.value.config }
    if (deployForm.value.cpuLimit) config.cpuLimit = deployForm.value.cpuLimit
    if (deployForm.value.memoryLimit) config.memoryLimit = deployForm.value.memoryLimit
    if (deployForm.value.gpuCount > 0) config.gpuCount = deployForm.value.gpuCount

    const yamlList = await deploymentApi.preview({
      instanceName: deployForm.value.instanceName,
      namespace: deployForm.value.namespace || 'platform',
      templateKey: props.template!.templateKey,
      replicas: deployForm.value.replicas,
      nodeName: deployForm.value.nodeName || undefined,
      config,
    }) as string[]
    previewYaml.value = yamlList.join('\n---\n')
  } catch (err: unknown) {
    Message.error('YAML 预览失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    previewLoading.value = false
  }
}

// ── 步骤跳转 ──────────────────────────────────────────────────────────────────

async function goStep(step: number) {
  const goingToPreview =
    (effectiveWorkloadType.value === 'job' && step === 1) ||
    (effectiveWorkloadType.value === 'service' && step === 2)
  if (goingToPreview) await generatePreview()
  currentStep.value = step
}

// ── 提交 ──────────────────────────────────────────────────────────────────────

const submitting = ref(false)

async function handleSubmit() {
  submitting.value = true
  try {
    const config: Record<string, unknown> = { ...deployForm.value.config }
    if (deployForm.value.cpuLimit) config.cpuLimit = deployForm.value.cpuLimit
    if (deployForm.value.memoryLimit) config.memoryLimit = deployForm.value.memoryLimit
    if (deployForm.value.gpuCount > 0) config.gpuCount = deployForm.value.gpuCount

    const yamlText = previewYaml.value.trim()
    if (!yamlText) {
      Message.warning('请先生成预览或检查 YAML 内容')
      return
    }

    if (props.mode === 'edit') {
      // 编辑模式：调用 applyConfig
      await deploymentApi.applyConfig(props.deploymentId!, {
        instanceName: deployForm.value.instanceName,
        namespace: deployForm.value.namespace || 'platform',
        templateKey: props.template!.templateKey,
        replicas: deployForm.value.replicas,
        nodeName: deployForm.value.nodeName || undefined,
        remark: deployForm.value.remark || undefined,
        config,
        manifestYaml: yamlText,
      })
      Message.success('更新成功，K8s 资源已应用')
      innerVisible.value = false
      emit('success', props.deploymentId)
    } else if (effectiveWorkloadType.value === 'job') {
      // 新建 Job
      await jobTaskApi.publish({
        instanceName: deployForm.value.instanceName,
        namespace: deployForm.value.namespace || 'platform',
        templateKey: props.template!.templateKey,
        remark: deployForm.value.remark || undefined,
        config,
        manifestYaml: yamlText,
      })
      Message.success('Job 任务发布成功，可在「部署管理 → Job 任务」中查看')
      innerVisible.value = false
      router.push('/deployments?tab=job')
      emit('success')
    } else {
      // 新建服务
      const result = await deploymentApi.deploy({
        instanceName: deployForm.value.instanceName,
        namespace: deployForm.value.namespace || 'platform',
        templateKey: props.template!.templateKey,
        replicas: deployForm.value.replicas,
        nodeName: deployForm.value.nodeName || undefined,
        remark: deployForm.value.remark || undefined,
        config,
        manifestYaml: yamlText,
      }) as { id: number }
      Message.success('部署成功，正在跳转到部署详情...')
      innerVisible.value = false
      router.push(`/deployments/${result.id}`)
      emit('success', result.id)
    }
  } catch (err: unknown) {
    const e = err as Error & { status?: number; code?: string }
    if (e.status === 409 && e.code === 'DEPLOY.1102') {
      // 仅新建时可能触发冲突，直接在这里提示
      Message.error(`「${deployForm.value.instanceName}」已在该命名空间下部署，请前往「部署管理」使用「升级」或「编辑」。`)
    } else {
      Message.error(e.message || '操作失败')
    }
  } finally {
    submitting.value = false
  }
}

// ── 表单初始化 ────────────────────────────────────────────────────────────────

/** 新建模式：从模板 schema 填充默认值 */
function initCreate() {
  deployForm.value = {
    instanceName: '',
    namespace: props.template?.defaultNamespace || 'platform',
    replicas: 1,
    gpuCount: 0,
    cpuLimit: '',
    memoryLimit: '',
    nodeName: '',
    remark: '',
    config: {},
  }
  if (props.template?.schemaJson) {
    try {
      const schema = JSON.parse(props.template.schemaJson)
      const schemaProps = schema.properties || {}
      const config: Record<string, unknown> = {}
      Object.entries(schemaProps).forEach(([key, prop]) => {
        const p = prop as Record<string, unknown>
        if (p.default !== undefined) config[key] = p.default
      })
      deployForm.value.config = config
      if (schemaProps.instanceName?.default) {
        deployForm.value.instanceName = String(schemaProps.instanceName.default)
      }
    } catch { /* ignore */ }
  }
}

/** 编辑模式：从已有实例数据回填 */
function initEdit(data: DeploymentDetail) {
  let configObj: Record<string, unknown> = {}
  try {
    configObj = JSON.parse(data.configJson) as Record<string, unknown>
  } catch { /* ignore */ }

  deployForm.value = {
    instanceName: data.instanceName,
    namespace: data.namespace || 'platform',
    replicas: data.replicas || (configObj.replicas as number) || 1,
    gpuCount: data.gpuCount ?? (configObj.gpuCount as number) ?? 0,
    cpuLimit: data.cpuLimit || (configObj.cpuLimit as string) || '',
    memoryLimit: data.memoryLimit || (configObj.memoryLimit as string) || '',
    nodeName: data.nodeName || (configObj.nodeName as string) || '',
    remark: data.remark || '',
    config: configObj,
  }
}

// ── Modal 生命周期 ────────────────────────────────────────────────────────────

function onModalOpen() {
  currentStep.value = 0
  previewYaml.value = ''
  if (props.mode === 'edit' && props.initialData) {
    initEdit(props.initialData)
  } else {
    initCreate()
  }
  loadNamespaces()
  if (effectiveWorkloadType.value === 'service') loadNodes()
}

function handleCancel() {
  innerVisible.value = false
}

// 当 initialData 在 Modal 已打开状态下变化时（异步加载完成）重新回填
watch(
  () => props.initialData,
  (data) => {
    if (props.visible && props.mode === 'edit' && data) {
      initEdit(data)
    }
  },
)
</script>

<style scoped>
.wizard-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 24px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border-2);
}

.yaml-card-title-hint {
  margin-left: 8px;
  font-size: 12px;
  font-weight: normal;
  color: var(--color-text-3);
}

.yaml-preview-box {
  min-height: 200px;
}

.yaml-preview-footnote {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--color-text-3);
  line-height: 1.5;
}

.mono {
  font-family: 'Menlo', 'Consolas', monospace;
  font-size: 12px;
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
