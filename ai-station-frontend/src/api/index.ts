import axios, {
  type AxiosRequestConfig,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { Message } from '@arco-design/web-vue'

/**
 * 与下方响应拦截器一致：成功时返回的是 response.data，而非 AxiosResponse。
 * 泛型 T 表示解包后的业务数据类型。
 */
export interface ApiClient {
  get<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>
  post<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>
  put<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>
  patch<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>
  delete<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>
}

const request = axios.create({
  baseURL: '/api',
  timeout: 30000,
})

// 请求拦截器：注入用户身份头
// 生产环境由网关统一注入并覆盖；本地开发时使用 .env.development 中的默认值
request.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const userId = import.meta.env.VITE_USER_ID as string | undefined
  const userName = import.meta.env.VITE_USER_NAME as string | undefined
  if (userId) {
    config.headers['X-User-Id'] = userId
  }
  if (userName) {
    config.headers['X-User-Name'] = userName
  }
  return config
})

request.interceptors.response.use(
  (response: AxiosResponse) => response.data,
  (error: {
    response?: { status?: number; data?: { error?: { message?: string; code?: string; details?: string } } }
    message: string
  }) => {
    const status = error.response?.status
    const errBody = error.response?.data?.error
    const msg: string = errBody?.message ?? error.message
    const code = errBody?.code
    const details = errBody?.details

    if (status === 401) {
      Message.error('认证失败（401），请确认网关已正确注入 X-User-Id 请求头，或联系管理员检查鉴权配置')
    }

    const enriched: Error & { status?: number; code?: string; details?: string } = new Error(msg)
    enriched.status = status
    enriched.code = code
    if (details) {
      enriched.details = details
    }
    return Promise.reject(enriched)
  },
)

export default request as unknown as ApiClient
