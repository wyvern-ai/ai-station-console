<template>
  <a-modal
    v-model:visible="innerVisible"
    :title="title"
    width="900px"
    :footer="false"
    unmount-on-close
    @cancel="innerVisible = false"
  >
    <div class="yaml-editor-wrap">
      <div ref="editorContainer" class="yaml-editor-container" />
      <div class="yaml-editor-error" v-if="errorMsg">
        <icon-exclamation-circle-fill style="color:#f53f3f;margin-right:6px" />{{ errorMsg }}
      </div>
      <div class="yaml-editor-footer">
        <a-space>
          <a-button @click="innerVisible = false">取消</a-button>
          <a-button type="primary" :loading="saving" @click="handleSave">保存并应用</a-button>
        </a-space>
      </div>
    </div>
  </a-modal>
</template>

<script setup lang="ts">
import { ref, watch, onUnmounted, nextTick } from 'vue'
import { Message } from '@arco-design/web-vue'
import { IconExclamationCircleFill } from '@arco-design/web-vue/es/icon'
import { clusterApi } from '../../api/cluster'
import loader from '@monaco-editor/loader'

interface Props {
  visible: boolean
  title?: string
  kind: string
  namespace: string
  name: string
}

const props = withDefaults(defineProps<Props>(), { title: '编辑 YAML', namespace: '' })
const emit = defineEmits<{ (e: 'update:visible', v: boolean): void; (e: 'saved'): void }>()

const innerVisible = ref(false)
const editorContainer = ref<HTMLElement | null>(null)
const saving = ref(false)
const errorMsg = ref('')
// eslint-disable-next-line @typescript-eslint/no-explicit-any
let monacoEditor: any = null

watch(() => props.visible, async (val) => {
  innerVisible.value = val
  if (val) {
    errorMsg.value = ''
    await nextTick()
    await initEditor()
    await loadYaml()
  }
})

watch(innerVisible, (val) => {
  if (!val) {
    emit('update:visible', false)
    disposeEditor()
  }
})

async function initEditor() {
  if (!editorContainer.value) return
  disposeEditor()
  // 默认从 jsDelivr CDN 加载；内网离线部署时可改为:
  // loader.config({ paths: { vs: '/static/monaco/vs' } })
  const monaco = await loader.init()
  monacoEditor = monaco.editor.create(editorContainer.value, {
    language: 'yaml',
    theme: 'vs-dark',
    fontSize: 13,
    lineNumbers: 'on',
    minimap: { enabled: false },
    scrollBeyondLastLine: false,
    wordWrap: 'off',
    automaticLayout: true,
    tabSize: 2,
  })
}

async function loadYaml() {
  if (!monacoEditor) return
  monacoEditor.setValue('# 加载中...')
  try {
    const yaml = await clusterApi.getResourceYaml(props.kind, props.namespace, props.name) as unknown as string
    monacoEditor.setValue(yaml)
  } catch (e: unknown) {
    monacoEditor.setValue('# 加载 YAML 失败\n')
    errorMsg.value = '加载失败: ' + (e instanceof Error ? e.message : String(e))
  }
}

async function handleSave() {
  if (!monacoEditor) return
  const yaml = monacoEditor.getValue()
  saving.value = true
  errorMsg.value = ''
  try {
    await clusterApi.applyResourceYaml(yaml)
    Message.success('YAML 已应用')
    innerVisible.value = false
    emit('saved')
  } catch (e: unknown) {
    errorMsg.value = '应用失败: ' + (e instanceof Error ? e.message : String(e))
  } finally {
    saving.value = false
  }
}

function disposeEditor() {
  if (monacoEditor) {
    monacoEditor.dispose()
    monacoEditor = null
  }
}

onUnmounted(disposeEditor)
</script>

<style scoped>
.yaml-editor-wrap { display: flex; flex-direction: column; gap: 8px; }
.yaml-editor-container { height: 65vh; border: 1px solid var(--color-border); border-radius: 4px; overflow: hidden; }
.yaml-editor-error { color: #f53f3f; font-size: 13px; display: flex; align-items: center; }
.yaml-editor-footer { display: flex; justify-content: flex-end; }
</style>
