import request from './index'
import type { PageResponse } from './deployment'

export interface JobTask {
  id: number
  instanceName: string
  namespace: string
  templateKey: string
  templateName: string
  status: string
  /** 任务状态中文显示名（如「已注册」），与后端 JobTaskResponse 一致 */
  statusDisplayName?: string
  remark: string
  createdAt: string
  lastExecutionStatus: string
  lastExecutionStatusDisplayName?: string
  lastExecutionTime: string
  executionCount: number
}

export interface JobTaskDetail extends JobTask {
  configJson: string
  /** JSON Schema 字符串，描述本次执行 input 可传的业务参数 */
  paramSchema: string | null
  /** 触发接口路径，格式：POST {triggerApiPath} */
  triggerApiPath: string
  recentExecutions: JobExecution[]
}

export interface JobExecution {
  id: number
  jobTaskId: number
  instanceName: string
  jobName: string
  namespace: string
  status: string
  statusDisplayName?: string
  startedAt: string
  completedAt: string
  createdAt: string
  createdBy: string
}

export interface JobTaskPublishRequest {
  instanceName: string
  namespace: string
  templateKey: string
  replicas?: number
  remark?: string
  config: Record<string, unknown>
  /** 预览步骤中的多文档 YAML，与创建部署 manifestYaml 语义一致，持久化后供触发执行使用 */
  manifestYaml?: string
}

export interface JobTaskRunRequest {
  /** 业务输入参数，透传给 Job 脚本。可传的 Key 见详情接口的 paramSchema 字段 */
  input?: Record<string, unknown>
}

export const jobTaskApi = {
  publish: (data: JobTaskPublishRequest) =>
    request.post<JobTaskDetail>('/v1/job-tasks', data),

  /** 触发一次执行，对应 POST /api/v1/job-tasks/{id}/executions */
  run: (id: number, data?: JobTaskRunRequest) =>
    request.post<JobExecution>(`/v1/job-tasks/${id}/executions`, data ?? {}),

  getPage: (params: Record<string, unknown>) =>
    request.get<PageResponse<JobTask>>('/v1/job-tasks/page', { params }),

  getById: (id: number) =>
    request.get<JobTaskDetail>(`/v1/job-tasks/${id}`),

  /** 查询执行记录列表，对应 GET /api/v1/job-tasks/{id}/executions */
  listExecutions: (id: number) =>
    request.get<JobExecution[]>(`/v1/job-tasks/${id}/executions`),

  /** 同步执行状态，对应 POST /api/v1/job-tasks/executions/{executionId}/sync */
  syncStatus: (executionId: number) =>
    request.post<string>(`/v1/job-tasks/executions/${executionId}/sync`),

  delete: (id: number) =>
    request.delete(`/v1/job-tasks/${id}`),
}
