<script setup lang="ts">
import { shallowRef, useTemplateRef, watch } from 'vue'
import { ElButton, ElDrawer, ElForm, ElIcon, ElUpload } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import type { UploadFile, UploadRawFile } from 'element-plus'
import type { SkillUploadInput } from '../skill.types'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = defineProps<{ open: boolean; submitting: boolean; error: string; personal?: boolean }>()
const emit = defineEmits<{ close: []; submit: [input: SkillUploadInput] }>()

const file = shallowRef<File | null>(null)
const validationError = shallowRef('')
const uploadRef = useTemplateRef<{ clearFiles: () => void; handleStart: (rawFile: UploadRawFile) => void }>('uploadRef')

watch(() => props.open, (open) => {
  if (open) {
    file.value = null
    validationError.value = ''
    uploadRef.value?.clearFiles()
  }
})

function handleFileChange(uploadFile: UploadFile): void {
  file.value = uploadFile.raw ?? null
  validationError.value = ''
}

function handleFileExceed(files: File[]): void {
  uploadRef.value?.clearFiles()
  if (files[0]) uploadRef.value?.handleStart(files[0] as UploadRawFile)
}

function removeFile(): void {
  file.value = null
  uploadRef.value?.clearFiles()
}

function formatFileSize(size: number): string {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${Math.round(size / 1024)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

function submit(): void {
  validationError.value = ''
  if (!file.value) {
    validationError.value = t('mk.chooseZip')
    return
  }
  emit('submit', { file: file.value })
}
</script>

<template>
  <ElDrawer
    data-testid="skill-upload-dialog"
    :model-value="open"
    size="min(100%, 36rem)"
    class="skill-upload-dialog"
    :show-close="false"
    :teleported="false"
    destroy-on-close
    :close-on-click-modal="false"
    :close-on-press-escape="!submitting"
    @close="emit('close')"
  >
    <template #header>
      <div class="skill-upload-dialog__heading">
        <div>
          <p>SKILL MARKETPLACE</p>
          <h2>{{ t('mk.uploadSkillTitle') }}</h2>
        </div>
        <ElButton text :aria-label="t('mk.closeUpload')" :disabled="submitting" @click="emit('close')">×</ElButton>
      </div>
    </template>

    <p class="skill-upload-dialog__description">{{ personal ? t('mk.personalUploadDesc') : t('mk.uploadDesc') }}</p>

    <ElForm id="skill-upload-form" data-testid="skill-upload-form" label-position="top" @submit.prevent="submit">
      <div class="skill-upload-dialog__field">
        <span class="skill-upload-dialog__label">{{ t('mk.zipLabel') }} <em aria-hidden="true">*</em></span>
        <ElUpload
          ref="uploadRef"
          data-testid="skill-upload-upload"
          drag
          :auto-upload="false"
          :limit="1"
          accept=".zip,application/zip"
          :show-file-list="false"
          :disabled="submitting"
          :on-change="handleFileChange"
          :on-exceed="handleFileExceed"
        >
          <ElIcon class="upload-icon"><UploadFilled /></ElIcon>
          <div class="upload-copy">{{ t('mk.uploadDropPrefix') }} <em>{{ t('mk.uploadDropClick') }}</em></div>
          <div class="upload-hint">{{ t('mk.uploadHint') }}</div>
        </ElUpload>

        <div v-if="file" class="file-summary" data-testid="skill-upload-file-summary">
          <span class="file-summary__badge" aria-hidden="true">ZIP</span>
          <span class="file-summary__meta">
            <strong>{{ file.name }}</strong>
            <small>{{ formatFileSize(file.size) }}</small>
          </span>
          <ElButton text class="file-summary__remove" :disabled="submitting" :aria-label="t('mk.removeFileAria')" @click="removeFile">{{ t('mk.remove') }}</ElButton>
        </div>

        <p v-if="validationError || error" class="form-error" role="alert">{{ validationError || error }}</p>
      </div>
    </ElForm>

    <template #footer>
      <div class="skill-upload-dialog__actions">
        <ElButton :disabled="submitting" @click="emit('close')">{{ t('common.cancel') }}</ElButton>
        <ElButton type="primary" native-type="submit" form="skill-upload-form" :loading="submitting" :disabled="submitting">{{ submitting ? t('mk.submitting') : personal ? t('mk.uploadPersonalSubmit') : t('mk.submitReview') }}</ElButton>
      </div>
    </template>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.skill-upload-dialog :deep(.el-drawer) {
  border-left: 1px solid var(--color-border-strong);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl);
}

.skill-upload-dialog :deep(.el-drawer__header) {
  margin: 0;
  padding: 1.15rem 1.35rem;
}

.skill-upload-dialog :deep(.el-drawer__body) {
  padding: 1.15rem 1.35rem;
}

.skill-upload-dialog :deep(.el-drawer__footer) {
  padding: 0.95rem 1.35rem;
}

.skill-upload-dialog__heading {
  display: flex;
  align-items: start;
  justify-content: space-between;
  gap: 1rem;
}

.skill-upload-dialog__heading p {
  margin: 0 0 0.45rem;
  color: var(--color-accent);
  font-size: 0.65rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.skill-upload-dialog__heading h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.25rem;
}

.skill-upload-dialog__heading :deep(.el-button) {
  padding: 0;
  color: var(--color-text-muted);
  font-size: 1.4rem;
  line-height: 1;
}

.skill-upload-dialog__description {
  margin: 0 0 1.1rem;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.6;
}

.skill-upload-dialog__field {
  display: grid;
  gap: 0.55rem;
}

.skill-upload-dialog__label {
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  font-weight: 700;
}

.skill-upload-dialog__label em {
  color: var(--color-danger);
  font-style: normal;
}

.skill-upload-dialog :deep(.el-upload) {
  width: 100%;
}

.skill-upload-dialog :deep(.el-upload-dragger) {
  display: grid;
  justify-items: center;
  gap: 0.4rem;
  width: 100%;
  padding: 1.5rem 1rem;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
  transition: border-color 160ms ease, background 160ms ease;
}

.skill-upload-dialog :deep(.el-upload-dragger:hover),
.skill-upload-dialog :deep(.el-upload-dragger.is-dragover) {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
}

.skill-upload-dialog :deep(.el-upload.is-disabled .el-upload-dragger) {
  cursor: wait;
  opacity: 0.6;
}

.upload-icon {
  color: var(--color-accent);
  font-size: 1.7rem;
}

.upload-copy {
  color: var(--color-text-primary);
  font-size: 0.8rem;
}

.upload-copy em {
  color: var(--color-accent);
  font-style: normal;
  font-weight: 700;
}

.upload-hint {
  color: var(--color-text-muted);
  font-size: 0.66rem;
  line-height: 1.5;
}

.file-summary {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 0.7rem;
  padding: 0.6rem 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.file-summary__badge {
  display: grid;
  width: 2rem;
  height: 2rem;
  place-items: center;
  border-radius: var(--radius-sm);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.56rem;
  font-weight: 800;
  letter-spacing: 0.04em;
}

.file-summary__meta {
  display: grid;
  min-width: 0;
  gap: 0.2rem;
}

.file-summary__meta strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.78rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.file-summary__meta small {
  color: var(--color-text-muted);
  font-size: 0.66rem;
}

.file-summary__remove {
  color: var(--color-danger);
  font-size: 0.72rem;
}

.form-error {
  margin: 0;
  padding: 0.6rem 0.7rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.72rem;
}

.skill-upload-dialog__actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
}

.skill-upload-dialog__actions .el-button {
  min-height: 2.45rem;
  padding: 0 0.95rem;
  border-radius: var(--radius-md);
  font-weight: 700;
}

.skill-upload-dialog__actions .el-button--primary {
  border: 0;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-weight: 800;
}

.skill-upload-dialog__actions .el-button--primary:hover:not(:disabled) {
  background: var(--color-accent-strong);
}
</style>
