<template>
  <div class="market-page">
    <page-header title="应用市场">
      <template #actions>
        <a-input-search
          v-model="keyword"
          placeholder="搜索模板..."
          style="width: 280px"
        />
      </template>
    </page-header>

    <!-- 筛选：分层标签 + 从属关系，避免多层 Tab 视觉重复 -->
    <div class="filter-panel">
      <div class="filter-block filter-block--primary">
        <div class="filter-block__head">
          <span class="filter-heading">工作负载类型</span>
          <span class="filter-hint">选择要浏览的模板大类</span>
        </div>
        <a-radio-group
          v-model="selectedWorkloadType"
          type="button"
          size="medium"
          class="filter-radio-group"
          @change="onWorkloadTypeChange"
        >
          <a-radio value="service">
            常驻服务
            <span v-if="serviceTemplateCount > 0" class="tab-count">{{ serviceTemplateCount }}</span>
          </a-radio>
          <a-radio value="job">
            Job 任务
            <span v-if="jobTemplateCount > 0" class="tab-count">{{ jobTemplateCount }}</span>
          </a-radio>
        </a-radio-group>
      </div>

      <div class="filter-block filter-block--nested">
        <div class="filter-block__head">
          <span class="filter-heading">模板范围</span>
          <span class="filter-hint">在上方大类下筛选通用或业务专属模板</span>
        </div>
        <a-radio-group
          v-model="selectedType"
          type="button"
          size="small"
          class="filter-radio-group"
          @change="selectedCategory = ''"
        >
          <a-radio value="generic">
            通用模板
            <span v-if="genericCount > 0" class="tab-count">{{ genericCount }}</span>
          </a-radio>
          <a-radio value="business">
            业务专属模板
            <span v-if="businessCount > 0" class="tab-count">{{ businessCount }}</span>
          </a-radio>
        </a-radio-group>
      </div>

      <div class="filter-block filter-block--tertiary">
        <div class="filter-block__head filter-block__head--inline">
          <span class="filter-heading">分类</span>
        </div>
        <a-radio-group v-model="selectedCategory" type="button" size="small" class="filter-radio-group">
          <a-radio value="">全部</a-radio>
          <a-radio v-for="cat in categories" :key="cat" :value="cat">{{ categoryLabel(cat) }}</a-radio>
        </a-radio-group>
      </div>
    </div>

    <!-- 模板卡片列表 -->
    <div v-if="loading" class="loading-wrapper">
      <a-spin size="large" />
    </div>
    <a-empty
      v-else-if="filteredTemplates.length === 0 && !loading"
      :description="selectedWorkloadType === 'job'
        ? '暂无 Job 任务模板'
        : (selectedType === 'business' ? '暂无业务专属模板，可在模板管理页基于通用模板复制创建' : '暂无通用模板')"
      style="padding: 60px 0"
    />
    <div v-else class="template-grid">
      <a-card
        v-for="tmpl in filteredTemplates"
        :key="tmpl.id"
        class="template-card"
        hoverable
        @click="openWizard(tmpl)"
      >
        <div class="card-header">
          <div class="card-icon">
            <img v-if="safeIconUrl(tmpl.icon)" :src="safeIconUrl(tmpl.icon)" :alt="tmpl.name" />
            <span v-else style="font-size: 28px">{{ selectedWorkloadType === 'job' ? '⚙️' : '📦' }}</span>
          </div>
          <div class="card-meta">
            <div class="card-title">{{ tmpl.name }}</div>
            <a-space size="mini">
              <a-tag :color="categoryColor(tmpl.category)" size="small">{{ categoryLabel(tmpl.category) }}</a-tag>
              <a-tag v-if="tmpl.templateType === 'business'" color="arcoblue" size="small">专属</a-tag>
              <a-tag v-if="selectedWorkloadType === 'job'" color="purple" size="small">Job</a-tag>
            </a-space>
          </div>
        </div>
        <a-tooltip :content="tmpl.description || '暂无描述'" position="bottom" mini>
          <div class="card-desc">{{ tmpl.description || '暂无描述' }}</div>
        </a-tooltip>
        <div class="card-footer">
          <span class="card-version">v{{ tmpl.version }}</span>
          <a-button
            :type="selectedWorkloadType === 'job' ? 'outline' : 'primary'"
            size="small"
            @click.stop="openWizard(tmpl)"
          >
            {{ selectedWorkloadType === 'job' ? '发布任务' : '立即部署' }}
          </a-button>
        </div>
      </a-card>
    </div>

    <!-- 部署向导（新建） -->
    <deploy-wizard
      v-model:visible="wizardVisible"
      mode="create"
      :template="selectedTemplate"
      :workload-type="selectedWorkloadType"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import { templateApi, type AppTemplate } from '../../api/template'
import PageHeader from '../../components/common/PageHeader.vue'
import DeployWizard from '../../components/common/DeployWizard.vue'

const loading = ref(false)
const templates = ref<AppTemplate[]>([])
const keyword = ref('')
const selectedCategory = ref('')
const selectedType = ref<'generic' | 'business'>('generic')
const selectedWorkloadType = ref<'service' | 'job'>('service')
const wizardVisible = ref(false)
const selectedTemplate = ref<AppTemplate | null>(null)

const CATEGORY_COLOR: Record<string, string> = {
  'middleware':  'green',
  'app-service': 'blue',
  'gateway':     'orange',
  'ai-job':      'purple',
  'batch-job':   'arcoblue',
}

const CATEGORY_ORDER = ['middleware', 'app-service', 'gateway', 'ai-job', 'batch-job']

function isJobTemplate(tmpl: AppTemplate): boolean {
  return tmpl.resourceType === 'Job'
}

const workloadFilteredTemplates = computed(() =>
  templates.value.filter(t =>
    selectedWorkloadType.value === 'job' ? isJobTemplate(t) : !isJobTemplate(t),
  ),
)

const serviceTemplateCount = computed(() =>
  templates.value.filter(t => !isJobTemplate(t)).length,
)

const jobTemplateCount = computed(() =>
  templates.value.filter(t => isJobTemplate(t)).length,
)

const categoryLabelMap = computed(() => {
  const map: Record<string, string> = {}
  templates.value.forEach((t: AppTemplate) => {
    if (t.category && t.categoryDisplayName) map[t.category] = t.categoryDisplayName
  })
  return map
})

function categoryLabel(code: string): string {
  return categoryLabelMap.value[code] || code
}

function categoryColor(code: string): string {
  return CATEGORY_COLOR[code] || 'gray'
}

const typeFilteredTemplates = computed(() =>
  workloadFilteredTemplates.value.filter(
    (t: AppTemplate) => (t.templateType || 'generic') === selectedType.value,
  ),
)

const genericCount = computed(() =>
  workloadFilteredTemplates.value.filter(
    (t: AppTemplate) => (t.templateType || 'generic') === 'generic',
  ).length,
)

const businessCount = computed(() =>
  workloadFilteredTemplates.value.filter(
    (t: AppTemplate) => t.templateType === 'business',
  ).length,
)

const categories = computed(() => {
  const cats = new Set(typeFilteredTemplates.value.map((t: AppTemplate) => t.category))
  return CATEGORY_ORDER.filter(c => cats.has(c)).concat(
    Array.from(cats).filter(c => !CATEGORY_ORDER.includes(c)),
  )
})

const filteredTemplates = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return typeFilteredTemplates.value.filter((t: AppTemplate) => {
    const matchCat = !selectedCategory.value || t.category === selectedCategory.value
    const matchKw =
      !kw ||
      t.name.toLowerCase().includes(kw) ||
      (t.description && t.description.toLowerCase().includes(kw)) ||
      (t.category && (t.category.toLowerCase().includes(kw) || categoryLabel(t.category).includes(kw)))
    return matchCat && matchKw
  })
})

function onWorkloadTypeChange() {
  selectedCategory.value = ''
  selectedType.value = 'generic'
}

function safeIconUrl(url: string | undefined): string | undefined {
  if (!url) return undefined
  try {
    const parsed = new URL(url)
    if (['http:', 'https:'].includes(parsed.protocol)) return url
  } catch { /* 无效 URL */ }
  return undefined
}

function openWizard(tmpl: AppTemplate) {
  selectedTemplate.value = tmpl
  wizardVisible.value = true
}

async function loadTemplates() {
  loading.value = true
  try {
    templates.value = (await templateApi.listActive()) as AppTemplate[]
    if (templates.value.length === 0) {
      await templateApi.syncBuiltin()
      templates.value = (await templateApi.listActive()) as AppTemplate[]
    }
  } catch (err: unknown) {
    Message.error('加载模板失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    loading.value = false
  }
}

onMounted(loadTemplates)
</script>

<style scoped>
.market-page { min-height: 100%; }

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

/* 筛选区：标题说明 + 分组嵌套，区分「大类 → 范围 → 分类」 */
.filter-panel {
  margin-bottom: 20px;
  padding: 4px 4px 2px;
  border-radius: var(--border-radius-medium);
  /* fill-1 暗色模式下透明，改用 bg-2 */
  background: var(--color-bg-2);
  border: 1px solid var(--color-border-2);
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
}

.filter-block {
  padding: 14px 16px 16px;
}

.filter-block + .filter-block {
  border-top: 1px solid var(--color-border-1);
}

.filter-block--nested {
  margin: 0 12px 12px;
  padding: 12px 14px 14px 16px;
  border-radius: var(--border-radius-small);
  background: var(--color-bg-2);
  border: 1px solid var(--color-border-2);
  border-left: 3px solid rgb(var(--primary-6));
  box-shadow: none;
}

.filter-block--nested .filter-heading {
  color: var(--color-text-2);
}

.filter-block--tertiary {
  padding-top: 12px;
}

.filter-block__head {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-bottom: 10px;
}

.filter-block__head--inline {
  flex-direction: row;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 8px 12px;
  margin-bottom: 8px;
}

.filter-heading {
  font-size: 13px;
  font-weight: 600;
  color: var(--color-text-1);
  letter-spacing: 0.02em;
}

.filter-hint {
  font-size: 12px;
  color: var(--color-text-3);
  line-height: 1.4;
}

.filter-radio-group {
  flex-wrap: wrap;
}

.loading-wrapper {
  display: flex;
  justify-content: center;
  padding: 60px;
}

.template-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}

.template-card {
  cursor: pointer;
  transition: box-shadow 0.2s;
}

.template-card:hover { box-shadow: 0 4px 16px rgba(0, 0, 0, 0.12); }

.card-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.card-icon {
  width: 48px;
  height: 48px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgb(var(--primary-1));  /* 跟随主题的主色调浅色背景 */
  border-radius: 8px;
  flex-shrink: 0;
}

.card-icon img { width: 32px; height: 32px; }

.card-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 4px;
}

.card-desc {
  color: var(--color-text-3);
  font-size: 13px;
  line-height: 1.5;
  margin-bottom: 12px;
  min-height: 38px;
  overflow: hidden;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.card-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.card-version { color: var(--color-text-3); font-size: 12px; }
</style>
