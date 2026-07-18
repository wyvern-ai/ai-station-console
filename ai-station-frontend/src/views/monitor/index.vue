<template>
  <div class="monitor-page">
    <page-header title="监控看板">
      <template #actions>
        <a-button :loading="loading" @click="loadAll">
          <template #icon><icon-refresh /></template>
          刷新
        </a-button>
      </template>
    </page-header>

    <a-spin v-if="loading && !overview" style="width:100%; padding:60px 0; text-align:center" />

    <a-result v-else-if="loadError" status="error" :title="loadError" style="padding: 60px 0">
      <template #extra>
        <a-button type="primary" @click="loadAll">重新加载</a-button>
      </template>
    </a-result>

    <template v-else-if="overview">
      <!-- 统计卡片 第一行：本系统资产 -->
      <a-row :gutter="16" style="margin-bottom: 12px">
        <a-col :span="8">
          <a-card class="stat-card stat-card--blue">
            <a-statistic
              title="常驻服务"
              :value="overview.serviceCount"
              :value-style="{ fontSize: '32px', color: '#165dff' }"
            />
            <div class="stat-sub">
              集群工作负载总数：<span class="stat-sub-val">{{ overview.clusterTotalWorkloads }}</span>
            </div>
          </a-card>
        </a-col>
        <a-col :span="8">
          <a-card class="stat-card stat-card--purple">
            <a-statistic
              title="Job 任务"
              :value="overview.jobTaskCount"
              :value-style="{ fontSize: '32px', color: '#722ed1' }"
            />
            <div class="stat-sub">按需触发，不占常驻资源</div>
          </a-card>
        </a-col>
        <a-col :span="8">
          <a-card class="stat-card" :class="overview.activeAlerts > 0 ? 'stat-card--warn' : ''">
            <a-statistic
              title="活跃告警"
              :value="overview.activeAlerts"
              :value-style="{ fontSize: '32px', color: overview.activeAlerts > 0 ? '#ff7d00' : '#86909c' }"
            />
            <div class="stat-sub">&nbsp;</div>
          </a-card>
        </a-col>
      </a-row>

      <!-- 统计卡片 第二行：集群运行状态 -->
      <a-row :gutter="16" style="margin-bottom: 20px">
        <a-col :span="8">
          <a-card class="stat-card stat-card--green">
            <a-statistic
              title="运行中（服务实例）"
              :value="overview.runningCount"
              :value-style="{ fontSize: '28px', color: '#00b42a' }"
            />
            <div class="stat-sub">
              集群运行中工作负载：<span class="stat-sub-val">{{ overview.clusterRunningWorkloads }}</span>
            </div>
          </a-card>
        </a-col>
        <a-col :span="8">
          <a-card class="stat-card" :class="overview.failedCount > 0 ? 'stat-card--danger' : ''">
            <a-statistic
              title="故障（服务实例）"
              :value="overview.failedCount"
              :value-style="{ fontSize: '28px', color: overview.failedCount > 0 ? '#f53f3f' : '#86909c' }"
            />
            <div class="stat-sub">
              集群故障工作负载：<span class="stat-sub-val">{{ overview.clusterFailedWorkloads }}</span>
            </div>
          </a-card>
        </a-col>
        <a-col :span="8">
          <a-card class="stat-card">
            <a-statistic
              title="部署中"
              :value="overview.deployingCount"
              :value-style="{ fontSize: '28px', color: '#165dff' }"
            />
            <div class="stat-sub">
              节点：{{ overview.readyNodes }} / {{ overview.totalNodes }} 就绪
            </div>
          </a-card>
        </a-col>
      </a-row>

      <!-- 节点状态 -->
      <a-row :gutter="16" style="margin-bottom: 16px">
        <a-col :span="24">
          <a-card title="节点状态">
            <a-table
              :columns="nodeColumns"
              :data="overview.nodes"
              :pagination="false"
              row-key="name"
              size="small"
            >
              <template #status="{ record }">
                <a-badge
                  :status="record.status === 'Ready' ? 'success' : 'danger'"
                  :text="record.status as string"
                />
              </template>
              <template #capacity="{ record }">
                <span>CPU: {{ formatCpu(record.capacity?.cpu) }} / 内存: {{ formatMemory(record.capacity?.memory) }}</span>
              </template>
              <template #usage="{ record }">
                <span v-if="record.cpuUsage">
                  CPU: {{ formatCpu(record.cpuUsage) }}
                  <a-tag v-if="nodeCpuPct(record) !== null" size="small" :color="usageColor(nodeCpuPct(record)!)">
                    {{ nodeCpuPct(record) }}%
                  </a-tag>
                  &nbsp;/ 内存: {{ formatMemory(record.memoryUsage) }}
                  <a-tag v-if="nodeMemPct(record) !== null" size="small" :color="usageColor(nodeMemPct(record)!)">
                    {{ nodeMemPct(record) }}%
                  </a-tag>
                </span>
                <span v-else style="color:#86909c">暂无数据</span>
              </template>
            </a-table>
          </a-card>
        </a-col>
      </a-row>

      <!-- GPU 专属面板 -->
      <a-card title="GPU 资源" style="margin-bottom: 16px" :loading="gpuLoading">
        <template #extra>
          <a-tag v-if="gpuNodes.length > 0" color="blue" size="small">
            {{ gpuNodes.length }} 个 GPU 节点
          </a-tag>
        </template>
        <a-empty v-if="!gpuLoading && gpuNodes.length === 0" description="未检测到 GPU 节点（需配置 nvidia.com/gpu 或 ascend.com/gpu 资源）" />
        <a-row v-else :gutter="16">
          <a-col
            v-for="node in gpuNodes"
            :key="node.name"
            :span="12"
            style="margin-bottom: 16px"
          >
            <a-card class="gpu-card" :title="node.name" size="small">
              <a-descriptions :column="2" size="small">
                <a-descriptions-item label="GPU 总量">
                  {{ node.gpuTotal ?? '-' }} 块
                </a-descriptions-item>
                <a-descriptions-item label="GPU 最高温度">
                  <span :class="tempColor(node.gpuMaxTempCelsius)">
                    {{ node.gpuMaxTempCelsius >= 0
                        ? `${node.gpuMaxTempCelsius}°C`
                        : '暂无数据（未安装 DCGM）' }}
                  </span>
                </a-descriptions-item>
              </a-descriptions>
            </a-card>
          </a-col>
        </a-row>
      </a-card>

      <!-- Pod 状态 -->
      <a-card title="Pod 状态">
        <a-table
          :columns="podColumns"
          :data="overview.pods"
          :pagination="{ pageSize: 10 }"
          :row-key="(record: PodStatus) => `${record.namespace}/${record.name}`"
          size="small"
        >
          <template #phase="{ record }">
            <a-badge
              :status="phaseBadge(record.phase as string)"
              :text="record.phase as string"
            />
          </template>
          <template #cpuUsage="{ record }">
            <span v-if="record.cpuUsage">
              {{ formatCpu(record.cpuUsage) }}
              <a-tag
                v-if="podCpuPct(record) !== null"
                size="small"
                :color="usageColor(podCpuPct(record)!)"
              >{{ podCpuPct(record) }}%</a-tag>
            </span>
            <span v-else style="color:#86909c">-</span>
          </template>
          <template #memoryUsage="{ record }">
            <span v-if="record.memoryUsage">
              {{ formatMemory(record.memoryUsage) }}
              <a-tag
                v-if="podMemPct(record) !== null"
                size="small"
                :color="usageColor(podMemPct(record)!)"
              >{{ podMemPct(record) }}%</a-tag>
            </span>
            <span v-else style="color:#86909c">-</span>
          </template>
          <template #gpuCount="{ record }">
            <span v-if="record.gpuCount && record.gpuCount > 0" style="font-weight:500">
              {{ record.gpuCount }}
            </span>
            <span v-else style="color:#86909c">-</span>
          </template>
        </a-table>
      </a-card>
    </template>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconRefresh } from '@arco-design/web-vue/es/icon'
import { monitorApi, type MonitorOverview, type GpuNodeResponse, type NodeInfo, type PodStatus } from '../../api/monitor'
import { parseCpuCores, parseMemoryBytes, calcPercent, formatCpu, formatMemory, usageColor } from '../../utils/k8sFormat'
import { useK8sStore } from '../../stores/k8sStore'
import PageHeader from '../../components/common/PageHeader.vue'

const k8sStore = useK8sStore()

const loading = ref(false)
const gpuLoading = ref(false)
const loadError = ref('')
const overview = ref<MonitorOverview | null>(null)
const gpuNodes = ref<GpuNodeResponse[]>([])
let timer: ReturnType<typeof setInterval> | null = null

const nodeColumns = [
  { title: '节点名称', dataIndex: 'name' },
  { title: '状态', slotName: 'status', width: 110 },
  { title: '资源容量', slotName: 'capacity' },
  { title: '实时使用', slotName: 'usage' },
]

const podColumns = [
  { title: 'Pod 名称', dataIndex: 'name', ellipsis: true, width: 280 },
  { title: '命名空间', dataIndex: 'namespace', width: 130, ellipsis: true },
  { title: '所在节点', dataIndex: 'nodeName', width: 120, ellipsis: true },
  { title: '状态', slotName: 'phase', width: 110 },
  { title: 'CPU 使用', slotName: 'cpuUsage', width: 150 },
  { title: '内存使用', slotName: 'memoryUsage', width: 150 },
  { title: 'GPU', slotName: 'gpuCount', width: 70 },
  { title: '重启次数', dataIndex: 'restartCount', width: 90 },
]

function nodeCpuPct(record: NodeInfo): number | null {
  return calcPercent(parseCpuCores(record.cpuUsage), parseCpuCores(record.capacity?.cpu))
}

function nodeMemPct(record: NodeInfo): number | null {
  return calcPercent(parseMemoryBytes(record.memoryUsage), parseMemoryBytes(record.capacity?.memory))
}

function podCpuPct(record: PodStatus): number | null {
  return calcPercent(parseCpuCores(record.cpuUsage), parseCpuCores(record.cpuLimit))
}

function podMemPct(record: PodStatus): number | null {
  return calcPercent(parseMemoryBytes(record.memoryUsage), parseMemoryBytes(record.memoryLimit))
}

function phaseBadge(phase: string) {
  const map: Record<string, string> = {
    Running: 'success', Pending: 'warning', Failed: 'danger',
    Succeeded: 'normal', Unknown: 'default',
  }
  return map[phase] || 'default'
}

function tempColor(temp: number) {
  if (temp < 0) return 'temp-unknown'
  if (temp >= 85) return 'temp-danger'
  if (temp >= 70) return 'temp-warning'
  return 'temp-normal'
}

async function loadOverview() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await monitorApi.getOverview() as MonitorOverview
    overview.value = data
    k8sStore.applyOverview(data)
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : String(err)
    if (!overview.value) {
      loadError.value = `获取监控数据失败：${msg}`
    } else {
      Message.error(`刷新监控数据失败：${msg}`)
    }
  } finally {
    loading.value = false
  }
}

async function loadGpu() {
  gpuLoading.value = true
  try {
    gpuNodes.value = await monitorApi.listGpuMetrics()
  } catch {
    gpuNodes.value = []
  } finally {
    gpuLoading.value = false
  }
}

async function loadAll() {
  await Promise.all([loadOverview(), loadGpu()])
}

onMounted(() => {
  loadAll()
  timer = setInterval(loadAll, 30000)
})

onUnmounted(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.monitor-page { min-height: 100%; }

.stat-card {
  height: 100%;
  display: flex;
  flex-direction: column;
  border-left: 3px solid transparent;
}
.stat-card :deep(.arco-card-body) {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}
.stat-card :deep(.arco-statistic-title) { color: #86909c; font-size: 13px; }

.stat-card--blue  { border-left-color: #165dff; }
.stat-card--green { border-left-color: #00b42a; }
.stat-card--purple{ border-left-color: #722ed1; }
.stat-card--warn  { border-left-color: #ff7d00; }
.stat-card--danger{ border-left-color: #f53f3f; }

.stat-sub {
  margin-top: 6px;
  font-size: 12px;
  color: #86909c;
  min-height: 18px;
}
.stat-sub-val {
  font-weight: 600;
  color: #4e5969;
}

.gpu-card { background: var(--color-fill-2); }

.temp-normal { color: #00b42a; font-weight: 500; }
.temp-warning { color: #ff7d00; font-weight: 500; }
.temp-danger { color: #f53f3f; font-weight: 600; }
.temp-unknown { color: #86909c; }
</style>
