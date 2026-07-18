<template>
  <div class="system-page">
    <a-card title="集群连接">
      <template #extra>
        <a-tag :color="activeStateColor" style="margin-right: 8px">{{ activeStateLabel }}</a-tag>
        <a-space>
          <a-button
            v-if="activeStatus && activeStatus.activeClusterId"
            size="small"
            :loading="reconnecting"
            :disabled="activeStatus.connected"
            @click="handleReconnectActive"
          >
            <template #icon><icon-refresh /></template>
            重连活跃集群
          </a-button>
          <a-button
            v-if="activeStatus && activeStatus.activeClusterId && activeStatus.connected"
            size="small"
            status="warning"
            :loading="disconnecting"
            @click="handleDisconnectActive"
          >
            <template #icon><icon-close /></template>
            断开活跃集群
          </a-button>
          <a-button size="small" :loading="listLoading" @click="loadAll">
            <template #icon><icon-refresh /></template>
            刷新
          </a-button>
          <a-button type="primary" size="small" @click="openCreate">
            <template #icon><icon-plus /></template>
            新增集群
          </a-button>
        </a-space>
      </template>

      <a-alert v-if="!clusters.length" type="info" style="margin-bottom: 16px">
        尚未注册任何 K3s/K8s 集群。点击右上角「新增集群」粘贴 kubeconfig 或填写 API 地址即可纳管。
      </a-alert>

      <a-table
        :data="clusters"
        :loading="listLoading"
        :pagination="false"
        row-key="id"
        :bordered="{ cell: true }"
        size="small"
      >
        <template #columns>
          <a-table-column title="集群名称" data-index="name">
            <template #cell="{ record }">
              <a-space>
                <span style="font-weight: 500">{{ record.name }}</span>
                <a-tag v-if="record.active" color="green" size="small">活跃</a-tag>
              </a-space>
            </template>
          </a-table-column>
          <a-table-column title="连接方式" :width="120">
            <template #cell="{ record }">
              {{ record.connectMode === 'KUBECONFIG' ? 'kubeconfig' : '手动 Token' }}
            </template>
          </a-table-column>
          <a-table-column title="API Server" data-index="masterUrl">
            <template #cell="{ record }">
              <span style="font-family: monospace; font-size: 12px">
                {{ record.masterUrl || '-' }}
              </span>
            </template>
          </a-table-column>
          <a-table-column title="默认命名空间" data-index="namespace" :width="140" />
          <a-table-column title="连接状态" :width="160">
            <template #cell="{ record }">
              <a-tag v-if="!record.active" color="gray" size="small">未激活</a-tag>
              <a-tag v-else-if="record.connectionState === 'CONNECTED'" color="green" size="small">
                已连接 {{ record.k8sVersion ? `· ${record.k8sVersion}` : '' }}
              </a-tag>
              <a-tag v-else color="red" size="small">连接异常</a-tag>
            </template>
          </a-table-column>
          <a-table-column title="备注" data-index="remark" ellipsis tooltip />
          <a-table-column title="操作" :width="280" fixed="right">
            <template #cell="{ record }">
              <a-space>
                <a-button
                  v-if="!record.active"
                  size="mini"
                  type="primary"
                  :loading="activatingId === record.id"
                  @click="handleActivate(record)"
                >
                  激活
                </a-button>
                <a-button size="mini" @click="openEdit(record)">编辑</a-button>
                <a-button
                  size="mini"
                  :loading="testingId === record.id"
                  @click="handleTest(record)"
                >
                  测试
                </a-button>
                <a-popconfirm
                  :content="record.active
                    ? '该集群当前是活跃集群，删除后控制台将进入离线模式，是否继续？'
                    : '确认删除此集群配置？'"
                  type="warning"
                  @ok="handleDelete(record)"
                >
                  <a-button size="mini" status="danger" :loading="deletingId === record.id">
                    删除
                  </a-button>
                </a-popconfirm>
              </a-space>
            </template>
          </a-table-column>
        </template>
      </a-table>
    </a-card>

    <a-drawer
      v-model:visible="drawerVisible"
      :title="editingId ? `编辑集群：${form.name || ''}` : '新增集群'"
      :width="640"
      :ok-loading="submitting"
      :ok-text="editingId ? '保存' : '新增并连接'"
      unmount-on-close
      @ok="handleSubmit"
      @cancel="drawerVisible = false"
    >
      <a-form :model="form" layout="vertical">
        <a-form-item label="集群名称" required>
          <a-input v-model="form.name" placeholder="例如：生产 K3s / 测试集群" :max-length="100" />
        </a-form-item>
        <a-form-item label="默认命名空间">
          <a-input v-model="form.namespace" placeholder="platform" :max-length="100" />
          <template #extra>控制台在此集群下操作的默认命名空间，留空则使用 platform</template>
        </a-form-item>
        <a-form-item label="连接方式" required>
          <a-radio-group v-model="form.connectMode" type="button">
            <a-radio value="KUBECONFIG">粘贴 kubeconfig</a-radio>
            <a-radio value="MANUAL">手动配置</a-radio>
          </a-radio-group>
        </a-form-item>

        <template v-if="form.connectMode === 'KUBECONFIG'">
          <a-alert type="info" style="margin-bottom: 12px">
            <template #title>在节点上执行：<code>cat ~/.kube/config</code>，将内容粘贴到下方</template>
            若从外部连接，请先将 server 地址中的 <strong>127.0.0.1</strong> 替换为节点实际 IP。
          </a-alert>
          <a-form-item label="kubeconfig 内容" :required="!editingId">
            <a-textarea
              v-model="form.kubeconfigContent"
              :placeholder="editingId
                ? '留空则沿用已保存的 kubeconfig；修改请粘贴完整新内容'
                : '粘贴 ~/.kube/config 内容...'"
              :auto-size="{ minRows: 10, maxRows: 20 }"
              style="font-family: monospace; font-size: 12px"
            />
          </a-form-item>
        </template>

        <template v-else>
          <a-alert type="info" style="margin-bottom: 12px">
            适用于通过 Bearer Token 连接（ServiceAccount 或 K3s node token）。
            K3s 默认使用客户端证书认证，建议优先使用「粘贴 kubeconfig」方式。
          </a-alert>
          <a-form-item label="API Server 地址" required>
            <a-input v-model="form.masterUrl" placeholder="https://192.168.1.100:6443" />
          </a-form-item>
          <a-form-item label="访问 Token（可选）">
            <a-input-password
              v-model="form.token"
              :placeholder="editingId ? '留空则沿用已保存的 Token' : 'Bearer Token'"
            />
          </a-form-item>
          <a-form-item label="跳过 TLS 验证">
            <a-switch v-model="form.trustCerts" />
            <span style="margin-left: 8px; color: #86909c; font-size: 13px">
              仅开发环境或自签名证书时开启
            </span>
          </a-form-item>
        </template>

        <a-form-item label="备注">
          <a-input v-model="form.remark" placeholder="选填，例如所在机房 / 用途" :max-length="255" />
        </a-form-item>
        <a-form-item v-if="!editingId && clusters.length > 0" label="新增后立即激活">
          <a-switch v-model="form.activateOnSuccess" />
          <span style="margin-left: 8px; color: #86909c; font-size: 13px">
            当前已有活跃集群，开启后将切换为此集群（会关闭原集群的 Pod 终端/日志流）
          </span>
        </a-form-item>
        <a-alert v-if="!editingId && clusters.length === 0" type="success">
          当前无任何集群，本次新增的集群将自动激活为活跃集群。
        </a-alert>
      </a-form>
    </a-drawer>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, computed, onMounted } from 'vue'
import { Message } from '@arco-design/web-vue'
import {
  IconRefresh, IconPlus, IconClose,
} from '@arco-design/web-vue/es/icon'
import { useK8sStore } from '../../stores/k8sStore'
import {
  clusterMgmtApi,
  type ClusterItem,
  type ClusterUpsertPayload,
  type ActiveClusterStatus,
} from '../../api/clusterMgmt'

const k8sStore = useK8sStore()

const clusters = ref<ClusterItem[]>([])
const activeStatus = ref<ActiveClusterStatus | null>(null)

const listLoading = ref(false)
const submitting = ref(false)
const reconnecting = ref(false)
const disconnecting = ref(false)
const activatingId = ref<number | null>(null)
const deletingId = ref<number | null>(null)
const testingId = ref<number | null>(null)

const drawerVisible = ref(false)
const editingId = ref<number | null>(null)

interface ClusterForm extends ClusterUpsertPayload {
  name: string
  connectMode: 'KUBECONFIG' | 'MANUAL'
  kubeconfigContent: string
  masterUrl: string
  token: string
  trustCerts: boolean
  namespace: string
  remark: string
  activateOnSuccess: boolean
}

const emptyForm: ClusterForm = {
  name: '',
  connectMode: 'KUBECONFIG',
  kubeconfigContent: '',
  masterUrl: '',
  token: '',
  trustCerts: false,
  namespace: '',
  remark: '',
  activateOnSuccess: false,
}
const form = reactive<ClusterForm>({ ...emptyForm })

const activeStateLabel = computed(() => {
  const s = activeStatus.value
  if (!s || !s.anyClusterRegistered) return '未注册任何集群'
  if (!s.activeClusterId) return '无活跃集群'
  if (s.connected) return `${s.activeClusterName} · 已连接${s.k8sVersion ? ` · ${s.k8sVersion}` : ''}`
  return `${s.activeClusterName} · 未连接`
})

const activeStateColor = computed(() => {
  const s = activeStatus.value
  if (!s || !s.activeClusterId) return 'orangered'
  return s.connected ? 'green' : 'red'
})

function resetForm() {
  Object.assign(form, emptyForm)
}

function openCreate() {
  editingId.value = null
  resetForm()
  // 首次添加时强制激活；已有集群则默认不激活，由用户主动勾选
  form.activateOnSuccess = clusters.value.length === 0
  drawerVisible.value = true
}

function openEdit(record: ClusterItem) {
  editingId.value = record.id
  resetForm()
  form.name = record.name
  form.connectMode = record.connectMode
  form.masterUrl = record.masterUrl ?? ''
  form.namespace = record.namespace ?? ''
  form.trustCerts = Boolean(record.trustCerts)
  form.remark = record.remark ?? ''
  // 编辑模式 kubeconfig / token 留空即沿用原值
  drawerVisible.value = true
}

function buildPayload(): ClusterUpsertPayload {
  const payload: ClusterUpsertPayload = {
    name: form.name.trim(),
    connectMode: form.connectMode,
    namespace: form.namespace.trim() || null,
    remark: form.remark?.trim() || null,
    activateOnSuccess: form.activateOnSuccess,
  }
  if (form.connectMode === 'KUBECONFIG') {
    const kc = form.kubeconfigContent.trim()
    if (kc) payload.kubeconfigContent = kc
  } else {
    payload.masterUrl = form.masterUrl.trim()
    if (form.token.trim()) payload.token = form.token.trim()
    payload.trustCerts = form.trustCerts
  }
  return payload
}

async function loadAll() {
  listLoading.value = true
  try {
    const [list, active] = await Promise.all([
      clusterMgmtApi.list(),
      clusterMgmtApi.getActiveStatus(),
    ])
    clusters.value = list
    activeStatus.value = active
    k8sStore.applyActiveStatus(active)
  } catch (err: unknown) {
    Message.error('加载集群列表失败: ' + (err instanceof Error ? err.message : String(err)))
  } finally {
    listLoading.value = false
  }
}

/**
 * 活跃集群变更后强制整页重载：后端已按 cluster_id 完成数据隔离，但前端各页面仍缓存着上一集群
 * 的部署/告警/监控列表（Pinia、ref、轮询）；最安全、确定的做法就是让浏览器把所有 store 与 WebSocket
 * 重新初始化一次，避免"切完集群首屏仍显示旧数据"的视觉串扰。
 */
function reloadAfterClusterSwitch(reason: string) {
  Message.info({ content: `${reason}，正在刷新控制台…`, duration: 1200 })
  setTimeout(() => {
    window.location.reload()
  }, 600)
}

async function handleSubmit() {
  if (!form.name.trim()) {
    Message.warning('请填写集群名称')
    return
  }
  if (form.connectMode === 'KUBECONFIG' && !editingId.value && !form.kubeconfigContent.trim()) {
    Message.warning('请粘贴 kubeconfig 内容')
    return
  }
  if (form.connectMode === 'MANUAL' && !form.masterUrl.trim()) {
    Message.warning('请填写 API Server 地址')
    return
  }
  submitting.value = true
  try {
    const payload = buildPayload()
    let activeSwitched = false
    if (editingId.value) {
      await clusterMgmtApi.update(editingId.value, payload)
      Message.success('集群配置已更新')
      // 编辑的若是活跃集群，后端已用新参数重建 client，前端缓存需刷新
      const edited = clusters.value.find((c) => c.id === editingId.value)
      activeSwitched = Boolean(edited?.active)
    } else {
      await clusterMgmtApi.create(payload)
      Message.success('集群已添加' + (payload.activateOnSuccess ? '并激活' : ''))
      // 新增即激活（或首个集群被强制激活）时触发刷新
      activeSwitched = Boolean(payload.activateOnSuccess) || clusters.value.length === 0
    }
    drawerVisible.value = false
    if (activeSwitched) {
      reloadAfterClusterSwitch('活跃集群已变更')
      return
    }
    await loadAll()
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    Message.error('提交失败: ' + (e.details || e.message))
  } finally {
    submitting.value = false
  }
}

async function handleActivate(record: ClusterItem) {
  activatingId.value = record.id
  try {
    await clusterMgmtApi.activate(record.id)
    reloadAfterClusterSwitch(`已切换活跃集群到「${record.name}」`)
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    Message.error('激活失败: ' + (e.details || e.message))
    activatingId.value = null
  }
}

async function handleDelete(record: ClusterItem) {
  deletingId.value = record.id
  try {
    await clusterMgmtApi.remove(record.id)
    Message.success(`已删除集群「${record.name}」`)
    // 删除的是当前活跃集群会导致控制台进入离线态，各视图需要重新拉取
    if (record.active) {
      reloadAfterClusterSwitch('活跃集群已删除')
      return
    }
    await loadAll()
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    Message.error('删除失败: ' + (e.details || e.message))
  } finally {
    deletingId.value = null
  }
}

async function handleTest(record: ClusterItem) {
  testingId.value = record.id
  try {
    const res = await clusterMgmtApi.test(record.id)
    Message.success(`连接成功：${res.k8sVersion || '未知版本'}`)
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    Message.error('连接失败: ' + (e.details || e.message))
  } finally {
    testingId.value = null
  }
}

async function handleReconnectActive() {
  reconnecting.value = true
  try {
    await clusterMgmtApi.reconnectActive()
    Message.success('已重新连接活跃集群')
    await loadAll()
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    Message.error('重连失败: ' + (e.details || e.message))
  } finally {
    reconnecting.value = false
  }
}

async function handleDisconnectActive() {
  disconnecting.value = true
  try {
    await clusterMgmtApi.disconnectActive()
    Message.success('已断开活跃集群会话（配置仍保留）')
    await loadAll()
  } catch (err: unknown) {
    const e = err as Error & { details?: string }
    Message.error('断开失败: ' + (e.details || e.message))
  } finally {
    disconnecting.value = false
  }
}

onMounted(() => {
  loadAll()
})
</script>

<style scoped>
.system-page { min-height: 100%; }
</style>
