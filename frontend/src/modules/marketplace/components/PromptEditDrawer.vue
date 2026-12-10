<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput } from 'element-plus'
import { usePromptStore } from '../stores/prompt.store'
import type { PromptFormInput } from '../prompt.types'

const props = defineProps<{ open: boolean; mode: 'create' | 'edit'; promptId: string | null; submitting: boolean; error: string }>()
const emit = defineEmits<{ close: []; submit: [input: PromptFormInput] }>()
const store = usePromptStore()
const prompt = computed(() => props.promptId ? store.findPrompt(props.promptId) ?? null : null)

const form = shallowRef<PromptFormInput>({ name: '', description: '', tags: [], content: '' })
const tagsText = shallowRef('')

function resetForm(): void {
  form.value = prompt.value ? { name: prompt.value.name, description: prompt.value.description, tags: [...prompt.value.tags], content: prompt.value.content } : { name: '', description: '', tags: [], content: '' }
  tagsText.value = form.value.tags.join(', ')
}

watch(() => [props.open, props.promptId, props.mode], resetForm, { immediate: true })

function submit(): void {
  emit('submit', { ...form.value, tags: tagsText.value.split(',').map((tag) => tag.trim()).filter(Boolean) })
}
</script>

<template>
  <ElDrawer
    data-testid="prompt-edit-drawer"
    :model-value="open"
    :title="mode === 'create' ? '新建 Prompt' : '编辑 Prompt'"
    size="min(100%, 34rem)"
    :close-on-press-escape="!submitting"
    :show-close="!submitting"
    @close="emit('close')"
  >
    <ElForm label-position="top" @submit.prevent="submit">
      <ElFormItem data-testid="prompt-name-input" label="名称" required><ElInput v-model="form.name" placeholder="例如：架构设计助手" /></ElFormItem>
      <ElFormItem label="描述"><ElInput v-model="form.description" placeholder="说明这个 Prompt 的用途" /></ElFormItem>
      <ElFormItem label="标签"><ElInput v-model="tagsText" placeholder="多个标签用逗号分隔" /></ElFormItem>
      <ElFormItem data-testid="prompt-content-input" label="提示词正文" required><ElInput v-model="form.content" type="textarea" :rows="12" placeholder="输入提示词正文" /></ElFormItem>
      <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      <div class="drawer-actions"><ElButton :disabled="submitting" @click="emit('close')">取消</ElButton><ElButton data-testid="prompt-submit-button" type="primary" native-type="button" :loading="submitting" :disabled="submitting" @click="submit">{{ submitting ? '提交中…' : '保存' }}</ElButton></div>
    </ElForm>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.drawer-actions { display: flex; justify-content: flex-end; gap: .5rem; margin-top: 1.2rem; }
.form-error { margin: 0 0 1rem; padding: .6rem .7rem; border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: .72rem; }
</style>
