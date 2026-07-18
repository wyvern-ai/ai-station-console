import request from './index'

export interface SshCredential {
  id: number
  name: string
  host: string
  port: number
  username: string
  /** PASSWORD | PRIVATE_KEY */
  authType: string
  /** PRIVATE | SHARED */
  visibility: string
  createdBy?: string
}

export interface SshCredentialSaveBody {
  name: string
  host: string
  port?: number
  username: string
  authType?: string
  secret?: string
  passphrase?: string
  visibility?: string
}

export const sshCredentialApi = {
  list: () => request.get<SshCredential[]>('/v1/ssh-credentials'),
  get: (id: number) => request.get<SshCredential>(`/v1/ssh-credentials/${id}`),
  create: (body: SshCredentialSaveBody) => request.post<SshCredential>('/v1/ssh-credentials', body),
  update: (id: number, body: SshCredentialSaveBody) => request.put<SshCredential>(`/v1/ssh-credentials/${id}`, body),
  delete: (id: number) => request.delete<void>(`/v1/ssh-credentials/${id}`),
}
