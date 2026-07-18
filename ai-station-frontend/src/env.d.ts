/// <reference types="vite/client" />

/**
 * 本地开发环境变量类型声明
 * 对应 .env.development 中的 VITE_* 变量
 */
interface ImportMetaEnv {
  /** 本地开发默认用户 ID，对应后端 security.dev-user-id */
  readonly VITE_USER_ID?: string
  /** 本地开发默认用户显示名，对应后端 security.dev-user-name */
  readonly VITE_USER_NAME?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
