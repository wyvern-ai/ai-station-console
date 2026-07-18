<template>
  <div>
    <a-tabs v-model:active-key="subTab" type="card" @change="handleSubTabChange">

      <!-- ── PVC ── -->
      <a-tab-pane key="pvcs" title="PVC">
        <div class="toolbar">
          <a-select v-model="pvcNs" placeholder="命名空间" allow-clear style="width:180px" @change="loadPVCs">
            <a-option v-for="ns in namespaceNames" :key="ns" :value="ns">{{ ns }}</a-option>
          </a-select>
          <a-input-search v-model="pvcSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="pvcColumns" :data="filteredPVCs" :loading="pvcLoading" :pagination="{ pageSize: 20, showTotal: true }" row-key="name">
          <template #pvcName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #pvcNs="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.namespace" :mini="true"><span class="copy-text">{{ record.namespace }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.namespace)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #phase="{ record }">
            <a-badge :status="record.phase === 'Bound' ? 'success' : record.phase === 'Pending' ? 'warning' : 'danger'" :text="record.phase" />
          </template>
          <template #pvcTime="{ record }">{{ formatTime(record.createdAt) }}</template>
        </a-table>
      </a-tab-pane>

      <!-- ── PV ── -->
      <a-tab-pane key="pvs" title="PV">
        <div class="toolbar">
          <a-input-search v-model="pvSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="pvColumns" :data="filteredPVs" :loading="pvLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #pvName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #pvClaimRef="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.claimRef || '-'" :mini="true"><span class="copy-text">{{ record.claimRef || '-' }}</span></a-tooltip>
              <a-button v-if="record.claimRef" class="copy-btn" size="mini" type="text" @click="copyText(record.claimRef)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #status="{ record }">
            <a-badge :status="pvStatus(record.status)" :text="record.status" />
          </template>
          <template #pvTime="{ record }">{{ formatTime(record.createdAt) }}</template>
        </a-table>
      </a-tab-pane>

      <!-- ── StorageClass ── -->
      <a-tab-pane key="storageclasses" title="StorageClass">
        <div class="toolbar">
          <a-input-search v-model="scSearch" placeholder="名称搜索..." allow-clear style="width:200px" />
        </div>
        <a-table :columns="scColumns" :data="filteredStorageClasses" :loading="scLoading" :pagination="{ pageSize: 20 }" row-key="name">
          <template #scName="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.name" :mini="true"><span class="copy-text">{{ record.name }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.name)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #scProvisioner="{ record }">
            <div class="copy-cell">
              <a-tooltip :content="record.provisioner" :mini="true"><span class="copy-text">{{ record.provisioner }}</span></a-tooltip>
              <a-button class="copy-btn" size="mini" type="text" @click="copyText(record.provisioner)"><template #icon><icon-copy /></template></a-button>
            </div>
          </template>
          <template #isDefault="{ record }">
            <a-tag v-if="record.isDefault" color="green" size="small">默认</a-tag>
          </template>
          <template #scTime="{ record }">{{ formatTime(record.createdAt) }}</template>
        </a-table>
      </a-tab-pane>

    </a-tabs>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, defineExpose } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconCopy } from '@arco-design/web-vue/es/icon'
import { clusterApi, type PVCInfo, type PVInfo, type StorageClassInfo } from '../../api/cluster'
import { formatTime } from '../../utils/k8sFormat'

defineProps<{ namespaceNames: string[] }>()

const subTab = ref('pvcs')
function handleSubTabChange(key: string | number) {
  const loaders: Record<string, () => void> = {
    pvcs: () => { if (!pvcs.value.length) loadPVCs() },
    pvs: () => { if (!pvs.value.length) loadPVs() },
    storageclasses: () => { if (!storageClasses.value.length) loadStorageClasses() },
  }
  loaders[key as string]?.()
}
function refresh() {
  const map: Record<string, () => void> = { pvcs: loadPVCs, pvs: loadPVs, storageclasses: loadStorageClasses }
  map[subTab.value]?.()
}
defineExpose({ refresh })

// ── PVC ──
const pvcLoading = ref(false); const pvcNs = ref(''); const pvcSearch = ref(''); const pvcs = ref<PVCInfo[]>([])
const filteredPVCs = computed(() => {
  const kw = pvcSearch.value.trim().toLowerCase()
  return kw ? pvcs.value.filter(r => r.name.toLowerCase().includes(kw)) : pvcs.value
})
const pvcColumns = [
  { title: '名称', slotName: 'pvcName', width: 200 },
  { title: '命名空间', slotName: 'pvcNs', width: 150 },
  { title: '状态', slotName: 'phase', width: 90 },
  { title: '容量', dataIndex: 'capacity', width: 90 },
  { title: '存储类', dataIndex: 'storageClass', width: 130 },
  { title: '访问模式', dataIndex: 'accessModes', width: 170 },
  { title: '绑定 PV', dataIndex: 'volumeName', ellipsis: true },
  { title: '创建时间', slotName: 'pvcTime', width: 180 },
]
async function loadPVCs() {
  pvcLoading.value = true
  try { pvcs.value = await clusterApi.listPVCs(pvcNs.value || undefined) as PVCInfo[] }
  catch (e: unknown) { Message.error('加载 PVC 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { pvcLoading.value = false }
}

// ── PV ──
const pvLoading = ref(false); const pvSearch = ref(''); const pvs = ref<PVInfo[]>([])
const filteredPVs = computed(() => {
  const kw = pvSearch.value.trim().toLowerCase()
  return kw ? pvs.value.filter(r => r.name.toLowerCase().includes(kw)) : pvs.value
})
const pvColumns = [
  { title: '名称', slotName: 'pvName', width: 200 },
  { title: '容量', dataIndex: 'capacity', width: 90 },
  { title: '访问模式', dataIndex: 'accessModes', width: 170 },
  { title: '回收策略', dataIndex: 'reclaimPolicy', width: 100 },
  { title: '存储类', dataIndex: 'storageClass', width: 130 },
  { title: '状态', slotName: 'status', width: 100 },
  { title: '绑定 PVC', slotName: 'pvClaimRef', width: 220 },
  { title: '创建时间', slotName: 'pvTime', width: 180 },
]
function pvStatus(status: string) {
  if (status === 'Bound') return 'success'
  if (status === 'Available') return 'normal'
  if (status === 'Released') return 'warning'
  return 'danger'
}
async function loadPVs() {
  pvLoading.value = true
  try { pvs.value = await clusterApi.listPVs() as PVInfo[] }
  catch (e: unknown) { Message.error('加载 PV 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { pvLoading.value = false }
}

// ── StorageClass ──
const scLoading = ref(false); const scSearch = ref(''); const storageClasses = ref<StorageClassInfo[]>([])
const filteredStorageClasses = computed(() => {
  const kw = scSearch.value.trim().toLowerCase()
  return kw ? storageClasses.value.filter(r => r.name.toLowerCase().includes(kw)) : storageClasses.value
})
const scColumns = [
  { title: '名称', slotName: 'scName', width: 200 },
  { title: '默认', slotName: 'isDefault', width: 70 },
  { title: 'Provisioner', slotName: 'scProvisioner' },
  { title: '回收策略', dataIndex: 'reclaimPolicy', width: 120 },
  { title: '绑定模式', dataIndex: 'volumeBindingMode', width: 200 },
  { title: '创建时间', slotName: 'scTime', width: 180 },
]
async function loadStorageClasses() {
  scLoading.value = true
  try { storageClasses.value = await clusterApi.listStorageClasses() as StorageClassInfo[] }
  catch (e: unknown) { Message.error('加载 StorageClass 失败: ' + (e instanceof Error ? e.message : String(e))) }
  finally { scLoading.value = false }
}

async function copyText(text: string) {
  try { await navigator.clipboard.writeText(text); Message.success('已复制') }
  catch { Message.error('复制失败') }
}

// 初始加载
loadPVCs()
</script>

<style scoped>
.toolbar { margin-bottom: 12px; display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.copy-cell { display: flex; align-items: center; gap: 2px; min-width: 0; overflow: hidden; }
.copy-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; min-width: 0; cursor: default; }
.copy-btn { flex-shrink: 0; opacity: 0; transition: opacity 0.15s; }
.copy-cell:hover .copy-btn { opacity: 1; }
</style>
