import request from './index'
import type { PageResponse, EnumOption } from './deployment'

export interface AppTemplateMeta {
  statuses: EnumOption[]
  categories: EnumOption[]
  templateTypes: EnumOption[]
}

export interface AppTemplate {
  id: number
  templateKey: string
  name: string
  category: string
  categoryDisplayName: string
  description: string
  icon: string
  version: string
  /** 统一模板 YAML（含 metadata 节 + schema 节 + manifests 节），供模板管理页编辑 */
  templateYaml: string
  /** 后端从 templateYaml.schema 提取的 JSON Schema 字符串，供部署表单渲染器使用 */
  schemaJson: string
  /** 从 templateYaml.metadata 提取：Deployment / StatefulSet / Job */
  resourceType: string
  /** 从 templateYaml.metadata 提取的默认命名空间，如 higress-system */
  defaultNamespace?: string
  /** 模板类型：generic=通用模板 / business=业务专属模板 */
  templateType: string
  templateTypeDisplayName: string
  status: string
  statusDisplayName: string
  createdAt: string
  updatedAt?: string
}

/** 创建模板（与后端 AppTemplateCreateRequest 对齐） */
export interface AppTemplateCreatePayload {
  templateKey: string
  name: string
  category: string
  description?: string
  icon?: string
  version?: string
  templateYaml: string
  templateType?: string
}

/** 复制模板 */
export interface AppTemplateCopyPayload {
  templateKey: string
  name: string
  templateType?: string
}

export const templateApi = {
  getMeta: () => request.get<AppTemplateMeta>('/v1/app-templates/meta'),
  listActive: () => request.get<AppTemplate[]>('/v1/app-templates/list/active'),
  getById: (id: number) => request.get<AppTemplate>(`/v1/app-templates/${id}`),
  getByKey: (key: string) => request.get<AppTemplate>(`/v1/app-templates/key/${key}`),
  getPage: (params: Record<string, unknown>) =>
    request.get<PageResponse<AppTemplate>>('/v1/app-templates/page', { params }),
  create: (data: AppTemplateCreatePayload) => request.post<AppTemplate>('/v1/app-templates', data),
  update: (id: number, data: Record<string, unknown>) =>
    request.put(`/v1/app-templates/${id}`, data),
  changeStatus: (id: number, status: string) =>
    request.patch(`/v1/app-templates/${id}/status`, null, { params: { status } }),
  delete: (id: number) => request.delete(`/v1/app-templates/${id}`),
  copy: (id: number, data: AppTemplateCopyPayload) =>
    request.post<AppTemplate>(`/v1/app-templates/${id}/copy`, data),
  syncBuiltin: () => request.post('/v1/system/sync-templates'),
}
