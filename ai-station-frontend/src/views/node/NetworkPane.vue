<template>
  <div>
    <a-tabs v-model:active-key="subTab" type="card" @change="handleSubTabChange">

      <!-- ── Services ── -->
      <a-tab-pane key="services" title="Services">
        <div class="toolbar">
          <a-select v-model="svcNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadServices">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="svcSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="svcColumns" :data="filteredServices" :loading="svcLoading" :pagination="{ pageSize: 20, showTotal: true }" row-key="name">
          <template #svcName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #svcNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #type="{ record }">
            <a-tag :color="svcTypeColor(record.type)" size="small">{{ record.type }}</a-tag>
          </template>
          <template #svcTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #ports="{ record }">
            <a-space wrap>
              <a-tag v-for="p in record.ports" :key="p" size="small" color="gray">{{ p }}</a-tag>
            </a-space>
          </template>
          <template #action="{ record }">
            <a-tooltip content="编辑 YAML">
              <a-button size="small" type="text" @click="openYaml('service', record.namespace, record.name)"><template #icon><icon-code /></template></a-button>
            </a-tooltip>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── Ingress ── -->
      <a-tab-pane key="ingresses" title="Ingress">
        <div class="toolbar">
          <a-select v-model="ingNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadIngresses">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="ingSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="ingColumns" :data="filteredIngresses" :loading="ingLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #ingName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #ingNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #ingTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #rules="{ record }">
            <div v-for="rule in record.rules" :key="rule" style="font-size:12px;color:#4e5969">{{ rule }}</div>
            <span v-if="!record.rules?.length" style="color:#86909c">—</span>
          </template>
          <template #action="{ record }">
            <a-tooltip content="编辑 YAML">
              <a-button size="small" type="text" @click="openYaml('ingress', record.namespace, record.name)"><template #icon><icon-code /></template></a-button>
            </a-tooltip>
          </template>
        </a-table>
      </a-tab-pane>

      <!-- ── Endpoints ── -->
      <a-tab-pane key="endpoints" title="Endpoints">
        <div class="toolbar">
          <a-select v-model="epNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadEndpoints">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="epSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="epColumns" :data="filteredEndpoints" :loading="epLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #epName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #epNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #epTime="{ record }">{{ formatTime(record.createdAt) }}</template>
          <template #addresses="{ record }">
            <a-space wrap>
              <a-tag v-for="addr in record.addresses" :key="addr" size="small" color="gray">{{ addr }}</a-tag>
              <span v-if="!record.addresses?.length" style="color:#86909c">—</span>
            </a-space>
          </template>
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
import { IconCode, IconCopy } from '@arco-design/web-vue/es/icon'
import { clusterApi, type ServiceInfo, type IngressInfo, type EndpointInfo } from '../../api/cluster'
import { formatTime } from '../../utils/k8sFormat'
import YamlEditorModal from '../../components/common/YamlEditorModal.vue'

defineProps<{ namespaceNames: string[] }>()

const subTab = ref('services')
function handleSubTabChange(key: string | number) {
  const loaders: Record<string, () => void> = {
    services: () => { if (!services.value.length) loadServices() },
    ingresses: () => { if (!ingresses.value.length) loadIngresses() },
    endpoints: () => { if (!endpoints.value.length) loadEndpoints() },
  }
  loaders[key as string]?.()
}
function refresh() {
  const map: Record<string, () => void> = {
    services: loadServices, ingresses: loadIngresses, endpoints: loadEndpoints,
  }
  map[subTab.value]?.()
}
defineExpose({ refresh })

// ── Services ──
const svcLoading = ref(false); const svcNs = ref(''); const svcSearch = ref(''); const services = ref<ServiceInfo[]>([])
const filteredServices = computed(() => {
  const kw = svcSearch.value.trim().toLowerCase()
  return kw ? services.value.filter(r => r.name.toLowerCase().includes(kw)) : services.value
})
const svcColumns = [
  { title: '名称', slotName: 'svcName', width: 200 },
  { title: '命名空间', slotName: 'svcNs', width: 150 },
  { title: '类型', slotName: 'type', width: 130 },
  { title: 'ClusterIP', dataIndex: 'clusterIP', width: 140, ellipsis: true },
  { title: '外部 IP', dataIndex: 'externalIP', width: 140, ellipsis: true },
  { title: '端口', slotName: 'ports' },
  { title: '创建时间', slotName: 'svcTime', width: 180 },
  { title: '操作', slotName: 'action', width: 70, fixed: 'right' },
]
function svcTypeColor(type: string) {
  return ({ ClusterIP: 'arcoblue', NodePort: 'purple', LoadBalancer: 'green', ExternalName: 'orange' } as Record<string, string>)[type] ?? 'gray'
}
async function loadServices() {
  svcLoading.value = true
  try { services.value = await clusterApi.listServices(svcNs.value || undefined) as ServiceInfo[] }
  catch (e: unknown) { Message.error('加载 Service 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { svcLoading.value = false }
}

// ── Ingress ──
const ingLoading = ref(false); const ingNs = ref(''); const ingSearch = ref(''); const ingresses = ref<IngressInfo[]>([])
const filteredIngresses = computed(() => {
  const kw = ingSearch.value.trim().toLowerCase()
  return kw ? ingresses.value.filter(r => r.name.toLowerCase().includes(kw)) : ingresses.value
})
const ingColumns = [
  { title: '名称', slotName: 'ingName', width: 200 },
  { title: '命名空间', slotName: 'ingNs', width: 150 },
  { title: 'IngressClass', dataIndex: 'ingressClass', width: 150, ellipsis: true },
  { title: '路由规则', slotName: 'rules' },
  { title: '创建时间', slotName: 'ingTime', width: 180 },
  { title: '操作', slotName: 'action', width: 70, fixed: 'right' },
]
async function loadIngresses() {
  ingLoading.value = true
  try { ingresses.value = await clusterApi.listIngresses(ingNs.value || undefined) as IngressInfo[] }
  catch (e: unknown) { Message.error('加载 Ingress 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { ingLoading.value = false }
}

// ── Endpoints ──
const epLoading = ref(false); const epNs = ref(''); const epSearch = ref(''); const endpoints = ref<EndpointInfo[]>([])
const filteredEndpoints = computed(() => {
  const kw = epSearch.value.trim().toLowerCase()
  return kw ? endpoints.value.filter(r => r.name.toLowerCase().includes(kw)) : endpoints.value
})
const epColumns = [
  { title: '名称', slotName: 'epName', width: 200 },
  { title: '命名空间', slotName: 'epNs', width: 150 },
  { title: '地址', slotName: 'addresses' },
  { title: '创建时间', slotName: 'epTime', width: 180 },
]
async function loadEndpoints() {
  epLoading.value = true
  try { endpoints.value = await clusterApi.listEndpoints(epNs.value || undefined) as EndpointInfo[] }
  catch (e: unknown) { Message.error('加载 Endpoints 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { epLoading.value = false }
}

// ── YAML 编辑 ──
const yamlVisible = ref(false); const yamlKind = ref(''); const yamlNs = ref(''); const yamlName = ref('')
function openYaml(kind: string, ns: string, name: string) {
  yamlKind.value = kind; yamlNs.value = ns; yamlName.value = name; yamlVisible.value = true
}

async function copyText(text: string) {
  try { await navigator.clipboard.writeText(text); Message.success('已复制') }
  catch { Message.error('复制失败') }
}

// 初始加载
loadServices()
</script>

<style scoped>
.toolbar { margin-bottom: 12px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.copy-cell { display: flex; align-items: center; gap: 2px; min-width: 0; overflow: hidden; }
.copy-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; min-width: 0; cursor: default; }
.copy-btn { flex-shrink: 0; opacity: 0; transition: opacity 0.15s; }
.copy-cell:hover .copy-btn { opacity: 1; }
</style>
