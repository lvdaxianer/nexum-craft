<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElButton, ElDialog, ElForm, ElFormItem, ElInput } from 'element-plus'
import type { SkillUploadInput } from '../skill.types'

const props = defineProps<{ open: boolean; submitting: boolean; error: string }>()
const emit = defineEmits<{ close: []; submit: [input: SkillUploadInput] }>()

const name = ref('')
const description = ref('')
const tags = ref('')
const file = ref<File | null>(null)
const validationError = ref('')

watch(() => props.open, (open) => {
  if (open) {
    name.value = ''
    description.value = ''
    tags.value = ''
    file.value = null
    validationError.value = ''
  }
})

function handleFileChange(event: Event): void {
  file.value = (event.target as HTMLInputElement).files?.[0] ?? null
}

function submit(): void {
  validationError.value = ''
  if (!name.value.trim() || !file.value) {
    validationError.value = '请填写 Skill 名称并选择 ZIP 文件。'
    return
  }
  emit('submit', {
    name: name.value.trim(),
    description: description.value.trim(),
    tags: tags.value.split(',').map((tag) => tag.trim()).filter(Boolean),
    file: file.value,
  })
}
</script>

<template>
  <ElDialog data-testid="skill-upload-dialog" :model-value="open" title="上传 Skill" width="30rem" :close-on-click-modal="false" :close-on-press-escape="!submitting" @close="emit('close')">
    <ElForm data-testid="skill-upload-form" label-position="top" @submit.prevent="submit">
      <ElFormItem label="Skill 名称" required>
        <ElInput v-model="name" placeholder="例如：代码审查助手" :disabled="submitting" />
      </ElFormItem>
      <ElFormItem label="描述">
        <ElInput v-model="description" type="textarea" :rows="3" placeholder="说明 Skill 的用途" :disabled="submitting" />
      </ElFormItem>
      <ElFormItem label="标签">
        <ElInput v-model="tags" placeholder="多个标签用逗号分隔" :disabled="submitting" />
      </ElFormItem>
      <ElFormItem label="Skill ZIP 包" required>
        <input data-testid="skill-upload-file" type="file" accept=".zip,application/zip" :disabled="submitting" @change="handleFileChange">
        <small v-if="file">{{ file.name }}</small>
      </ElFormItem>
      <p v-if="validationError || error" class="form-error" role="alert">{{ validationError || error }}</p>
      <div class="dialog-actions">
        <ElButton :disabled="submitting" @click="emit('close')">取消</ElButton>
        <ElButton type="primary" native-type="submit" :loading="submitting" :disabled="submitting">提交审核</ElButton>
      </div>
    </ElForm>
  </ElDialog>
</template>

<style lang="scss" scoped>
.dialog-actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem; }
.form-error { margin: 0.5rem 0 0; color: var(--color-danger); font-size: 0.75rem; }
small { display: block; margin-top: 0.35rem; color: var(--color-text-muted); }
</style>
