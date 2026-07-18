<template>
  <a-layout class="layout">
    <a-layout-sider
      class="sider"
      :class="isDark ? 'sider-dark' : 'sider-light'"
      :width="220"
      :collapsed-width="64"
      :collapsed="collapsed"
      breakpoint="xl"
    >
      <div class="logo" :class="{ 'logo-collapsed': collapsed }">
        <img src="/logo.svg" alt="AI Station" class="logo-img" />
        <span v-if="!collapsed" class="logo-text">AI Station</span>
      </div>
      <a-menu
        :selected-keys="selectedKeys"
        v-model:open-keys="openKeys"
        :theme="isDark ? 'dark' : 'light'"
        mode="vertical"
        :accordion="true"
        @menu-item-click="handleMenuClick"
      >
        <!-- 应用管理 -->
        <a-sub-menu key="app-group">
          <template #icon><icon-apps /></template>
          <template #title>应用管理</template>
          <a-menu-item key="/market">
            <template #icon><icon-apps /></template>
            <span>应用市场</span>
          </a-menu-item>
          <a-menu-item key="/templates">
            <template #icon><icon-file /></template>
            <span>模板管理</span>
          </a-menu-item>
          <a-menu-item key="/deployments">
            <template #icon><icon-relation /></template>
            <span>部署管理</span>
          </a-menu-item>
          <a-menu-item key="/builds">
            <template #icon><icon-code /></template>
            <span>镜像构建</span>
          </a-menu-item>
        </a-sub-menu>

        <!-- 运维监控 -->
        <a-sub-menu key="ops-group">
          <template #icon><icon-dashboard /></template>
          <template #title>运维监控</template>
          <a-menu-item key="/monitor">
            <template #icon><icon-dashboard /></template>
            <span>监控看板</span>
          </a-menu-item>
          <a-menu-item key="/alerts">
            <template #icon><icon-notification /></template>
            <span>告警中心</span>
          </a-menu-item>
          <a-menu-item key="/ssh-tool">
            <template #icon>
              <svg viewBox="0 0 16 16" fill="none" xmlns="http://www.w3.org/2000/svg" style="width:14px;height:14px;display:block">
                <rect x="1.5" y="2.5" width="13" height="11" rx="1.5" stroke="currentColor" stroke-width="1.3"/>
                <path d="M4 6.5 L7 9 L4 11.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/>
                <line x1="9" y1="11.5" x2="12.5" y2="11.5" stroke="currentColor" stroke-width="1.3" stroke-linecap="round"/>
              </svg>
            </template>
            <span>SSH 工具</span>
          </a-menu-item>
        </a-sub-menu>

        <!-- 集群与系统 -->
        <a-menu-item key="/nodes">
          <template #icon><icon-computer /></template>
          <span>集群管理</span>
        </a-menu-item>

        <a-sub-menu key="system-group">
          <template #icon><icon-settings /></template>
          <template #title>系统管理</template>
          <a-menu-item key="/system/overview">
            <span>系统概览</span>
          </a-menu-item>
          <a-menu-item key="/system/cluster">
            <span>集群连接</span>
          </a-menu-item>
          <a-menu-item key="/system/builtin-templates">
            <span>内置模板</span>
          </a-menu-item>
          <a-menu-item key="/system/config">
            <span>系统配置</span>
          </a-menu-item>
          <a-menu-item key="/system/audit">
            <span>操作审计</span>
          </a-menu-item>
          <a-menu-item key="/system/credentials">
            <span>凭据设置</span>
          </a-menu-item>
        </a-sub-menu>
      </a-menu>
    </a-layout-sider>

    <a-layout>
      <a-layout-header class="header">
        <a-button
          type="text"
          @click="collapsed = !collapsed"
        >
          <template #icon>
            <icon-menu-fold v-if="!collapsed" />
            <icon-menu-unfold v-else />
          </template>
        </a-button>
        <div class="header-title">{{ currentTitle }}</div>
        <div class="header-right">
          <a-space :size="4" align="center">
            <a-tag :color="k8sStateColor" size="small">{{ k8sStateLabel }}</a-tag>
            <a-tooltip :content="isDark ? '切换到亮色模式' : '切换到暗色模式'">
              <a-button type="text" size="small" @click="toggleTheme">
                <template #icon>
                  <icon-sun v-if="isDark" />
                  <icon-moon v-else />
                </template>
              </a-button>
            </a-tooltip>
            <a-button
              v-if="k8sConnectionState === 'NOT_CONFIGURED'"
              type="text"
              size="mini"
              @click="router.push('/system/cluster')"
            >
              去配置
            </a-button>
          </a-space>
          <a-badge :count="alertStore.firingCount" :max-count="99" dot-style="{ fontSize: '10px' }">
            <a-button type="text" size="small" @click="$router.push('/alerts')">
              <template #icon><icon-notification /></template>
            </a-button>
          </a-badge>
          <a-tooltip :content="userStore.userName">
            <a-avatar :size="28" class="user-avatar">{{ userStore.displayInitials }}</a-avatar>
          </a-tooltip>
        </div>
      </a-layout-header>

      <a-layout-content class="content">
        <router-view />
      </a-layout-content>
    </a-layout>
  </a-layout>
</template>

<script setup lang="ts">
import { ref, computed, watch, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  IconApps, IconFile, IconRelation, IconCode, IconDashboard, IconNotification,
  IconComputer, IconSettings, IconMenuFold, IconMenuUnfold, IconMoon, IconSun,
} from '@arco-design/web-vue/es/icon'
import { useAlertStore } from '../../stores/alertStore'
import { useUserStore } from '../../stores/userStore'
import { useK8sStore } from '../../stores/k8sStore'

const route = useRoute()
const router = useRouter()
const collapsed = ref(false)

// ── 主题切换 ──────────────────────────────────────────────
const isDark = ref(localStorage.getItem('ai-station-theme') === 'dark')

function applyTheme(dark: boolean) {
  const r = document.documentElement.style
  if (dark) {
    document.body.setAttribute('arco-theme', 'dark')
    r.setProperty('--ai-content-bg', '#202025')
    r.setProperty('--ai-frame-bg', '#2f2f33')
    r.setProperty('--ai-frame-border', 'rgba(255,255,255,0.08)')
    r.setProperty('--ai-sider-border', 'none')
  } else {
    document.body.removeAttribute('arco-theme')
    r.setProperty('--ai-content-bg', '#ffffff')
    r.setProperty('--ai-frame-bg', '#f4f5f9')
    r.setProperty('--ai-frame-border', '#e5e6eb')
    r.setProperty('--ai-sider-border', '1px solid #e5e6eb')
  }
  localStorage.setItem('ai-station-theme', dark ? 'dark' : 'light')
}

// 同步立即执行（不等 onMounted），确保 Arco Design 组件首次渲染时就用正确主题
applyTheme(isDark.value)

function toggleTheme() {
  isDark.value = !isDark.value
  applyTheme(isDark.value)
}

/** 根据当前路由自动展开所属的子菜单分组 */
const GROUP_MAP: Record<string, string> = {
  '/market':      'app-group',
  '/templates':   'app-group',
  '/deployments': 'app-group',
  '/builds':      'app-group',
  '/builds/new':  'app-group',
  '/monitor':     'ops-group',
  '/alerts':      'ops-group',
  '/system/overview':         'system-group',
  '/system/cluster':          'system-group',
  '/system/builtin-templates': 'system-group',
  '/system/config':           'system-group',
  '/system/audit':            'system-group',
  '/system/credentials':      'system-group',
}
const initialOpenGroup =
  GROUP_MAP[route.path] ?? (route.path.startsWith('/system') ? 'system-group' : 'app-group')
const openKeys = ref<string[]>([initialOpenGroup])

const alertStore = useAlertStore()
const userStore = useUserStore()
const k8sStore = useK8sStore()

const k8sConnectionState = computed(() => k8sStore.connectionState)

const k8sStateLabel = computed(() => {
  const name = k8sStore.activeClusterName
  switch (k8sConnectionState.value) {
    case 'CONNECTED':      return name ? `${name} · 已连接` : '集群已连接'
    case 'NOT_CONFIGURED': return '未激活集群'
    case 'ERROR':
      if (name) return `${name} · 未连接`
      return k8sStore.anyClusterRegistered ? '集群未连接' : '集群连接异常'
    default:               return '集群 —'
  }
})

const k8sStateColor = computed(() => {
  switch (k8sConnectionState.value) {
    case 'CONNECTED':      return 'green'
    case 'NOT_CONFIGURED': return 'orangered'
    case 'ERROR':          return k8sStore.anyClusterRegistered ? 'arcoblue' : 'red'
    default:               return 'gray'
  }
})

let healthTimer: ReturnType<typeof setInterval> | null = null

onMounted(() => {
  applyTheme(isDark.value)   // 初始化主题
  alertStore.fetchFiringEvents()
  k8sStore.refresh()
  healthTimer = setInterval(() => k8sStore.refresh(), 30_000)
})

onUnmounted(() => {
  if (healthTimer !== null) clearInterval(healthTimer)
})

const selectedKeys = computed(() => {
  if (route.path.startsWith('/builds')) {
    return ['/builds']
  }
  return [route.path]
})

const titleMap: Record<string, string> = {
  '/market': '应用市场',
  '/templates': '模板管理',
  '/deployments': '部署管理',
  '/monitor': '监控看板',
  '/alerts': '告警中心',
  '/nodes': '集群管理',
  '/system/overview': '系统概览',
  '/system/cluster': '集群连接',
  '/system/builtin-templates': '内置模板',
  '/system/config': '系统配置',
  '/system/audit': '操作审计',
  '/system/credentials': '凭据设置',
  '/builds': '镜像构建',
  '/builds/new': '新建构建',
}

const currentTitle = computed(() => {
  for (let i = route.matched.length - 1; i >= 0; i--) {
    const t = route.matched[i].meta.title as string | undefined
    if (t) return t
  }
  return titleMap[route.path] || 'AI Station Console'
})

function handleMenuClick(key: string) {
  if (key) router.push(key)
}

watch(() => route.path, (path) => {
  const group = GROUP_MAP[path]
      ?? (path.startsWith('/builds') ? 'app-group' : undefined)
  if (group && !openKeys.value.includes(group)) {
    openKeys.value = [...openKeys.value, group]
  }
})
</script>

<style scoped>
.layout {
  height: 100vh;
  overflow: hidden;
}

/* ── 侧边栏 ── */
.sider {
  /* 背景/边框由 CSS 变量驱动，applyTheme 写入后浏览器立即生效 */
  background: var(--ai-frame-bg, #f4f5f9) !important;
  border-right: var(--ai-sider-border, 1px solid #e5e6eb);
  transition: background 0.2s;
}

/* ── 亮色侧边栏：menu 消除白底，融入 sidebar ── */
.sider-light :deep(.arco-menu),
.sider-light :deep(.arco-menu-light) {
  background-color: transparent !important;
}
.sider-light :deep(.arco-menu-inline) {
  background-color: transparent !important;
}
.sider-light :deep(.arco-menu-item),
.sider-light :deep(.arco-menu-inline-header) {
  background-color: transparent;
}
.sider-light :deep(.arco-menu-item:not(.arco-menu-selected):hover),
.sider-light :deep(.arco-menu-inline-header:hover) {
  background-color: rgba(0, 0, 0, 0.06) !important;
}
.sider-light :deep(.arco-menu-item.arco-menu-selected) {
  background-color: rgba(0, 0, 0, 0.09) !important;
}
.sider-light :deep(.arco-menu-item.arco-menu-selected::after) {
  display: none !important;
}

/* ── 暗色侧边栏：menu 消除自身深黑底，融入 sidebar (#2f2f33) ── */
.sider-dark :deep(.arco-menu),
.sider-dark :deep(.arco-menu-dark) {
  background-color: transparent !important;
}
.sider-dark :deep(.arco-menu-inline) {
  background-color: transparent !important;
}
.sider-dark :deep(.arco-menu-item),
.sider-dark :deep(.arco-menu-inline-header) {
  background-color: transparent;
}
.sider-dark :deep(.arco-menu-item:not(.arco-menu-selected):hover),
.sider-dark :deep(.arco-menu-inline-header:hover) {
  background-color: rgba(255, 255, 255, 0.07) !important;
}
.sider-dark :deep(.arco-menu-item.arco-menu-selected) {
  background-color: rgba(255, 255, 255, 0.13) !important;
  color: rgb(var(--primary-6)) !important;
}
.sider-dark :deep(.arco-menu-item.arco-menu-selected .arco-icon),
.sider-dark :deep(.arco-menu-item.arco-menu-selected .arco-menu-icon) {
  color: rgb(var(--primary-6)) !important;
}
.sider-dark :deep(.arco-menu-item.arco-menu-selected::after) {
  display: none !important;
}

/* Logo 区域 */
.logo {
  display: flex;
  align-items: center;
  gap: 8px;
  height: 64px;
  padding: 0 16px;
  overflow: hidden;
  transition: padding 0.2s;
  border-bottom: 1px solid var(--color-fill-2);
}

.logo-collapsed {
  padding: 0 20px;
  justify-content: center;
}

.logo-img {
  width: 32px;
  height: 32px;
  flex-shrink: 0;
}

.logo-text {
  font-size: 16px;
  font-weight: 600;
  white-space: nowrap;
  color: var(--color-text-1);
}

/* ── 顶栏 ── */
.header {
  display: flex;
  align-items: center;
  padding: 0 16px;
  height: 64px;
  gap: 12px;
  background: var(--ai-frame-bg, #f4f5f9) !important;
  border-bottom: 1px solid var(--ai-frame-border, #e5e6eb);
  transition: background 0.2s;
}


.header-title {
  flex: 1;
  font-size: 16px;
  font-weight: 500;
  color: var(--color-text-1);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-avatar {
  background-color: #165dff;
  color: #fff;
  font-size: 12px;
  cursor: default;
}

/* ── 内容区 ── */
.content {
  overflow: auto;
  padding: 24px;
  /* CSS 变量由 applyTheme 写入，浏览器渲染引擎立即生效，无需 Vue 重渲染 */
  background: var(--ai-content-bg, #ffffff) !important;
  transition: background 0.2s;
}
</style>
