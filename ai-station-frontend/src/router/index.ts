import { createRouter, createWebHistory } from 'vue-router'
import BasicLayout from '../views/layout/BasicLayout.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: BasicLayout,
      redirect: '/market',
      children: [
        {
          path: '/market',
          component: () => import('../views/market/index.vue'),
          meta: { title: '应用市场' },
        },
        {
          path: '/templates',
          component: () => import('../views/templates/index.vue'),
          meta: { title: '模板管理' },
        },
        {
          path: '/builds',
          component: () => import('../views/builds/index.vue'),
          meta: { title: '镜像构建' },
        },
        {
          path: '/builds/new',
          component: () => import('../views/builds/new.vue'),
          meta: { title: '新建流水线' },
        },
        {
          path: '/builds/:id',
          component: () => import('../views/builds/detail.vue'),
          meta: { title: '流水线详情' },
        },
        {
          path: '/builds/:id/edit',
          component: () => import('../views/builds/new.vue'),
          meta: { title: '编辑流水线' },
        },
        {
          path: '/builds/:pipelineId/runs/:runId',
          component: () => import('../views/builds/run-detail.vue'),
          meta: { title: '运行详情' },
        },
        {
          path: '/deployments',
          component: () => import('../views/deployment/index.vue'),
          meta: { title: '部署管理' },
        },
        {
          path: '/deployments/:id',
          component: () => import('../views/deployment/detail.vue'),
          meta: { title: '部署详情' },
        },
        {
          path: '/deployments/:id/terminal',
          component: () => import('../views/deployment/terminal.vue'),
          meta: { title: '容器终端' },
        },
        {
          path: '/monitor',
          component: () => import('../views/monitor/index.vue'),
          meta: { title: '监控看板' },
        },
        {
          path: '/ssh-tool',
          component: () => import('../views/ssh/SshToolPage.vue'),
          meta: { title: 'SSH 工具' },
        },
        {
          path: '/alerts',
          component: () => import('../views/alert/index.vue'),
          meta: { title: '告警中心' },
        },
        {
          path: '/nodes',
          component: () => import('../views/node/index.vue'),
          meta: { title: '集群管理' },
        },
        {
          path: '/system',
          component: () => import('../views/system/SystemLayout.vue'),
          redirect: '/system/overview',
          meta: { title: '系统管理' },
          children: [
            {
              path: 'overview',
              component: () => import('../views/system/OverviewView.vue'),
              meta: { title: '系统概览' },
            },
            {
              path: 'cluster',
              component: () => import('../views/system/ClusterView.vue'),
              meta: { title: '集群连接' },
            },
            {
              path: 'builtin-templates',
              component: () => import('../views/system/BuiltinTemplatesView.vue'),
              meta: { title: '内置模板' },
            },
            {
              path: 'config',
              component: () => import('../views/system/ConfigView.vue'),
              meta: { title: '系统配置' },
            },
            {
              path: 'audit',
              component: () => import('../views/system/AuditView.vue'),
              meta: { title: '操作审计' },
            },
            {
              path: 'credentials',
              component: () => import('../views/system/CredentialsView.vue'),
              meta: { title: '凭据设置' },
            },
          ],
        },
      ],
    },
  ],
})

export default router
