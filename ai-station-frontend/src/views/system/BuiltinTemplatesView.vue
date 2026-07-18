<template>
  <div class="system-page">
    <a-card title="内置模板">
      <a-space direction="vertical" style="width: 100%" :size="16">
        <div class="operation-item">
          <div class="op-info">
            <div class="op-title">同步内置模板</div>
            <div class="op-desc">
              从 classpath 内置目录导入应用模板；「立即同步」只新增缺失的，「强制覆盖」同时更新已有内置模板的元数据和 YAML
            </div>
          </div>
          <a-space>
            <a-button type="primary" :loading="syncLoading" @click="handleSyncTemplates(false)">
              立即同步
            </a-button>
            <a-popconfirm
              content="强制覆盖会更新所有内置模板的元数据和 templateYaml，是否继续？"
              @ok="handleSyncTemplates(true)"
            >
              <a-button type="primary" status="danger" :loading="syncLoading">
                强制覆盖
              </a-button>
            </a-popconfirm>
          </a-space>
        </div>
        <div class="operation-item">
          <div class="op-info">
            <div class="op-title">自定义应用模板</div>
            <div class="op-desc">
              缺少某类应用时，可在模板管理页新增或编辑模板（统一 YAML 格式，含 schema 和原生 K8s manifests）
            </div>
          </div>
          <a-button @click="router.push('/templates')">前往模板管理</a-button>
        </div>
      </a-space>
    </a-card>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import request from '../../api/index'

const router = useRouter()

interface SyncResult {
  syncedCount: number
}

const syncLoading = ref(false)

async function handleSyncTemplates(force = false) {
  syncLoading.value = true
  try {
    const res = await request.post<SyncResult>('/v1/system/sync-templates', null, { params: { force } })
    Message.success(force
      ? `强制覆盖同步完成，处理 ${res.syncedCount} 个模板`
      : `同步完成，新增 ${res.syncedCount} 个模板`)
  } catch (err: unknown) {
    Message.error(err instanceof Error ? err.message : String(err))
  } finally {
    syncLoading.value = false
  }
}
</script>

<style scoped>
.system-page { min-height: 100%; }

.operation-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 0;
  border-bottom: 1px solid #f0f0f0;
}

.operation-item:last-child {
  border-bottom: none;
  padding-bottom: 0;
}

.op-title { font-weight: 500; margin-bottom: 4px; }
.op-desc { color: #86909c; font-size: 13px; }
</style>
