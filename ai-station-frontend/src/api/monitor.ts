import request from './index'

/** 与后端 {@code K8sConnectionState} 枚举一致 */
export type K8sConnectionState = 'NOT_CONFIGURED' | 'ERROR' | 'CONNECTED'

export interface EnumOption {
  code: string
  displayName: string
}

export interface AlertMeta {
  levels: EnumOption[]
  ruleTypes: EnumOption[]
}

export interface AlertRuleResponse {
  id: number
  name: string
  ruleType: string
  ruleTypeDisplayName: string
  level: string
  levelDisplayName: string
  threshold: number | null
  durationSec: number | null
  enabled: boolean
  description: string
  createdAt: string
  updatedAt: string
}

export interface AlertEventResponse {
  id: number
  ruleId: number
  ruleName: string
  level: string
  levelDisplayName: string
  targetName: string
  targetType: string
  namespace: string
  message: string
  status: string
  firedAt: string
  resolvedAt: string | null
  createdAt: string
}

export interface PageResponse<T> {
  pagination: {
    totalItems: number
    totalPages: number
    page: number
    size: number
    nextPage: number
  }
  items: T[]
}

export interface NodeInfo {
  name: string
  status: string
  capacity: Record<string, string>
  allocatable: Record<string, string>
  creationTime: string
  labels: Record<string, string>
  cpuUsage?: string
  memoryUsage?: string
}

export interface PodStatus {
  name: string
  namespace: string
  phase: string
  restartCount: number
  nodeName: string
  labels: Record<string, string>
  lastRestartTime?: string
  cpuUsage?: string
  memoryUsage?: string
  cpuLimit?: string
  memoryLimit?: string
  gpuCount?: number | null
}

export interface MonitorOverview {
  /** 是否与集群健康连通（等价于状态枚举为 CONNECTED） */
  k8sConnected: boolean
  /** 与 Java `MonitorOverviewResponse.K8sConnectionStateEnum` 一致，JSON 键为 `k8sConnectionStateEnum` */
  k8sConnectionStateEnum?: K8sConnectionState
  /** 数据库中是否已注册任意集群（未注册时顶栏显示「未配置」引导用户去添加） */
  k8sStoredConfigPresent?: boolean
  /** 当前活跃集群主键，未激活任何集群时为 null */
  activeClusterId?: number | null
  /** 当前活跃集群名称，供顶栏 Tag 显示 */
  activeClusterName?: string | null
  /** 本系统台账：总部署数（含服务实例与 Job 任务） */
  totalDeployments: number
  /** 本系统台账：常驻服务实例数 */
  serviceCount: number
  /** 本系统台账：Job 任务数 */
  jobTaskCount: number
  /** 本系统台账：运行中 */
  runningCount: number
  /** 本系统台账：故障数 */
  failedCount: number
  deployingCount: number
  totalNodes: number
  readyNodes: number
  activeAlerts: number
  /** 集群工作负载总数（Deployment + StatefulSet + Job） */
  clusterTotalWorkloads: number
  /** 集群运行中工作负载数 */
  clusterRunningWorkloads: number
  /** 集群故障工作负载数 */
  clusterFailedWorkloads: number
  nodes: NodeInfo[]
  pods: PodStatus[]
}

export interface GpuNodeResponse {
  name: string
  gpuTotal: number | null
  gpuAllocatable: number | null
  gpuMaxTempCelsius: number
}

export interface NamespaceInfo {
  name: string
  phase: string
  createdAt: string
  managedByStation: boolean
  labels: Record<string, string>
}

export const namespaceApi = {
  list: () => request.get<NamespaceInfo[]>('/v1/namespaces'),
  create: (name: string) => request.post<{ message: string }>('/v1/namespaces', null, { params: { name } }),
  updateLabels: (name: string, labels: Record<string, string>) =>
    request.patch<{ message: string }>(`/v1/namespaces/${name}/labels`, labels),
  remove: (name: string) => request.delete<{ message: string }>(`/v1/namespaces/${name}`),
}

export const monitorApi = {
  getOverview: () => request.get<MonitorOverview>('/v1/monitor/overview'),
  listNodes: () => request.get<NodeInfo[]>('/v1/nodes'),
  listPods: (namespace?: string) =>
    request.get<PodStatus[]>('/v1/monitor/pods', {
      params: namespace ? { namespace } : {},
    }),
  listGpuMetrics: () => request.get<GpuNodeResponse[]>('/v1/monitor/gpu'),
}

export const alertApi = {
  getMeta: () => request.get<AlertMeta>('/v1/alerts/meta'),
  getRulesPage: (params?: Record<string, unknown>) =>
    request.get<PageResponse<AlertRuleResponse>>('/v1/alerts/rules/page', { params }),
  getRuleById: (id: number) =>
    request.get<AlertRuleResponse>(`/v1/alerts/rules/${id}`),
  createRule: (data: Record<string, unknown>) =>
    request.post<AlertRuleResponse>('/v1/alerts/rules', data),
  updateRule: (id: number, data: Record<string, unknown>) =>
    request.put<AlertRuleResponse>(`/v1/alerts/rules/${id}`, data),
  toggleRule: (id: number, enabled: boolean) =>
    request.patch(`/v1/alerts/rules/${id}/toggle`, null, { params: { enabled } }),
  deleteRule: (id: number) =>
    request.delete(`/v1/alerts/rules/${id}`),
  getEventsPage: (params?: Record<string, unknown>) =>
    request.get<PageResponse<AlertEventResponse>>('/v1/alerts/events/page', { params }),
  listFiringEvents: () =>
    request.get<AlertEventResponse[]>('/v1/alerts/events/firing'),
  resolveEvent: (id: number) =>
    request.post(`/v1/alerts/events/${id}/resolve`),
  batchResolveEvents: (ids: number[]) =>
    request.post('/v1/alerts/events/batch-resolve', ids),
}
