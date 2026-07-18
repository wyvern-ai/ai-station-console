<template>
  <div class="yaml-editor-wrap">
    <div ref="container" class="yaml-editor-container" :style="{ height }" />
  </div>
</template>

<script setup lang="ts">
import { ref, watch, onMounted, onUnmounted } from 'vue'
import loader from '@monaco-editor/loader'

interface Props {
  modelValue: string
  height?: string
  readonly?: boolean
  /** Monaco 语言 id，默认 yaml；镜像构建等场景可用 dockerfile */
  language?: string
}

const props = withDefaults(defineProps<Props>(), {
  height: '520px',
  readonly: false,
  language: 'yaml',
})

const emit = defineEmits<{ (e: 'update:modelValue', v: string): void }>()

const container = ref<HTMLElement | null>(null)
// eslint-disable-next-line @typescript-eslint/no-explicit-any
let editor: any = null
let ignoreChange = false

async function init() {
  if (!container.value) return
  // 销毁旧实例（防止重复打开时重复创建）
  dispose()
  const monaco = await loader.init()
  if (!container.value) return
  editor = monaco.editor.create(container.value, {
    value: props.modelValue,
    language: props.language,
    theme: 'vs-dark',
    fontSize: 13,
    lineNumbers: 'on',
    minimap: { enabled: false },
    scrollBeyondLastLine: false,
    wordWrap: 'off',
    automaticLayout: true,
    tabSize: 2,
    readOnly: props.readonly,
    folding: true,
  })
  editor.onDidChangeModelContent(() => {
    if (!ignoreChange) {
      emit('update:modelValue', editor.getValue())
    }
  })

  // 初始化完成后强制刷新布局，修正容器宽度可能为 0 的问题
  requestAnimationFrame(() => editor?.layout())
}

function dispose() {
  if (editor) {
    editor.dispose()
    editor = null
  }
}

watch(
  () => props.modelValue,
  (val) => {
    if (editor && editor.getValue() !== val) {
      ignoreChange = true
      editor.setValue(val)
      ignoreChange = false
    }
  },
)

onMounted(init)
onUnmounted(dispose)

/**
 * 在编辑器当前光标位置插入文本，并让编辑器获得焦点。
 * 若编辑器尚未初始化则静默忽略。
 */
function insertAtCursor(text: string) {
  if (!editor) return
  const selection = editor.getSelection()
  editor.executeEdits('insert-at-cursor', [{ range: selection, text, forceMoveMarkers: true }])
  editor.focus()
}

/**
 * 智能替换 YAML 中 `image:` 字段的值为给定镜像引用。
 *
 * 匹配规则（按优先级）：
 *  1. `image: 任意值` 或 `image: "任意值"` 或 `image: '任意值'` → 替换值部分
 *  2. `image: {{ 任意占位符 }}`           → 同上，兼容模板占位符写法
 *  3. 找不到任何 image: 行               → 回退到光标位置插入
 *
 * @returns 'replaced' 找到并替换了 image 字段；'inserted' 回退到光标插入
 */
function replaceImageField(imageRef: string): 'replaced' | 'inserted' {
  if (!editor) return 'inserted'
  const model = editor.getModel()
  if (!model) return 'inserted'

  const lineCount = model.getLineCount()
  // 匹配 `image: <任何非空内容>` 或 `image: {{ placeholder }}`
  const imageLineRe = /^(\s*image:\s*)(\S.*)$/

  for (let lineNumber = 1; lineNumber <= lineCount; lineNumber++) {
    const lineContent = model.getLineContent(lineNumber)
    const m = imageLineRe.exec(lineContent)
    if (m) {
      const startCol = m[1].length + 1        // 值起始列（1-based）
      const endCol   = lineContent.length + 1 // 行尾列（1-based）
      editor.executeEdits('replace-image-field', [{
        range: { startLineNumber: lineNumber, startColumn: startCol, endLineNumber: lineNumber, endColumn: endCol },
        text: imageRef,
        forceMoveMarkers: true,
      }])
      // 把光标移到替换内容末尾，方便用户继续编辑
      const newEndCol = m[1].length + imageRef.length + 1
      editor.setPosition({ lineNumber, column: newEndCol })
      editor.revealLineInCenter(lineNumber)
      editor.focus()
      return 'replaced'
    }
  }

  // 没找到 image: 行，回退到光标位置插入
  insertAtCursor(imageRef)
  return 'inserted'
}

defineExpose({ init, dispose, insertAtCursor, replaceImageField })
</script>

<style scoped>
.yaml-editor-wrap {
  display: flex;
  flex-direction: column;
  width: 100%;
}
.yaml-editor-container {
  width: 100%;
  border: 1px solid var(--color-border);
  border-radius: 4px;
}
</style>
