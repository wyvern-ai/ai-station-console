import request from './index'
import type { K8sConnectionState } from './monitor'

/** 与后端 `k8s_cluster.connect_mode` 字段一致 */
export type ClusterConnectMode = 'KUBECONFIG' | 'MANUAL'

/** 与 Java {@code ClusterResponse} 对齐 */
export interface ClusterItem {
  id: number
  name: string
  connectMode: ClusterConnectMode
  masterUrl: string | null
  namespace: string
  trustCerts: boolean
  active: boolean
  connectionState: K8sConnectionState | null
  k8sVersion: string | null
  message: string | null
  remark: string | null
  createdAt: string
  updatedAt: string
}

/** 与 Java {@code ActiveClusterStatusResponse} 对齐 */
export interface ActiveClusterStatus {
  connected: boolean
  anyClusterRegistered: boolean
  activeClusterId: number | null
  activeClusterName: string | null
  masterUrl: string | null
  namespace: string | null
  k8sVersion: string | null
  connectMode: ClusterConnectMode | null
  connectionState: K8sConnectionState
  message: string | null
}

/** 与 Java {@code ClusterUpsertRequest} 对齐 */
export interface ClusterUpsertPayload {
  name: string
  connectMode: ClusterConnectMode
  kubeconfigContent?: string | null
  masterUrl?: string | null
  token?: string | null
  trustCerts?: boolean
  namespace?: string | null
  remark?: string | null
  /** 首次添加（无其他活跃集群）时后端会强制置为 true */
  activateOnSuccess?: boolean
}

export const clusterMgmtApi = {
  list: () => request.get<ClusterItem[]>('/v1/system/clusters'),
  getActiveStatus: () => request.get<ActiveClusterStatus>('/v1/system/clusters/active'),
  create: (data: ClusterUpsertPayload) =>
    request.post<ClusterItem>('/v1/system/clusters', data),
  update: (id: number, data: ClusterUpsertPayload) =>
    request.put<ClusterItem>(`/v1/system/clusters/${id}`, data),
  remove: (id: number) =>
    request.delete<void>(`/v1/system/clusters/${id}`),
  activate: (id: number) =>
    request.post<ActiveClusterStatus>(`/v1/system/clusters/${id}/activate`),
  disconnectActive: () =>
    request.delete<ActiveClusterStatus>('/v1/system/clusters/active/connection'),
  reconnectActive: () =>
    request.post<ActiveClusterStatus>('/v1/system/clusters/active/reconnect'),
  test: (id: number) =>
    request.post<{ k8sVersion: string }>(`/v1/system/clusters/${id}/test`),
}
