<script setup lang="ts">
import { computed, nextTick, reactive, ref, shallowRef, watch } from 'vue'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, type FormInstance, type FormRules } from 'element-plus'
import MarkdownEditor from '@/components/editor/MarkdownEditor.vue'
import { usePromptStore } from '../stores/prompt.store'
import type { PromptFormInput } from '../prompt.types'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = defineProps<{ open: boolean; mode: 'create' | 'edit'; promptId: string | null; submitting: boolean; error: string }>()
const emit = defineEmits<{ close: []; submit: [input: PromptFormInput] }>()
const store = usePromptStore()
const prompt = computed(() => props.promptId ? store.findPrompt(props.promptId) ?? null : null)
const promptVersionState = computed(() => props.promptId ? store.versionStates[props.promptId] : undefined)

const formRef = ref<FormInstance>()
const formKey = shallowRef(0)
const contentTouched = shallowRef(false)
const form = reactive<PromptFormInput>({ name: '', description: '', tags: [], content: '' })

const rules: FormRules<PromptFormInput> = {
  name: [
    { required: true, whitespace: true, message: t('mk.promptNameRequired'), trigger: ['blur', 'change'] },
    { max: 128, message: t('mk.promptNameMax'), trigger: ['blur', 'change'] },
  ],
  content: [
    { required: true, whitespace: true, message: t('mk.promptContentRequired'), trigger: ['blur', 'change'] },
    { max: 20000, message: t('mk.promptContentMax'), trigger: ['blur', 'change'] },
  ],
}

function resetForm(): void {
  formKey.value += 1
  const current = prompt.value
  form.name = current?.name ?? ''
  form.description = ''
  form.tags = []
  form.content = current?.content ?? ''
  contentTouched.value = false
  void nextTick(() => formRef.value?.clearValidate())
}

async function loadCurrentContent(): Promise<void> {
  const current = prompt.value
  if (!props.open || props.mode !== 'edit' || !current || current.content) return
  await store.loadPromptVersion(current.id, current.version)
  if (props.open && props.promptId === current.id && promptVersionState.value?.detail) {
    form.content = promptVersionState.value.detail.content
  }
}

watch(() => [props.open, props.promptId, props.mode], () => {
  resetForm()
  void loadCurrentContent()
}, { immediate: true })

watch(() => promptVersionState.value?.detail?.content, (content) => {
  if (props.open && content && !contentTouched.value) form.content = content
})

function validateContent(): void {
  contentTouched.value = true
  void formRef.value?.validateField('content').catch(() => undefined)
}

watch(() => form.content, () => {
  if (contentTouched.value) validateContent()
})

async function submit(): Promise<void> {
  if (!formRef.value) return
  contentTouched.value = true
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid || !form.name.trim() || !form.content.trim()) return
  emit('submit', { name: form.name.trim(), description: '', tags: [], content: form.content.trim() })
}
</script>

<template>
  <ElDrawer
    data-testid="prompt-edit-drawer"
    :model-value="open"
    :title="mode === 'create' ? t('mk.createPrompt') : t('mk.editPrompt')"
    size="min(100%, 36rem)"
    destroy-on-close
    :close-on-press-escape="!submitting"
    :show-close="!submitting"
    @close="emit('close')"
  >
    <ElForm :key="formKey" ref="formRef" :model="form" :rules="rules" label-position="top" status-icon @submit.prevent="submit">
      <ElFormItem data-testid="prompt-name-input" :label="t('mk.labelName')" prop="name">
        <ElInput v-model="form.name" :disabled="submitting" maxlength="128" :placeholder="t('mk.promptNamePlaceholder')" />
      </ElFormItem>
      <ElFormItem data-testid="prompt-content-field" :label="t('mk.contentLabel')" prop="content">
        <MarkdownEditor
          v-model="form.content"
          :disabled="submitting"
          :rows="13"
          @blur="validateContent"
        />
      </ElFormItem>
      <p v-if="promptVersionState?.detailLoading" class="form-hint" role="status">{{ t('session.loading') }}</p>
      <p v-else-if="promptVersionState?.detailError" class="form-error" role="alert">
        {{ promptVersionState.detailError }}
        <ElButton text type="danger" @click="loadCurrentContent">{{ t('common.retry') }}</ElButton>
      </p>
      <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      <div class="drawer-actions">
        <ElButton :disabled="submitting" @click="emit('close')">{{ t('common.cancel') }}</ElButton>
        <ElButton data-testid="prompt-submit-button" type="primary" native-type="button" :loading="submitting" :disabled="submitting" @click="submit">
          {{ submitting ? t('mk.submitting') : t('common.save') }}
        </ElButton>
      </div>
    </ElForm>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.drawer-actions { display: flex; justify-content: flex-end; gap: .5rem; margin-top: 1.2rem; }
.form-error { margin: 0 0 1rem; padding: .6rem .7rem; border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: .72rem; }
.form-hint { margin: 0 0 1rem; color: var(--color-text-muted); font-size: .72rem; }
:deep(.el-form-item__label) { color: var(--color-text-secondary); font-weight: 700; }
:deep(.el-form-item__error) { font-size: .7rem; }
</style>
