<template>
  <div class="pipeline-new-page">
    <page-header :title="isEdit ? '编辑流水线 · 触发构建' : '新建构建流水线'">
      <template #actions>
        <a-button @click="goBack">{{ isEdit ? '返回详情' : '返回列表' }}</a-button>
      </template>
    </page-header>

    <a-spin v-if="pageLoading" style="width:100%;padding:48px;text-align:center" />

    <template v-else>
      <a-card title="流水线配置" style="margin-bottom:16px">
        <a-form :model="form" class="pipeline-form" layout="vertical">

          <a-form-item label="流水线名称" required>
            <a-input v-model="form.name" placeholder="例如 demo-service-build" allow-clear />
          </a-form-item>

          <a-form-item label="代码来源">
            <a-radio-group v-model="form.sourceType" type="button" :disabled="isEdit">
              <a-radio value="GIT">Git 仓库</a-radio>
              <a-radio value="ZIP">本地上传 ZIP</a-radio>
            </a-radio-group>
          </a-form-item>

          <a-form-item label="推送 Harbor" required>
            <a-select v-model="form.harborRegistryId" placeholder="选择 Harbor" allow-search :loading="metaLoading">
              <a-option v-for="h in harbors" :key="h.id" :value="h.id">
                {{ h.name }} ({{ h.registryUrl }}){{ h.defaultFlag ? ' · 默认' : '' }}
              </a-option>
            </a-select>
          </a-form-item>

          <template v-if="form.sourceType === 'GIT'">
            <a-form-item label="Git 来源" required>
              <div class="git-input-mode-block">
                <a-radio-group v-model="form.gitInputMode" type="button" class="git-mode-radios">
                  <a-radio value="SAVED">私有仓库</a-radio>
                  <a-radio value="PUBLIC">公开仓库</a-radio>
                </a-radio-group>
                <p class="hint">
                  <template v-if="form.gitInputMode === 'PUBLIC'">适用于 GitHub 等<strong>可匿名克隆</strong>的仓库。</template>
                  <template v-else>使用「系统管理 → 凭据」中已配置的仓库（HTTPS / SSH）。</template>
                </p>
              </div>
            </a-form-item>
            <a-form-item v-if="form.gitInputMode === 'SAVED'" label="Git 凭据" required>
              <a-select v-model="form.gitCredentialId" placeholder="选择凭据" allow-search :loading="metaLoading"
                @change="onGitCredentialChange">
                <a-option v-for="g in gits" :key="g.id" :value="g.id">
                  {{ g.name }} — {{ g.gitUrl }}{{ g.defaultFlag ? ' · 默认' : '' }}
                </a-option>
              </a-select>
            </a-form-item>
            <a-form-item v-else label="仓库 HTTPS 地址" required>
              <a-input v-model="form.publicGitUrl" allow-clear placeholder="https://github.com/org/repo.git"
                @blur="loadPublicRefs" />
            </a-form-item>

            <a-form-item label="默认引用类型" extra="触发构建时如不指定则使用此默认值">
              <a-radio-group v-model="form.defaultGitRefType" type="button">
                <a-radio value="branch">分支</a-radio>
                <a-radio value="tag">Tag</a-radio>
              </a-radio-group>
            </a-form-item>
            <a-form-item :label="form.defaultGitRefType === 'tag' ? '默认 Tag' : '默认分支'" extra="留空则每次触发时手动选择">
              <a-select v-model="form.defaultGitRefName" :placeholder="refsLoading ? '加载中…' : '选择或输入'"
                allow-search allow-clear :loading="refsLoading" :disabled="!refsLoaded && !form.defaultGitRefName">
                <a-option
                  v-for="r in form.defaultGitRefType === 'tag' ? gitTags : gitBranches"
                  :key="r" :value="r">{{ r }}</a-option>
              </a-select>
            </a-form-item>
          </template>

          <!-- ZIP 上传 -->
          <template v-if="form.sourceType === 'ZIP'">
            <a-form-item label="上传 ZIP" required>
              <input ref="zipInputRef" type="file" accept=".zip" class="zip-input-hidden" @change="onZipFile" />
              <template v-if="!zipName">
                <a-button @click="zipInputRef?.click()">
                  <template #icon><icon-upload /></template>
                  选择文件
                </a-button>
              </template>
              <template v-else>
                <a-tag closable @close="clearZip" style="max-width:360px">
                  <template #icon><icon-file /></template>
                  <span class="zip-filename">{{ zipName }}</span>
                </a-tag>
              </template>
            </a-form-item>
          </template>

          <a-form-item label="镜像路径（可选）">
            <template #extra>
              <ul class="path-hint">
                <li>留空：Harbor 默认项目 + 仓库名 &nbsp;→&nbsp; <em>default/flask-helloworld</em></li>
                <li>只填项目名：自动拼服务名 &nbsp;→&nbsp; <em>myproject/flask-helloworld</em></li>
                <li>完整路径：完全自定义 &nbsp;→&nbsp; <em>myproject/my-service</em></li>
              </ul>
            </template>
            <a-input v-model="form.userRepositoryPath" placeholder="如 myproject 或 myproject/my-service" allow-clear />
          </a-form-item>

          <!-- GIT 支持在线编辑 Dockerfile；ZIP 只支持路径 -->
          <template v-if="form.sourceType === 'GIT'">
            <a-form-item label="Dockerfile" extra="「仓库路径」使用克隆下来的文件；「在线编辑」在克隆后以页面内容覆盖。">
              <a-radio-group v-model="form.dockerfileMode" type="button">
                <a-radio value="REPO">仓库路径</a-radio>
                <a-radio value="INLINE">在线编辑</a-radio>
              </a-radio-group>
            </a-form-item>
            <a-form-item label="Dockerfile 路径（可选）" extra="相对仓库根目录；留空默认 Dockerfile">
              <a-input v-model="form.dockerfilePath" placeholder="Dockerfile" allow-clear />
            </a-form-item>
            <a-form-item v-if="form.dockerfileMode === 'INLINE'" label="Dockerfile 内容">
              <div class="dockerfile-editor-shell">
                <yaml-code-editor v-model="form.dockerfileContent" language="dockerfile" height="280px" />
              </div>
            </a-form-item>
          </template>
          <template v-else>
            <a-form-item label="Dockerfile" extra="「仓库路径」使用 ZIP 内的文件；「在线编辑」在解压后以页面内容覆盖。">
              <a-radio-group v-model="form.dockerfileMode" type="button">
                <a-radio value="REPO">仓库路径</a-radio>
                <a-radio value="INLINE">在线编辑</a-radio>
              </a-radio-group>
            </a-form-item>
            <a-form-item label="Dockerfile 路径（可选）" extra="相对 ZIP 解压后根目录；留空默认 Dockerfile">
              <a-input v-model="form.dockerfilePath" placeholder="Dockerfile" allow-clear />
            </a-form-item>
            <a-form-item v-if="form.dockerfileMode === 'INLINE'" label="Dockerfile 内容">
              <div class="dockerfile-editor-shell">
                <yaml-code-editor v-model="form.dockerfileContent" language="dockerfile" height="280px" />
              </div>
            </a-form-item>
          </template>

          <a-form-item label="镜像 Tag（可选）" extra="留空则按时间戳自动生成">
            <a-input v-model="form.imageTag" placeholder="留空自动生成" allow-clear />
          </a-form-item>

        </a-form>
      </a-card>

      <a-space>
        <a-button type="primary" :loading="submitting" :disabled="!canSubmit" @click="submit">
          {{ isEdit ? '保存并触发构建' : '创建流水线' }}
        </a-button>
        <a-button @click="goBack">取消</a-button>
      </a-space>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { IconUpload, IconFile } from '@arco-design/web-vue/es/icon'
import PageHeader from '../../components/common/PageHeader.vue'
import YamlCodeEditor from '../../components/common/YamlCodeEditor.vue'
import { buildPipelineApi, harborRegistryApi, gitCredentialApi, type HarborRegistry, type GitCredential } from '../../api/imageBuild'

const route = useRoute()
const router = useRouter()

const editId = computed(() => route.params.id ? Number(route.params.id) : null)
const isEdit = computed(() => editId.value !== null)

const pageLoading = ref(false)
const metaLoading = ref(false)
const refsLoading = ref(false)
const refsLoaded = ref(false)
const submitting = ref(false)
const harbors = ref<HarborRegistry[]>([])
const gits = ref<GitCredential[]>([])
const gitBranches = ref<string[]>([])
const gitTags = ref<string[]>([])
const zipFile = ref<File | null>(null)
const zipName = ref('')
const zipInputRef = ref<HTMLInputElement | null>(null)

const form = reactive({
  name: '',
  sourceType: 'GIT' as 'GIT' | 'ZIP',
  harborRegistryId: undefined as number | undefined,
  gitInputMode: 'SAVED' as 'SAVED' | 'PUBLIC',
  gitCredentialId: undefined as number | undefined,
  publicGitUrl: '',
  defaultGitRefType: 'branch' as 'branch' | 'tag',
  defaultGitRefName: '',
  userRepositoryPath: '',
  dockerfileMode: 'REPO' as 'REPO' | 'INLINE',
  dockerfilePath: '',
  dockerfileContent: '',
  imageTag: '',
})

const canSubmit = computed(() => {
  if (!form.name.trim() || !form.harborRegistryId) return false
  if (form.sourceType === 'GIT') {
    if (form.gitInputMode === 'SAVED' && !form.gitCredentialId) return false
    if (form.gitInputMode === 'PUBLIC' && !form.publicGitUrl.trim()) return false
  }
    if (form.sourceType === 'ZIP' && !zipFile.value) return false
  return true
})

function goBack() {
  if (isEdit.value) {
    router.push(`/builds/${editId.value}`)
  } else {
    router.push('/builds')
  }
}

async function loadMeta() {
  metaLoading.value = true
  try {
    const [h, g] = await Promise.all([harborRegistryApi.list(), gitCredentialApi.list()])
    harbors.value = h || []
    gits.value = g || []
    if (!isEdit.value) {
      const defHarbor = harbors.value.find(x => x.defaultFlag)
      form.harborRegistryId = defHarbor?.id ?? harbors.value[0]?.id
      if (gits.value.length > 0) {
        const defGit = gits.value.find(x => x.defaultFlag)
        form.gitCredentialId = defGit?.id ?? gits.value[0].id
        await loadRefs()
      } else {
        form.gitInputMode = 'PUBLIC'
      }
    }
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    metaLoading.value = false
  }
}

async function loadPipeline() {
  if (!editId.value) return
  try {
    const p = await buildPipelineApi.get(editId.value)
    form.name = p.name
    form.sourceType = p.sourceType as 'GIT' | 'ZIP'
    form.harborRegistryId = p.harborRegistryId
    form.userRepositoryPath = p.userRepositoryPath || ''
    form.dockerfilePath = p.dockerfilePath || ''
    form.dockerfileContent = p.dockerfileContent || ''
    form.dockerfileMode = p.dockerfileContent ? 'INLINE' : 'REPO'
    if (p.sourceType === 'GIT') {
      if (p.gitCredentialId) {
        form.gitInputMode = 'SAVED'
        form.gitCredentialId = p.gitCredentialId
      } else {
        form.gitInputMode = 'PUBLIC'
        form.publicGitUrl = p.publicGitUrl || ''
      }
      form.defaultGitRefType = (p.defaultGitRefType as 'branch' | 'tag') || 'branch'
      form.defaultGitRefName = p.defaultGitRefName || ''
      await loadRefs()
    }
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  }
}

async function onGitCredentialChange() {
  refsLoaded.value = false
  gitBranches.value = []
  gitTags.value = []
  form.defaultGitRefName = ''
  await loadRefs()
}

async function loadRefs() {
  if (form.gitInputMode === 'SAVED') {
    if (!form.gitCredentialId) return
    refsLoading.value = true
    refsLoaded.value = false
    try {
      const r = await gitCredentialApi.gitRefs(form.gitCredentialId)
      gitBranches.value = r.branches || []
      gitTags.value = r.tags || []
      refsLoaded.value = true
    } catch { /* ignore */ } finally {
      refsLoading.value = false
    }
  }
}

async function loadPublicRefs() {
  const url = form.publicGitUrl.trim()
  if (!url) return
  refsLoading.value = true
  refsLoaded.value = false
  try {
    const r = await buildPipelineApi.gitPublicRefs({ gitUrl: url })
    gitBranches.value = r.branches || []
    gitTags.value = r.tags || []
    refsLoaded.value = true
  } catch { /* ignore */ } finally {
    refsLoading.value = false
  }
}

function onZipFile(ev: Event) {
  const input = ev.target as HTMLInputElement
  const f = input.files?.[0] || null
  zipFile.value = f
  zipName.value = f ? f.name : ''
}

function clearZip() {
  zipFile.value = null
  zipName.value = ''
  if (zipInputRef.value) zipInputRef.value.value = ''
}

function buildPipelineBody() {
  return {
    name: form.name.trim(),
    sourceType: form.sourceType,
    harborRegistryId: form.harborRegistryId!,
    userRepositoryPath: form.userRepositoryPath.trim() || undefined,
    dockerfilePath: form.dockerfilePath.trim() || undefined,
    dockerfileContent: form.dockerfileMode === 'INLINE' ? form.dockerfileContent.trim() || undefined : undefined,
    ...(form.sourceType === 'GIT' ? {
      gitCredentialId: form.gitInputMode === 'SAVED' ? form.gitCredentialId : undefined,
      publicGitUrl: form.gitInputMode === 'PUBLIC' ? form.publicGitUrl.trim() : undefined,
      defaultGitRefType: form.defaultGitRefType || undefined,
      defaultGitRefName: form.defaultGitRefName.trim() || undefined,
    } : {}),
  }
}

async function submit() {
  if (!canSubmit.value) return
  submitting.value = true
  try {
    if (isEdit.value && editId.value) {
      await buildPipelineApi.update(editId.value, buildPipelineBody())
      let run
      if (form.sourceType === 'GIT') {
        run = await buildPipelineApi.triggerGit(editId.value, {
          gitRefType: form.defaultGitRefType || undefined,
          gitRefName: form.defaultGitRefName.trim() || undefined,
          imageTag: form.imageTag.trim() || undefined,
        })
      } else {
        run = await buildPipelineApi.triggerZip(editId.value, zipFile.value!, form.imageTag.trim() || undefined)
      }
      Message.success(`已保存配置并触发构建 #${run.runNumber}`)
      router.push(`/builds/${editId.value}/runs/${run.id}`)
    } else {
      const p = await buildPipelineApi.create(buildPipelineBody())
      try {
        let run
        if (form.sourceType === 'GIT') {
          run = await buildPipelineApi.triggerGit(p.id, {
            gitRefType: form.defaultGitRefType || undefined,
            gitRefName: form.defaultGitRefName.trim() || undefined,
            imageTag: form.imageTag.trim() || undefined,
          })
        } else {
          run = await buildPipelineApi.triggerZip(p.id, zipFile.value!, form.imageTag.trim() || undefined)
        }
        Message.success(`流水线已创建，已自动触发构建 #${run.runNumber}`)
        router.push(`/builds/${p.id}/runs/${run.id}`)
      } catch {
        // 触发失败不影响流水线创建，降级跳详情页
        Message.success('流水线已创建')
        router.push(`/builds/${p.id}`)
      }
    }
  } catch (e: unknown) {
    Message.error(e instanceof Error ? e.message : String(e))
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  pageLoading.value = true
  try {
    await loadMeta()
    if (isEdit.value) {
      await loadPipeline()
    }
  } finally {
    pageLoading.value = false
  }
})
</script>

<style scoped>
.pipeline-form { max-width: 720px; }
.git-input-mode-block { display: flex; flex-direction: column; align-items: flex-start; gap: 10px; }
.git-mode-radios :deep(.arco-radio-button), .git-mode-radios :deep(.arco-radio-button-content) { white-space: nowrap; }
.hint { margin: 0; font-size: 12px; color: var(--color-text-3); line-height: 1.6; }
.path-hint { margin: 4px 0 0 0; padding-left: 16px; color: var(--color-text-3); line-height: 1.6; }
.path-hint li { list-style-type: disc; }
.path-hint em { font-style: normal; font-family: 'Menlo', 'Consolas', monospace; font-size: 11px; color: var(--color-text-2); }
.dockerfile-editor-shell { width: 100%; min-width: 0; }
.dockerfile-editor-shell :deep(.yaml-editor-container) { min-height: 280px; }
.zip-input-hidden { display: none; }
.zip-filename {
  display: inline-block;
  max-width: 320px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  vertical-align: middle;
}
</style>
