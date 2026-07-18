/**
 * K8s 资源量格式化工具
 * 供监控看板、节点管理等多处页面共享使用
 */

/** 将 K8s CPU 量解析为浮点核数：nanocores(n)、millicores(m)、整数核 */
export function parseCpuCores(raw: string | undefined | null): number | null {
  if (!raw) return null
  if (raw.endsWith('n')) return parseInt(raw) / 1_000_000_000
  if (raw.endsWith('m')) return parseInt(raw) / 1_000
  const n = parseFloat(raw)
  return isNaN(n) ? null : n
}

/** 将 K8s 内存量解析为字节数：Ki、Mi、Gi、Ti、纯字节 */
export function parseMemoryBytes(raw: string | undefined | null): number | null {
  if (!raw) return null
  if (raw.endsWith('Ki')) return parseInt(raw) * 1024
  if (raw.endsWith('Mi')) return parseInt(raw) * 1024 ** 2
  if (raw.endsWith('Gi')) return parseFloat(raw) * 1024 ** 3
  if (raw.endsWith('Ti')) return parseFloat(raw) * 1024 ** 4
  const n = parseInt(raw)
  return isNaN(n) ? null : n
}

/** 根据已用量和总量计算整数百分比，任一为 null 或 total=0 时返回 null */
export function calcPercent(used: number | null, total: number | null): number | null {
  if (used === null || total === null || total === 0) return null
  return Math.round((used / total) * 100)
}

/**
 * K8s CPU 量格式化
 * 例：20975032073n → "20.98 核"，500m → "0.50 核"，96 → "96 核"
 */
export function formatCpu(raw: string | undefined | null): string {
  if (!raw) return '-'
  if (raw.endsWith('n')) return `${(parseInt(raw) / 1_000_000_000).toFixed(2)} 核`
  if (raw.endsWith('m')) return `${(parseInt(raw) / 1_000).toFixed(2)} 核`
  return `${raw} 核`
}

/**
 * K8s 内存量格式化
 * 例：394985340Ki → "376.6 GiB"，16Gi → "16.0 GiB"，1536Mi → "1.5 GiB"
 */
export function formatMemory(raw: string | undefined | null): string {
  if (!raw) return '-'
  if (raw.endsWith('Ki')) {
    const ki = parseInt(raw)
    if (ki >= 1024 * 1024) return `${(ki / 1024 / 1024).toFixed(1)} GiB`
    if (ki >= 1024) return `${(ki / 1024).toFixed(1)} MiB`
    return `${ki} KiB`
  }
  if (raw.endsWith('Mi')) {
    const mi = parseInt(raw)
    if (mi >= 1024) return `${(mi / 1024).toFixed(1)} GiB`
    return `${mi} MiB`
  }
  if (raw.endsWith('Gi')) return `${parseFloat(raw).toFixed(1)} GiB`
  const bytes = parseInt(raw)
  if (!isNaN(bytes)) {
    if (bytes >= 1024 ** 3) return `${(bytes / 1024 ** 3).toFixed(1)} GiB`
    if (bytes >= 1024 ** 2) return `${(bytes / 1024 ** 2).toFixed(1)} MiB`
    if (bytes >= 1024) return `${(bytes / 1024).toFixed(1)} KiB`
    return `${bytes} B`
  }
  return raw
}

/**
 * 将 ISO 8601 时间字符串格式化为本地可读格式
 * 例：2026-04-02T02:24:01Z → "2026-04-02 10:24:01"
 */
export function formatTime(raw: string | undefined | null): string {
  if (!raw) return '-'
  try {
    return new Date(raw).toLocaleString('zh-CN', {
      year: 'numeric', month: '2-digit', day: '2-digit',
      hour: '2-digit', minute: '2-digit', second: '2-digit',
      hour12: false,
    }).replace(/\//g, '-')
  } catch {
    return raw
  }
}

/** 根据使用率百分比返回颜色：<70% 绿，70-85% 橙，>85% 红 */
export function usageColor(pct: number): string {
  if (pct >= 85) return 'red'
  if (pct >= 70) return 'orangered'
  return 'green'
}
