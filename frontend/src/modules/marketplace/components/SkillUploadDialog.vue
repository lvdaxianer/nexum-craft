<script setup lang="ts">
import { shallowRef, watch } from 'vue'
import { ElAlert, ElButton, ElDialog, ElForm, ElFormItem, ElIcon, ElUpload } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import type { UploadFile } from 'element-plus'
import type { SkillUploadInput } from '../skill.types'

const props = defineProps<{ open: boolean; submitting: boolean; error: string }>()
const emit = defineEmits<{ close: []; submit: [input: SkillUploadInput] }>()

const file = shallowRef<File | null>(null)
const validationError = shallowRef('')

watch(() => props.open, (open) => {
  if (open) {
    file.value = null
    validationError.value = ''
  }
})

function handleFileChange(uploadFile: UploadFile): void {
  file.value = uploadFile.raw ?? null
  validationError.value = ''
}

function handleFileRemove(): void {
  file.value = null
}

function formatFileSize(size: number): string {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${Math.round(size / 1024)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

function submit(): void {
  validationError.value = ''
  if (!file.value) {
    validationError.value = '请选择 Skill ZIP 包。'
    return
  }
  emit('submit', { file: file.value })
}
</script>

<template>
  <ElDialog data-testid="skill-upload-dialog" :model-value="open" title="上传 Skill" width="30rem" :close-on-click-modal="false" :close-on-press-escape="!submitting" @close="emit('close')">
    <ElForm data-testid="skill-upload-form" label-position="top" @submit.prevent="submit">
      <ElFormItem label="Skill ZIP 包" required>
        <ElUpload
          data-testid="skill-upload-upload"
          drag
          :auto-upload="false"
          :limit="1"
          accept=".zip,application/zip"
          :show-file-list="false"
          :disabled="submitting"
          :on-change="handleFileChange"
          :on-remove="handleFileRemove"
        >
          <ElIcon class="upload-icon"><UploadFilled /></ElIcon>
          <div class="upload-copy">拖拽 ZIP 到这里，或 <em>点击选择</em></div>
          <div class="upload-hint">支持根目录 SKILL.md 或唯一顶层目录，压缩包最大 100 MB</div>
        </ElUpload>
        <div v-if="file" class="file-summary" data-testid="skill-upload-file-summary">
          <span>{{ file.name }}</span>
          <span>{{ formatFileSize(file.size) }}</span>
        </div>
      </ElFormItem>
      <ElAlert v-if="validationError || error" :title="validationError || error" type="error" :closable="false" show-icon />
      <div class="dialog-actions">
        <ElButton :disabled="submitting" @click="emit('close')">取消</ElButton>
        <ElButton type="primary" native-type="submit" :loading="submitting" :disabled="submitting">提交审核</ElButton>
      </div>
    </ElForm>
  </ElDialog>
</template>

<style lang="scss" scoped>
.upload-icon { margin-top: 0.2rem; color: var(--color-accent); font-size: 1.8rem; }
.upload-copy { margin-top: 0.35rem; color: var(--color-text-primary); font-size: 0.8rem; }
.upload-copy em { color: var(--color-accent); font-style: normal; font-weight: 700; }
.upload-hint { margin-top: 0.35rem; color: var(--color-text-muted); font-size: 0.68rem; }
.file-summary { display: flex; justify-content: space-between; gap: 1rem; margin-top: 0.5rem; color: var(--color-text-muted); font-size: 0.72rem; }
.dialog-actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1rem; }
</style>
