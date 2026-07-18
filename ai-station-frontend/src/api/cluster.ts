import request from './index'

export interface PVCInfo {
  name: string
  namespace: string
  storageClass: string
  accessModes: string
  phase: string        // Bound | Pending | Lost
  capacity: string
  volumeName: string
  createdAt: string
}

export interface ServiceInfo {
  name: string
  namespace: string
  type: string         // ClusterIP | NodePort | LoadBalancer | ExternalName
  clusterIP: string
  externalIP: string
  ports: string[]
  createdAt: string
}

export interface ClusterEvent {
  namespace: string
  type: string         // Warning | Normal
  reason: string
  message: string
  objectKind: string
  objectName: string
  count: number
  lastTime: string
}

export interface ConfigMapInfo {
  name: string
  namespace: string
  keyCount: number
  keys: string[]
  data: Record<string, string>
  createdAt: string
}

export interface IngressInfo {
  name: string
  namespace: string
  ingressClass: string
  rules: string[]    // "host/path → svc:port"
  createdAt: string
}

export interface StorageClassInfo {
  name: string
  provisioner: string
  reclaimPolicy: string
  volumeBindingMode: string
  isDefault: boolean
  createdAt: string
}

export interface SecretInfo {
  name: string
  namespace: string
  type: string       // Opaque | kubernetes.io/service-account-token | kubernetes.io/dockerconfigjson 等
  keyCount: number
  keys: string[]     // 只有 key 名，不含 value（安全）
  createdAt: string
}

export interface PodInfo {
  name: string
  namespace: string
  nodeName: string
  phase: string      // Running | Pending | Succeeded | Failed | Unknown
  ready: string      // "X/Y"
  restarts: number
  containers: string[]
  createdAt: string
}

export interface DaemonSetInfo {
  name: string
  namespace: string
  desired: number
  ready: number
  status: string
  images: string[]
  createdAt: string
}

export interface ReplicaSetInfo {
  name: string
  namespace: string
  desired: number
  ready: number
  owner: string      // 所属 Deployment 名称
  images: string[]
  createdAt: string
}

export interface CronJobInfo {
  name: string
  namespace: string
  schedule: string
  suspend: boolean
  active: number
  lastRun: string
  createdAt: string
}

export interface PVInfo {
  name: string
  capacity: string
  accessModes: string
  reclaimPolicy: string
  storageClass: string
  status: string     // Available | Bound | Released | Failed
  claimRef: string   // "namespace/name"
  createdAt: string
}

export interface EndpointInfo {
  name: string
  namespace: string
  addresses: string[]   // ["IP:port", ...]
  createdAt: string
}

export const clusterApi = {
  listPVCs: (namespace?: string) =>
    request.get<PVCInfo[]>('/v1/cluster/pvcs', { params: namespace ? { namespace } : {} }),
  listServices: (namespace?: string) =>
    request.get<ServiceInfo[]>('/v1/cluster/services', { params: namespace ? { namespace } : {} }),
  listEvents: (namespace?: string, type?: string) =>
    request.get<ClusterEvent[]>('/v1/cluster/events', {
      params: { ...(namespace ? { namespace } : {}), ...(type ? { type } : {}) },
    }),
  listConfigMaps: (namespace?: string) =>
    request.get<ConfigMapInfo[]>('/v1/cluster/configmaps', { params: namespace ? { namespace } : {} }),
  listSecrets: (namespace?: string) =>
    request.get<SecretInfo[]>('/v1/cluster/secrets', { params: namespace ? { namespace } : {} }),
  getConfigMapData: (namespace: string, name: string) =>
    request.get<ConfigMapInfo>(`/v1/cluster/configmaps/${namespace}/${name}`),
  updateConfigMap: (namespace: string, name: string, data: Record<string, string>) =>
    request.put<{ message: string }>(`/v1/cluster/configmaps/${namespace}/${name}`, data),
  listIngresses: (namespace?: string) =>
    request.get<IngressInfo[]>('/v1/cluster/ingresses', { params: namespace ? { namespace } : {} }),
  listStorageClasses: () =>
    request.get<StorageClassInfo[]>('/v1/cluster/storageclasses'),
  listPods: (namespace?: string) =>
    request.get<PodInfo[]>('/v1/cluster/pods', { params: namespace ? { namespace } : {} }),
  deletePod: (namespace: string, name: string) =>
    request.delete<{ message: string }>(`/v1/cluster/pods/${namespace}/${name}`),
  deleteDeployment: (namespace: string, name: string) =>
    request.delete<{ message: string }>(`/v1/cluster/deployments/${namespace}/${name}`),
  deleteStatefulSet: (namespace: string, name: string) =>
    request.delete<{ message: string }>(`/v1/cluster/statefulsets/${namespace}/${name}`),
  deleteDaemonSet: (namespace: string, name: string) =>
    request.delete<{ message: string }>(`/v1/cluster/daemonsets/${namespace}/${name}`),
  deleteReplicaSet: (namespace: string, name: string) =>
    request.delete<{ message: string }>(`/v1/cluster/replicasets/${namespace}/${name}`),
  deleteJob: (namespace: string, name: string) =>
    request.delete<{ message: string }>(`/v1/cluster/jobs/${namespace}/${name}`),
  deleteCronJob: (namespace: string, name: string) =>
    request.delete<{ message: string }>(`/v1/cluster/cronjobs/${namespace}/${name}`),
  listDaemonSets: (namespace?: string) =>
    request.get<DaemonSetInfo[]>('/v1/cluster/daemonsets', { params: namespace ? { namespace } : {} }),
  listReplicaSets: (namespace?: string) =>
    request.get<ReplicaSetInfo[]>('/v1/cluster/replicasets', { params: namespace ? { namespace } : {} }),
  listCronJobs: (namespace?: string) =>
    request.get<CronJobInfo[]>('/v1/cluster/cronjobs', { params: namespace ? { namespace } : {} }),
  listPVs: () =>
    request.get<PVInfo[]>('/v1/cluster/pvs'),
  listEndpoints: (namespace?: string) =>
    request.get<EndpointInfo[]>('/v1/cluster/endpoints', { params: namespace ? { namespace } : {} }),
  getResourceYaml: (kind: string, namespace: string, name: string) =>
    request.get<string>('/v1/cluster/yaml', { params: { kind, namespace, name }, responseType: 'text' }),
  applyResourceYaml: (yaml: string) =>
    request.post<{ message: string }>('/v1/cluster/yaml', yaml, {
      headers: { 'Content-Type': 'text/plain' },
    }),
}
