<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { createCodeEditor, type CodeEditorHandle } from '../monaco-adapter'

/**
 * Monaco 编辑器的薄包装组件：把 Monaco 调用收拢到 monaco-adapter 的 createCodeEditor，
 * 单测中整体 mock 适配层即可，不依赖真实布局测量。
 */
interface Props {
  modelValue: string
  language: string
  readOnly?: boolean
}
const props = withDefaults(defineProps<Props>(), { readOnly: false })
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()

const hostEl = ref<HTMLElement | null>(null)
let editorHandle: CodeEditorHandle | null = null

onMounted(async () => {
  if (!hostEl.value) return
  const handle = await createCodeEditor(hostEl.value, {
    value: props.modelValue,
    language: props.language,
    readOnly: props.readOnly,
    onChange: (value) => emit('update:modelValue', value),
  })
  if (!hostEl.value) {
    handle.dispose()
    return
  }
  editorHandle = handle
})

watch(() => props.modelValue, (value) => {
  if (editorHandle && editorHandle.getValue() !== value) editorHandle.setValue(value)
})

watch(() => props.language, (language) => editorHandle?.setLanguage(language))
watch(() => props.readOnly, (readOnly) => editorHandle?.setReadOnly(readOnly))

onBeforeUnmount(() => {
  editorHandle?.dispose()
  editorHandle = null
})

/**
 * 外部触发 Monaco 重新布局：抽屉全屏切换、打开动画完成后调用，避免编辑器空白/错位。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function relayout() {
  editorHandle?.layout()
}

defineExpose({ relayout })
</script>

<template>
  <div ref="hostEl" class="code-editor-host" :data-language="props.language" :data-readonly="props.readOnly ? 'true' : 'false'"></div>
</template>

<style lang="scss" scoped>
.code-editor-host { width: 100%; min-height: 100%; }
</style>
