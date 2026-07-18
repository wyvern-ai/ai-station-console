<template>
  <div class="templates-page">
    <page-header title="模板管理">
      <template #actions>
        <a-input-search
          v-model="searchName"
          placeholder="按名称模糊搜索..."
          style="width: 220px"
        />
        <a-select
          v-model="statusFilter"
          placeholder="状态"
          allow-clear
          style="width: 120px"
        >
          <a-option v-for="opt in templateMeta.statuses" :key="opt.code" :value="opt.code">
            {{ opt.displayName }}
          </a-option>
        </a-select>
        <a-button type="primary" @click="openCreate">
          <template #icon><IconPlus /></template>
          新建模板
        </a-button>
        <a-button @click="loadPage">
          <template #icon><IconRefresh /></template>
          刷新
        </a-button>
      </template>
    </page-header>

    <a-alert type="info" style="margin-bottom: 16px">
      内置模板由安装包提供；若缺少某类应用，可在此新增自定义模板。模板使用统一 YAML 格式，包含
      <strong>schema</strong>（驱动前端表单）和 <strong>manifests</strong>（原生 K8s YAML，支持
      <code>{{ }}</code> 占位符变量）两个主要节。中间件模板可在 manifests 中创建 Secret 存放连接信息，
      供应用服务通过 <code>envFrom.secretRef</code> 注入。
    </a-alert>

    <a-tabs v-model:active-key="activeTab" @change="onTabChange">
      <a-tab-pane key="generic" title="通用模板">
        <template #title>
          通用模板
          <span v-if="genericCount > 0" class="tab-count">{{ genericCount }}</span>
        </template>
      </a-tab-pane>
      <a-tab-pane key="business" title="业务专属模板">
        <template #title>
          业务专属模板
          <span v-if="businessCount > 0" class="tab-count">{{ businessCount }}</span>
        </template>
      </a-tab-pane>
    </a-tabs>

    <a-table
      :columns="columns"
      :data="tableData"
      :loading="loading"
      :pagination="pagination"
      row-key="id"
      @page-change="handlePageChange"
      @page-size-change="handlePageSizeChange"
    >
      <template #category="{ record }">
        <a-tag :color="CATEGORY_COLOR[record.category] || 'gray'" size="small">
          {{ record.categoryDisplayName || record.category }}
        </a-tag>
      </template>
      <template #status="{ record }">
        <a-tag v-if="record.status === 'active'" color="green" size="small">启用</a-tag>
        <a-tag v-else color="gray" size="small">禁用</a-tag>
      </template>
      <template #action="{ record }">
        <a-space>
          <a-link @click="openEdit(record)">编辑</a-link>
          <a-link @click="openCopy(record)">复制</a-link>
          <a-link
            v-if="record.status === 'active'"
            @click="toggleStatus(record, 'inactive')"
          >
            禁用
          </a-link>
          <a-link
            v-else
            @click="toggleStatus(record, 'active')"
          >
            启用
          </a-link>
          <a-popconfirm
            title="确认删除此模板？"
            content="已部署的实例不受影响，但此后无法再从该模板创建新部署。"
            type="warning"
            ok-text="确认删除"
            :ok-button-props="{ status: 'danger' }"
            @ok="handleDelete(record)"
          >
            <a-link status="danger">删除</a-link>
          </a-popconfirm>
        </a-space>
      </template>
    </a-table>

    <!-- 新建 / 编辑 Drawer -->
    <a-drawer
      v-model:visible="drawerVisible"
      :title="drawerTitle"
      :width="960"
      :ok-loading="saving"
      unmount-on-close
      @open="yamlEditorRef?.init()"
      @before-ok="onDrawerBeforeOk"
      @cancel="drawerVisible = false"
    >
      <a-form ref="formRef" class="templates-drawer-form" :model="form" layout="vertical">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item
              field="templateKey"
              label="模板标识 templateKey"
              :rules="[{ required: true, message: '必填' }, { validator: validateTemplateKey }]"
            >
              <a-input
                v-model="form.templateKey"
                placeholder="小写字母、数字、连字符，如 my-service"
                :disabled="isEdit"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item field="name" label="显示名称" :rules="[{ required: true, message: '必填' }]">
              <a-input v-model="form.name" placeholder="应用展示名" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-row :gutter="16">
          <a-col :span="8">
            <a-form-item field="category" label="分类" :rules="[{ required: true, message: '必填' }]">
              <a-select v-model="form.category" placeholder="请选择分类" allow-search>
                <a-option v-for="opt in templateMeta.categories" :key="opt.code" :value="opt.code">
                  {{ opt.displayName }}
                </a-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item field="templateType" label="模板类型" :rules="[{ required: true, message: '必填' }]">
              <a-select v-model="form.templateType" placeholder="请选择类型">
                <a-option v-for="opt in templateMeta.templateTypes" :key="opt.code" :value="opt.code">
                  {{ opt.displayName }}
                </a-option>
              </a-select>
            </a-form-item>
          </a-col>
          <a-col :span="8">
            <a-form-item field="version" label="版本">
              <a-input v-model="form.version" placeholder="默认 1.0.0" />
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item field="description" label="描述">
          <a-textarea v-model="form.description" placeholder="可选" :auto-size="{ minRows: 2, maxRows: 3 }" />
        </a-form-item>
        <a-form-item field="icon" label="图标">
          <a-input v-model="form.icon" placeholder="路径或 URL，如 /icons/redis.svg（可选）" />
        </a-form-item>
        <a-form-item
          field="templateYaml"
          :content-flex="false"
          :rules="[{ required: true, message: '必填' }, { validator: validateYamlField }]"
        >
          <template #label>
            <span>统一模板 YAML</span>
            <a-tooltip :content="yamlHint" position="right">
              <span style="margin-left: 4px; color: var(--color-text-3); cursor: help">ⓘ</span>
            </a-tooltip>
          </template>
          <yaml-code-editor ref="yamlEditorRef" v-model="form.templateYaml" height="calc(100vh - 480px)" />
        </a-form-item>
      </a-form>
    </a-drawer>

    <!-- 复制模板弹窗 -->
    <a-modal
      v-model:visible="copyModalVisible"
      title="复制模板"
      :ok-loading="copying"
      @before-ok="onCopyBeforeOk"
      @cancel="copyModalVisible = false"
    >
      <a-alert type="info" style="margin-bottom: 16px">
        基于 <strong>{{ copySourceName }}</strong> 创建副本，复制后可独立编辑形成新模板。
      </a-alert>
      <a-form ref="copyFormRef" :model="copyForm" layout="vertical">
        <a-form-item
          field="templateKey"
          label="新模板标识 templateKey"
          :rules="[{ required: true, message: '必填' }, { validator: validateTemplateKey }]"
        >
          <a-input
            v-model="copyForm.templateKey"
            placeholder="小写字母、数字、连字符，如 my-service-prod"
          />
        </a-form-item>
        <a-form-item field="name" label="新模板名称" :rules="[{ required: true, message: '必填' }]">
          <a-input v-model="copyForm.name" placeholder="副本显示名称" />
        </a-form-item>
        <a-form-item
          field="templateType"
          label="模板类型"
          :rules="[{ required: true, message: '必填' }]"
          :extra="copyForm.templateType === 'generic'
            ? '适合作为可复用基础模板，其他业务可在此基础上再复制定制'
            : '专属某个服务的部署模板，参数预填好后可快速一键部署'"
        >
          <a-radio-group v-model="copyForm.templateType" type="button" style="white-space: nowrap">
            <a-radio value="generic" style="white-space: nowrap">通用模板</a-radio>
            <a-radio value="business" style="white-space: nowrap">业务专属</a-radio>
          </a-radio-group>
        </a-form-item>
      </a-form>
    </a-modal>

  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, watch, computed } from 'vue'
import { Message } from '@arco-design/web-vue'
import type { FormInstance } from '@arco-design/web-vue'
import { IconPlus, IconRefresh } from '@arco-design/web-vue/es/icon'
import {
  templateApi,
  type AppTemplate,
  type AppTemplateCreatePayload,
  type AppTemplateCopyPayload,
  type AppTemplateMeta,
} from '../../api/template'
import PageHeader from '../../components/common/PageHeader.vue'
import YamlCodeEditor from '../../components/common/YamlCodeEditor.vue'

const TEMPLATE_KEY_RE = /^[a-z0-9-]+$/

const yamlHint = `模板 YAML 三节结构：

metadata:
  resourceType: Deployment  # Deployment/StatefulSet/Job

schema:             # 驱动前端动态表单
  type: object
  required: [instanceName, image]
  properties:
    instanceName: {type: string, title: 实例名称}
    image: {type: string, title: 镜像}

manifests: |        # 原生 K8s YAML，{{ 变量名 }} 做占位符替换
  ---
  apiVersion: apps/v1
  kind: Deployment
  metadata:
    name: {{ instanceName }}
    namespace: {{ namespace }}`

const DEFAULT_TEMPLATE_YAML = `# 模板格式说明：
# - metadata.resourceType: Deployment / StatefulSet / Job
# - schema: JSON Schema，驱动前端动态表单
# - manifests: 原生 K8s YAML（多文档用 --- 分隔），{{ variableName }} 为占位符
#   占位符可引用所有 schema 中定义的字段，以及内置变量 instanceName / namespace / replicas / nodeName
# - 条件块：{{#if key}}...{{/if}} 仅在 key 非空时输出块内容
# 端口约定：容器内监听 8000，Service ClusterIP 对集群内暴露 3000，Ingress（Higress）对外路由

metadata:
  resourceType: Deployment

schema:
  type: object
  required:
    - instanceName
    - image
  properties:
    instanceName:
      type: string
      title: 实例名称
      description: 小写字母开头，仅含字母、数字和连字符
      default: "demo-service"
      pattern: "^[a-z][a-z0-9-]{0,49}$"
    image:
      type: string
      title: 镜像地址
    replicas:
      type: integer
      title: 副本数
      default: 1
      minimum: 1
    cpuLimit:
      type: string
      title: CPU 限制
      default: "500m"
    memoryLimit:
      type: string
      title: 内存限制
      default: "512Mi"
    nodeName:
      type: string
      title: 指定调度节点（可选）
    remark:
      type: string
      title: 备注

manifests: |
  ---
  apiVersion: apps/v1
  kind: Deployment
  metadata:
    name: {{ instanceName }}
    namespace: {{ namespace }}
    labels:
      app: {{ instanceName }}
      managed-by: ai-station
  spec:
    replicas: {{ replicas }}
    selector:
      matchLabels:
        app: {{ instanceName }}
    template:
      metadata:
        labels:
          app: {{ instanceName }}
          managed-by: ai-station
      spec:
        {{#if nodeName}}
        affinity:
          nodeAffinity:
            requiredDuringSchedulingIgnoredDuringExecution:
              nodeSelectorTerms:
                - matchExpressions:
                    - key: kubernetes.io/hostname
                      operator: In
                      values:
                        - {{ nodeName }}
        {{/if}}
        containers:
          - name: app
            image: {{ image }}
            ports:
              - name: http
                containerPort: 8000
                protocol: TCP
            resources:
              requests:
                cpu: 100m
                memory: 128Mi
              limits:
                cpu: {{ cpuLimit }}
                memory: {{ memoryLimit }}
  ---
  apiVersion: v1
  kind: Service
  metadata:
    name: {{ instanceName }}
    namespace: {{ namespace }}
    labels:
      app: {{ instanceName }}
      managed-by: ai-station
  spec:
    type: ClusterIP
    selector:
      app: {{ instanceName }}
    ports:
      - name: http
        port: 3000
        targetPort: 8000
        protocol: TCP
  ---
  apiVersion: networking.k8s.io/v1
  kind: Ingress
  metadata:
    name: {{ instanceName }}-ingress
    namespace: {{ namespace }}
    labels:
      app: {{ instanceName }}
      managed-by: ai-station
    annotations:
      nginx.ingress.kubernetes.io/rewrite-target: /$2
      nginx.ingress.kubernetes.io/proxy-body-size: "0"
  spec:
    ingressClassName: higress
    rules:
      - http:
          paths:
            - path: /{{ instanceName }}(/|$)(.*)
              pathType: Prefix
              backend:
                service:
                  name: {{ instanceName }}
                  port:
                    number: 3000
`

// ── 状态 ─────────────────────────────────────────────────────────────
const templateMeta = reactive<AppTemplateMeta>({ statuses: [], categories: [], templateTypes: [] })

const loading = ref(false)
const saving = ref(false)
const copying = ref(false)
const searchName = ref('')
const statusFilter = ref<string | undefined>(undefined)
const activeTab = ref<'generic' | 'business'>('generic')
const tableData = ref<AppTemplate[]>([])
const genericCount = ref(0)
const businessCount = ref(0)
const drawerVisible = ref(false)
const copyModalVisible = ref(false)
const isEdit = ref(false)
const editingId = ref<number | null>(null)
const copySourceId = ref<number | null>(null)
const copySourceName = ref('')
const formRef = ref<FormInstance>()
const copyFormRef = ref<FormInstance>()
const yamlEditorRef = ref<InstanceType<typeof YamlCodeEditor>>()


const pagination = reactive({
  total: 0,
  current: 1,
  pageSize: 20,
  showTotal: true,
  showPageSize: true,
})

const form = reactive({
  templateKey: '',
  name: '',
  category: '',
  templateType: 'business' as string,
  description: '',
  icon: '',
  version: '1.0.0',
  templateYaml: DEFAULT_TEMPLATE_YAML,
})

const copyForm = reactive({
  templateKey: '',
  name: '',
  templateType: 'business',
})

const drawerTitle = computed(() => (isEdit.value ? '编辑模板' : '新建模板'))

const CATEGORY_COLOR: Record<string, string> = {
  'middleware':  'green',
  'app-service': 'blue',
  'gateway':     'orange',
  'ai-job':      'purple',
  'batch-job':   'arcoblue',
}

const columns = [
  { title: '模板标识', dataIndex: 'templateKey', width: 160, ellipsis: true, tooltip: true },
  { title: '名称', dataIndex: 'name', width: 160, ellipsis: true, tooltip: true },
  { title: '分类', slotName: 'category', width: 120 },
  { title: '版本', dataIndex: 'version', width: 90 },
  { title: '状态', slotName: 'status', width: 88 },
  { title: '创建时间', dataIndex: 'createdAt', width: 170 },
  { title: '操作', slotName: 'action', width: 260, fixed: 'right' },
]

// ── 表单方法 ──────────────────────────────────────────────────────────
function resetForm() {
  form.templateKey = ''
  form.name = ''
  form.category = ''
  form.templateType = activeTab.value === 'generic' ? 'generic' : 'business'
  form.description = ''
  form.icon = ''
  form.version = '1.0.0'
  form.templateYaml = DEFAULT_TEMPLATE_YAML
}

function openCreate() {
  isEdit.value = false
  editingId.value = null
  resetForm()
  drawerVisible.value = true
}

async function openEdit(record: AppTemplate) {
  isEdit.value = true
  editingId.value = record.id
  loading.value = true
  try {
    const detail = await templateApi.getById(record.id)
    form.templateKey = detail.templateKey
    form.name = detail.name
    form.category = detail.category
    form.templateType = detail.templateType || 'business'
    form.description = detail.description || ''
    form.icon = detail.icon || ''
    form.version = detail.version || '1.0.0'
    form.templateYaml = detail.templateYaml || DEFAULT_TEMPLATE_YAML
    drawerVisible.value = true
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    loading.value = false
  }
}

function openCopy(record: AppTemplate) {
  copySourceId.value = record.id
  copySourceName.value = record.name
  copyForm.templateKey = `${record.templateKey}-copy`
  copyForm.name = `${record.name}（副本）`
  copyForm.templateType = 'business'
  copyModalVisible.value = true
}

function validateTemplateKey(value: string, cb: (error?: string) => void) {
  if (!value) { cb(); return }
  if (!TEMPLATE_KEY_RE.test(value)) { cb('仅允许小写字母、数字与连字符'); return }
  cb()
}

function validateYamlField(value: string, cb: (error?: string) => void) {
  if (!value || !value.trim()) { cb('必填'); return }
  if (!value.includes('schema:')) { cb('YAML 必须包含 schema: 节'); return }
  if (!value.includes('manifests:')) { cb('YAML 必须包含 manifests: 节（原生 K8s YAML 资源定义）'); return }
  cb()
}


/** 返回 true 关闭抽屉；false 保持打开（供 Drawer before-ok 使用） */
async function onDrawerBeforeOk(): Promise<boolean> {
  const errors = await formRef.value?.validate()
  if (errors) return false

  saving.value = true
  try {
    if (isEdit.value && editingId.value != null) {
      await templateApi.update(editingId.value, {
        name: form.name,
        category: form.category,
        templateType: form.templateType,
        description: form.description,
        icon: form.icon || undefined,
        version: form.version,
        templateYaml: form.templateYaml.trim(),
      })
      Message.success('已保存')
    } else {
      const payload: AppTemplateCreatePayload = {
        templateKey: form.templateKey.trim(),
        name: form.name.trim(),
        category: form.category.trim(),
        templateType: form.templateType,
        description: form.description.trim() || undefined,
        icon: form.icon.trim() || undefined,
        version: form.version.trim() || undefined,
        templateYaml: form.templateYaml.trim(),
      }
      await templateApi.create(payload)
      Message.success('创建成功')
    }
    await loadPage()
    await loadCounts()
    return true
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    const hint = e.details ? ` (${e.details})` : ''
    Message.error((e.message || String(err)) + hint)
    return false
  } finally {
    saving.value = false
  }
}

async function onCopyBeforeOk(): Promise<boolean> {
  const errors = await copyFormRef.value?.validate()
  if (errors) return false

  copying.value = true
  try {
    const payload: AppTemplateCopyPayload = {
      templateKey: copyForm.templateKey.trim(),
      name: copyForm.name.trim(),
      templateType: copyForm.templateType,
    }
    await templateApi.copy(copySourceId.value!, payload)
    Message.success('复制成功，已切换到对应页签')
    // 切换到复制结果所在的 tab
    activeTab.value = copyForm.templateType === 'generic' ? 'generic' : 'business'
    pagination.current = 1
    await loadPage()
    await loadCounts()
    return true
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    const hint = e.details ? ` (${e.details})` : ''
    Message.error((e.message || String(err)) + hint)
    return false
  } finally {
    copying.value = false
  }
}

async function toggleStatus(record: AppTemplate, status: string) {
  try {
    await templateApi.changeStatus(record.id, status)
    Message.success(status === 'active' ? '已启用' : '已禁用')
    loadPage()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

async function handleDelete(record: AppTemplate) {
  try {
    await templateApi.delete(record.id)
    Message.success('已删除')
    await loadPage()
    await loadCounts()
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  }
}

// ── 数据加载 ──────────────────────────────────────────────────────────
async function loadPage() {
  loading.value = true
  try {
    const params: Record<string, unknown> = {
      page: pagination.current,
      size: pagination.pageSize,
      orderBy: 'created_at',
      orderDirection: 'desc',
      template_type_eq: activeTab.value,
    }
    if (searchName.value) params.name_like = searchName.value
    if (statusFilter.value) params.status_eq = statusFilter.value
    const res = await templateApi.getPage(params)
    tableData.value = res.items
    pagination.total = res.pagination.totalItems
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    const hint = e.details ? ` (${e.details})` : ''
    Message.error('加载失败: ' + (e.message || String(err)) + hint)
  } finally {
    loading.value = false
  }
}

async function loadCounts() {
  try {
    const [gRes, bRes] = await Promise.all([
      templateApi.getPage({ page: 1, size: 1, template_type_eq: 'generic' }),
      templateApi.getPage({ page: 1, size: 1, template_type_eq: 'business' }),
    ])
    genericCount.value = gRes.pagination.totalItems
    businessCount.value = bRes.pagination.totalItems
  } catch {
    // 不影响主流程
  }
}

function onTabChange() {
  pagination.current = 1
  loadPage()
}

function handlePageChange(page: number) {
  pagination.current = page
  loadPage()
}

function handlePageSizeChange(pageSize: number) {
  pagination.pageSize = pageSize
  pagination.current = 1
  loadPage()
}

let searchDebounceTimer: ReturnType<typeof setTimeout>
watch([searchName, statusFilter], () => {
  clearTimeout(searchDebounceTimer)
  searchDebounceTimer = setTimeout(() => {
    pagination.current = 1
    loadPage()
  }, 300)
})

async function loadTemplateMeta() {
  try {
    const meta = await templateApi.getMeta() as AppTemplateMeta
    templateMeta.statuses = meta.statuses || []
    templateMeta.categories = meta.categories || []
    templateMeta.templateTypes = meta.templateTypes || []
  } catch (err: unknown) {
    console.warn('加载模板元数据失败:', err)
  }
}

onMounted(async () => {
  loadTemplateMeta()
  await loadPage()
  await loadCounts()
})
</script>

<style scoped>
.templates-page {
  min-height: 100%;
}

/*
 * Arco 纵向表单默认 .arco-form-item-wrapper-col 为 align-items: flex-start，
 * 控件区会按内容宽度收缩，抽屉内右侧易出现大片空白；改为拉伸铺满。
 */
.templates-drawer-form :deep(.arco-form-item-wrapper-col) {
  align-items: stretch;
}
.templates-drawer-form :deep(.arco-form-item-content-wrapper) {
  width: 100%;
  max-width: 100%;
}

.tab-count {
  display: inline-block;
  margin-left: 6px;
  padding: 0 6px;
  height: 18px;
  line-height: 18px;
  font-size: 11px;
  border-radius: 9px;
  background-color: var(--color-fill-3);
  color: var(--color-text-2);
  vertical-align: middle;
}

</style>
