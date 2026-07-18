import { defineStore } from 'pinia'
import { ref } from 'vue'
import request from '../api/index'
import type { K8sConnectionState, MonitorOverview } from '../api/monitor'
import type { ActiveClusterStatus } from '../api/clusterMgmt'

/**
 * 功能说明：K8s 活跃集群状态 Store
 *
 * <p>多集群重构后，此 Store 不再承载具体连接参数（kubeconfig / Token 等），
 * 只关心三件事：</p>
 * <ol>
 *   <li>当前活跃集群是谁（id + name + namespace），用于顶栏 Tag 等 UI 展示；</li>
 *   <li>活跃集群是否连通（{@link connectionState}），用于色块与告警提示；</li>
 *   <li>系统中是否已注册任意集群（{@link anyClusterRegistered}），
 *       用于区分「从未配置」vs「已配置但未连接」两种场景。</li>
 * </ol>
 */
export const useK8sStore = defineStore('k8s', () => {
  const connectionState = ref<K8sConnectionState | 'UNKNOWN'>('UNKNOWN')
  /**
   * 是否已在 `k8s_cluster` 表中注册过任何一个集群：
   * 为 true 但 connectionState ≠ CONNECTED 时，顶栏提示「未连接」而非「未配置」。
   */
  const anyClusterRegistered = ref(false)

  const activeClusterId = ref<number | null>(null)
  const activeClusterName = ref<string | null>(null)
  const activeClusterNamespace = ref<string | null>(null)

  /** 从 overview 返回中同步（避免额外发一次 /clusters/active） */
  function applyOverview(data: Partial<MonitorOverview> | null) {
    if (!data) return
    const raw = data.k8sConnectionStateEnum
    if (raw === 'NOT_CONFIGURED' || raw === 'ERROR' || raw === 'CONNECTED') {
      connectionState.value = raw
    } else if (data.k8sConnected) {
      connectionState.value = 'CONNECTED'
    } else {
      connectionState.value = 'ERROR'
    }
    anyClusterRegistered.value = Boolean(data.k8sStoredConfigPresent)
    activeClusterId.value = data.activeClusterId ?? null
    activeClusterName.value = data.activeClusterName ?? null
  }

  /** 从集群管理接口返回的活跃集群状态中同步 */
  function applyActiveStatus(s: ActiveClusterStatus | null) {
    if (!s) return
    const cs = s.connectionState
    if (cs === 'NOT_CONFIGURED' || cs === 'ERROR' || cs === 'CONNECTED') {
      connectionState.value = cs
    } else if (s.connected) {
      connectionState.value = 'CONNECTED'
    } else {
      connectionState.value = s.anyClusterRegistered ? 'ERROR' : 'NOT_CONFIGURED'
    }
    anyClusterRegistered.value = s.anyClusterRegistered
    activeClusterId.value = s.activeClusterId
    activeClusterName.value = s.activeClusterName
    activeClusterNamespace.value = s.namespace
  }

  async function refresh() {
    try {
      const data = await request.get<MonitorOverview>('/v1/monitor/overview')
      applyOverview(data)
    } catch {
      connectionState.value = 'ERROR'
      anyClusterRegistered.value = false
      activeClusterId.value = null
      activeClusterName.value = null
    }
  }

  return {
    connectionState,
    anyClusterRegistered,
    activeClusterId,
    activeClusterName,
    activeClusterNamespace,
    refresh,
    applyOverview,
    applyActiveStatus,
  }
})
