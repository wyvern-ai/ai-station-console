import request from './index'

export interface EnumOption {
  code: string
  displayName: string
}

export interface DeploymentMeta {
  statuses: EnumOption[]
}

export interface Deployment {
  id: number
  instanceName: string
  namespace: string
  templateKey: string
  templateName: string
  status: string
  statusDisplayName: string
  cpuLimit: string
  memoryLimit: string
  gpuCount: number
  replicas: number
  nodeName: string
  remark: string
  createdAt: string
  updatedAt: string
  createdBy: string
}

export interface DeploymentDetail extends Deployment {
  configJson: string
  resourceJson: string
}

export interface DeploymentCreateRequest {
  instanceName: string
  namespace: string
  templateKey: string
  replicas: number
  nodeName?: string
  remark?: string
  config: Record<string, unknown>
  /** 预览步骤中用户微调后的多文档 YAML；传入则部署按此应用集群 */
  manifestYaml?: string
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

export interface Workload {
  name: string
  kind: 'Deployment' | 'StatefulSet' | 'Job'
  namespace: string
  desiredReplicas: number | null
  readyReplicas: number | null
  images: string[]
  status: string
  creationTime: string
  managedByStation: boolean
}

export interface WorkloadPod {
  name: string
  phase: string
  containers: string[]
}

export const workloadApi = {
  list: (namespace?: string) =>
    request.get<Workload[]>('/v1/workloads', { params: namespace ? { namespace } : {} }),
  listPods: (namespace: string, kind: string, name: string) =>
    request.get<WorkloadPod[]>('/v1/workloads/pods', { params: { namespace, kind, name } }),
  getPodLogs: (namespace: string, pod: string, container?: string, tail = 200) =>
    request.get<string>('/v1/workloads/pods/logs', { params: { namespace, pod, container, tail } }),
}

export const deploymentApi = {
  getMeta: () => request.get<DeploymentMeta>('/v1/deployments/meta'),
  getPage: (params: Record<string, unknown>) =>
    request.get<PageResponse<Deployment>>('/v1/deployments/page', { params }),
  getById: (id: number) => request.get<DeploymentDetail>(`/v1/deployments/${id}`),
  deploy: (data: DeploymentCreateRequest) => request.post<DeploymentDetail>('/v1/deployments', data),
  delete: (id: number) => request.delete(`/v1/deployments/${id}`),
  restart: (id: number) => request.post(`/v1/deployments/${id}/restart`),
  scale: (id: number, replicas: number) =>
    request.post(`/v1/deployments/${id}/scale`, null, { params: { replicas } }),
  syncStatus: (id: number) => request.post<{ status: string }>(`/v1/deployments/${id}/sync-status`),
  listEvents: (id: number) => request.get<Record<string, unknown>[]>(`/v1/deployments/${id}/events`),
  preview: (data: DeploymentCreateRequest) => request.post<string[]>('/v1/deployments/preview', data),
  applyConfig: (id: number, data: DeploymentCreateRequest) =>
    request.put(`/v1/deployments/${id}/config`, data),
  applyRawYaml: (id: number, rawYaml: string) =>
    request.put(`/v1/deployments/${id}/raw-yaml`, { yaml: rawYaml }),
}
