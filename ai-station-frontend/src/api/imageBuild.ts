import request from './index'
import type { PageResponse } from './deployment'

export interface HarborRegistry {
  id: number
  name: string
  registryUrl: string
  defaultProjectPrefix?: string
  username: string
  defaultFlag: boolean
}

export interface GitCredential {
  id: number
  name: string
  gitUrl: string
  /** HTTPS | SSH */
  authType?: string
  username?: string
  defaultFlag?: boolean
}

export interface GitRefs {
  branches: string[]
  tags: string[]
}

/** 与后端 Kaniko Job 阶段一致 */
export interface BuildPipelineStage {
  stageKey: string
  title: string
  /** PENDING | RUNNING | SUCCEEDED | FAILED | CANCELLED */
  status: string
  containerName?: string | null
  loggable?: boolean
}

export interface BuildRunSummary {
  id: number
  runNumber: number
  gitRefType?: string
  gitRefName?: string
  zipOriginalFilename?: string
  imageTag: string
  fullImageReference?: string
  status: string
  statusDisplayName: string
  failureMessage?: string
  startedAt?: string
  finishedAt?: string
  createdAt?: string
  pipelineStages?: BuildPipelineStage[]
  /** K8s Pod phase，仅 RUNNING 且 Pod 已调度时有值：Pending/Running/Succeeded/Failed */
  podPhase?: string | null
  /** 所属流水线名称（listSucceededRuns 时填充） */
  pipelineName?: string
}

export interface BuildPipeline {
  id: number
  name: string
  sourceType: string
  gitCredentialId?: number
  publicGitUrl?: string
  harborRegistryId: number
  harborName?: string
  harborAddress?: string
  userRepositoryPath?: string
  defaultGitRefType?: string
  defaultGitRefName?: string
  dockerfilePath: string
  dockerfileContent?: string
  buildArgsJson?: string
  totalRuns: number
  latestRun?: BuildRunSummary | null
  createdAt?: string
  updatedAt?: string
}

export interface BuildRun {
  id: number
  pipelineId: number
  runNumber: number
  gitRefType?: string
  gitRefName?: string
  zipOriginalFilename?: string
  imageTag: string
  fullImageReference?: string
  gitCommitShaShort?: string
  status: string
  statusDisplayName: string
  k8sJobName?: string
  k8sNamespace?: string | null
  k8sPodName?: string | null
  pipelineStages?: BuildPipelineStage[]
  /** K8s Pod phase，仅 RUNNING 且 Pod 已调度时有值：Pending/Running/Succeeded/Failed */
  podPhase?: string | null
  failureMessage?: string
  startedAt?: string
  finishedAt?: string
  createdAt?: string
  createdBy?: string
  createdName?: string
}

export interface BuildPipelineCreateRequest {
  name: string
  sourceType: 'GIT' | 'ZIP'
  gitCredentialId?: number
  publicGitUrl?: string
  harborRegistryId: number
  userRepositoryPath?: string
  defaultGitRefType?: 'branch' | 'tag'
  defaultGitRefName?: string
  dockerfilePath?: string
  dockerfileContent?: string
  buildArgs?: Record<string, string>
}

export interface BuildRunTriggerRequest {
  gitRefType?: 'branch' | 'tag'
  gitRefName?: string
  imageTag?: string
  dockerfileContent?: string
}

export const buildPipelineApi = {
  list(page: number, size: number): Promise<PageResponse<BuildPipeline>> {
    return request.get<PageResponse<BuildPipeline>>('/v1/build-pipelines', { params: { page, size } })
  },
  get(id: number): Promise<BuildPipeline> {
    return request.get(`/v1/build-pipelines/${id}`)
  },
  create(body: BuildPipelineCreateRequest): Promise<BuildPipeline> {
    return request.post('/v1/build-pipelines', body)
  },
  update(id: number, body: BuildPipelineCreateRequest): Promise<void> {
    return request.put(`/v1/build-pipelines/${id}`, body)
  },
  delete(id: number): Promise<void> {
    return request.delete(`/v1/build-pipelines/${id}`)
  },

  // Runs
  /** 查询所有成功的构建运行（跨流水线，含 pipelineName，用于镜像选取弹窗）
   *  @param q 镜像路径模糊匹配，传空或不传则不过滤
   */
  listSucceededRuns(page = 1, size = 30, q?: string): Promise<PageResponse<BuildRunSummary>> {
    const params: Record<string, unknown> = { page, size }
    if (q && q.trim()) params['full_image_reference_like'] = q.trim()
    return request.get<PageResponse<BuildRunSummary>>('/v1/build-pipelines/runs/succeeded', { params })
  },
  listRuns(pipelineId: number, page: number, size: number): Promise<PageResponse<BuildRun>> {
    return request.get<PageResponse<BuildRun>>(`/v1/build-pipelines/${pipelineId}/runs`, { params: { page, size } })
  },
  getRun(pipelineId: number, runId: number): Promise<BuildRun> {
    return request.get(`/v1/build-pipelines/${pipelineId}/runs/${runId}`)
  },
  triggerGit(pipelineId: number, body?: BuildRunTriggerRequest): Promise<BuildRun> {
    return request.post(`/v1/build-pipelines/${pipelineId}/runs/git`, body || {})
  },
  triggerZip(pipelineId: number, file: File, imageTag?: string): Promise<BuildRun> {
    const fd = new FormData()
    fd.append('file', file)
    if (imageTag) fd.append('imageTag', imageTag)
    return request.post(`/v1/build-pipelines/${pipelineId}/runs/zip`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
  },
  cancelRun(pipelineId: number, runId: number): Promise<void> {
    return request.post(`/v1/build-pipelines/${pipelineId}/runs/${runId}/cancel`)
  },
  deleteRun(pipelineId: number, runId: number): Promise<void> {
    return request.delete(`/v1/build-pipelines/${pipelineId}/runs/${runId}`)
  },

  // Git refs
  gitPublicRefs(body: { gitUrl: string }): Promise<GitRefs> {
    return request.post('/v1/image-builds/git-public-refs', body)
  },
}

export const harborRegistryApi = {
  list(): Promise<HarborRegistry[]> {
    return request.get('/v1/harbor-registries')
  },
  get(id: number): Promise<HarborRegistry> {
    return request.get(`/v1/harbor-registries/${id}`)
  },
  create(body: {
    name: string
    registryUrl: string
    defaultProjectPrefix?: string
    username: string
    password?: string
    defaultFlag: boolean
  }): Promise<HarborRegistry> {
    return request.post('/v1/harbor-registries', body)
  },
  update(
    id: number,
    body: {
      name: string
      registryUrl: string
      defaultProjectPrefix?: string
      username: string
      password?: string
      defaultFlag: boolean
    }
  ): Promise<HarborRegistry> {
    return request.put(`/v1/harbor-registries/${id}`, body)
  },
  delete(id: number): Promise<void> {
    return request.delete(`/v1/harbor-registries/${id}`)
  },
}

export const gitCredentialApi = {
  list(): Promise<GitCredential[]> {
    return request.get('/v1/git-credentials')
  },
  get(id: number): Promise<GitCredential> {
    return request.get(`/v1/git-credentials/${id}`)
  },
  gitRefs(gitCredentialId: number): Promise<GitRefs> {
    return request.get(`/v1/git-credentials/${gitCredentialId}/refs`)
  },
  create(body: {
    name: string
    gitUrl: string
    authType?: string
    username?: string
    token?: string
    sshPrivateKey?: string
    sshPassphrase?: string
    defaultFlag?: boolean
  }): Promise<GitCredential> {
    return request.post('/v1/git-credentials', body)
  },
  update(
    id: number,
    body: {
      name: string
      gitUrl: string
      authType?: string
      username?: string
      token?: string
      sshPrivateKey?: string
      sshPassphrase?: string
      defaultFlag?: boolean
    }
  ): Promise<GitCredential> {
    return request.put(`/v1/git-credentials/${id}`, body)
  },
  delete(id: number): Promise<void> {
    return request.delete(`/v1/git-credentials/${id}`)
  },
}
