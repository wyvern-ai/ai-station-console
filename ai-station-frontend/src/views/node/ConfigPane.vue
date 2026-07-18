<template>
  <div>
    <a-tabs v-model:active-key="subTab" type="card" @change="handleSubTabChange">

      <!-- ── ConfigMap ── -->
      <a-tab-pane key="configmaps" title="ConfigMap">
        <div class="toolbar">
          <a-select v-model="cmNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadConfigMaps">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="cmSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="cmColumns" :data="filteredConfigMaps" :loading="cmLoading"
          :pagination="{ pageSize: 20, showTotal: true }"
          row-key="name" :expandable="{ expandedRowRender: true }">
          <template #cmName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #cmNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #cmTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #action="{ record }">
            <a-tooltip content="编辑 YAML"><a-button size="small" type="text" @click="openYaml('configmap', record.namespace, record.name)"><template #icon><icon-code /></template></a-button></a-tooltip>
          </template>
          <template #expand-row="{ record }">
            <div class="cm-data-view" v-if="record.data && Object.keys(record.data).length">
              <div class="cm-data-row" v-for="(val, key) in record.data" :key="key">
                <span class="cm-data-key">{{ key }}</span>
                <pre class="cm-data-val">{{ val }}</pre>
              </div>
            </div>
            <div v-else style="color:#86909c;padding:8px 16px">无数据</div>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── Secret ── -->
      <a-tab-pane key="secrets" title="Secrets">
        <div class="toolbar">
          <a-select v-model="secretNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadSecrets">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="secretSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="secretColumns" :data="filteredSecrets" :loading="secretLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #secretName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #secretNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #type="{ record }">
            <a-tooltip :content="record.type"><a-tag size="small" color="gray">{{ shortSecretType(record.type) }}</a-tag></a-tooltip>
          </template>
          <template #secretTime="{ record }">{{ formatTime(record.createdAt) }}</template>
        </a-table>
      </a-tab-pane>

    </a-tabs>

    <!-- YAML 编辑器 -->
    <yaml-editor-modal
      v-model:visible="yamlVisible"
      :title="`编辑 YAML — ${yamlKind}/${yamlNs}/${yamlName}`"
      :kind="yamlKind" :namespace="yamlNs" :name="yamlName"
      @saved="refresh"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, defineExpose } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconCopy, IconCode } from '@arco-design/web-vue/es/icon'
import { clusterApi, type ConfigMapInfo, type SecretInfo } from '../../api/cluster'
import { formatTime } from '../../utils/k8sFormat'
import YamlEditorModal from '../../components/common/YamlEditorModal.vue'

defineProps<{ namespaceNames: string[] }>()

const subTab = ref('configmaps')
function handleSubTabChange(key: string | number) {
  const loaders: Record<string, () => void> = {
    configmaps: () => { if (!configMaps.value.length) loadConfigMaps() },
    secrets: () => { if (!secrets.value.length) loadSecrets() },
  }
  loaders[key as string]?.()
}
function refresh() {
  const map: Record<string, () => void> = { configmaps: loadConfigMaps, secrets: loadSecrets }
  map[subTab.value]?.()
}
defineExpose({ refresh })

// ── ConfigMap ──
const cmLoading = ref(false); const cmNs = ref(''); const cmSearch = ref(''); const configMaps = ref<ConfigMapInfo[]>([])
const filteredConfigMaps = computed(() => {
  const kw = cmSearch.value.trim().toLowerCase()
  return kw ? configMaps.value.filter(r => r.name.toLowerCase().includes(kw)) : configMaps.value
})
const cmColumns = [
  { title: '名称', slotName: 'cmName', width: 220 },
  { title: '命名空间', slotName: 'cmNs', width: 160 },
  { title: 'Key 数量', dataIndex: 'keyCount', width: 100 },
  { title: '创建时间', slotName: 'cmTime', width: 180 },
  { title: '操作', slotName: 'action', width: 60, fixed: 'right' },
]
async function loadConfigMaps() {
  cmLoading.value = true
  try { configMaps.value = await clusterApi.listConfigMaps(cmNs.value || undefined) as ConfigMapInfo[] }
  catch (e: unknown) { Message.error('加载 ConfigMap 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { cmLoading.value = false }
}

// ── Secret ──
const secretLoading = ref(false); const secretNs = ref(''); const secretSearch = ref(''); const secrets = ref<SecretInfo[]>([])
const filteredSecrets = computed(() => {
  const kw = secretSearch.value.trim().toLowerCase()
  return kw ? secrets.value.filter(r => r.name.toLowerCase().includes(kw)) : secrets.value
})
const secretColumns = [
  { title: '名称', slotName: 'secretName', width: 220 },
  { title: '命名空间', slotName: 'secretNs', width: 160 },
  { title: '类型', slotName: 'type', width: 200 },
  { title: 'Key 数量', dataIndex: 'keyCount', width: 100 },
  { title: '创建时间', slotName: 'secretTime', width: 180 },
]
function shortSecretType(type: string) {
  return type.startsWith('kubernetes.io/') ? type.replace('kubernetes.io/', 'k8s/') : type
}
async function loadSecrets() {
  secretLoading.value = true
  try { secrets.value = await clusterApi.listSecrets(secretNs.value || undefined) as SecretInfo[] }
  catch (e: unknown) { Message.error('加载 Secret 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { secretLoading.value = false }
}

// ── YAML ──
const yamlVisible = ref(false); const yamlKind = ref(''); const yamlNs = ref(''); const yamlName = ref('')
function openYaml(kind: string, ns: string, name: string) {
  yamlKind.value = kind; yamlNs.value = ns; yamlName.value = name; yamlVisible.value = true
}

async function copyText(text: string) {
  try { await navigator.clipboard.writeText(text); Message.success('已复制') }
  catch { Message.error('复制失败') }
}

// 初始加载
loadConfigMaps()
</script>

<style scoped>
.toolbar { margin-bottom: 12px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.copy-cell { display: flex; align-items: center; gap: 2px; min-width: 0; overflow: hidden; }
.copy-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; min-width: 0; cursor: default; }
.copy-btn { flex-shrink: 0; opacity: 0; transition: opacity 0.15s; }
.copy-cell:hover .copy-btn { opacity: 1; }
.cm-data-view { padding: 8px 16px; }
.cm-data-row { display: flex; align-items: flex-start; gap: 8px; margin-bottom: 6px; }
.cm-data-key { flex-shrink: 0; width: 200px; font-weight: 600; font-size: 12px; color: var(--color-text-2); padding-top: 2px; word-break: break-all; }
.cm-data-val { flex: 1; margin: 0; padding: 4px 8px; background: var(--color-fill-2); border-radius: 4px; font-size: 12px; white-space: pre-wrap; word-break: break-all; max-height: 200px; overflow-y: auto; }
</style>
