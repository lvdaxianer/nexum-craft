<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { ElButton, ElCheckbox, ElInput, ElRadioButton, ElRadioGroup } from 'element-plus'
import { Close, Download } from '@element-plus/icons-vue'
import { ApiError } from '@/api'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useI18n } from '@/i18n'
import { downloadProjectMaterialRequest, saveBlobAsFile, type ProjectMaterial } from '../api'
import { formatFileSize, getMaterialKind, isTextEditableMaterial } from '../utils/material-kind'
import { useProjectMaterialStore } from '../stores/project-material.store'
import { useMaterialDrawerState } from '../composables/use-material-drawer'
import MaterialAttachmentPreview from './MaterialAttachmentPreview.vue'
import MaterialMarkdownEditor from './MaterialMarkdownEditor.vue'

const props = defineProps<{ materialId: string }>()
const emit = defineEmits<{ requestClose: []; discardClose: []; created: [materialId: string] }>()
const { t, locale } = useI18n()
const store = useProjectMaterialStore()
const { detailDrawerView, justUploadedId } = useMaterialDrawerState()
const isNewDraft = computed(() => props.materialId === 'new')
const draftDetail: ProjectMaterial = { id: 'new', projectId: store.projectId, title: '', originalFilename: null, contentType: 'text/markdown', fileSize: 0, downloadable: false, groupName: null, tags: [], status: 'ACTIVE', aiSearchable: true, currentVersion: 0, version: 0, updatedAt: '', content: '', createdAt: '' }

const detail = computed(() => store.details[props.materialId] || (isNewDraft.value ? draftDetail : undefined))
const editorRef = ref<InstanceType<typeof MaterialMarkdownEditor>>()

const downloading = ref(false)
const actionError = ref('')
const infoTitle = ref('')
const infoGroup = ref('')
const infoTags = ref('')
const infoAi = ref(true)
const infoDirty = ref(false)
const infoReady = ref(false)
const infoSaving = ref(false)
const infoError = ref('')
const infoSavedNotice = ref(false)

const formatLabel = computed(() => {
  const kind = getMaterialKind(detail.value || {})
  return t({ markdown: 'mat.formatMarkdown', pdf: 'mat.formatPdf', word: 'mat.formatWord', excel: 'mat.formatExcel', image: 'mat.formatImage', other: 'mat.formatOther' }[kind])
})
const headerTitle = computed(() => isNewDraft.value ? t('mat.createTitle') : detail.value ? (isTextEditableMaterial(detail.value) ? detail.value.title : (detail.value.originalFilename || detail.value.title)) : t('mat.preview'))
const updatedLabel = computed(() => {
  if (!detail.value?.updatedAt) return ''
  return new Intl.DateTimeFormat(locale.value === 'zh' ? 'zh-CN' : 'en-US', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false }).format(new Date(detail.value.updatedAt))
})

watch(() => [detailDrawerView.value, detail.value?.id], ([view, id]) => {
  if (view === 'info' && detail.value) hydrateInfo()
  else if (view === 'content') { infoReady.value = false; infoError.value = ''; infoSavedNotice.value = false }
}, { immediate: true })

watch([infoTitle, infoGroup, infoTags, infoAi], () => {
  if (!infoReady.value) return
  infoDirty.value = true
  infoSavedNotice.value = false
})

onMounted(() => {
  if (!isNewDraft.value && !store.details[props.materialId]) void store.open(props.materialId)
})

function hydrateInfo() {
  const m = detail.value
  if (!m) return
  infoReady.value = false
  infoTitle.value = m.title
  infoGroup.value = m.groupName ?? ''
  infoTags.value = m.tags.join(', ')
  infoAi.value = m.aiSearchable
  infoError.value = ''
  infoDirty.value = false
  void nextTick(() => { infoReady.value = true })
}

async function saveInfo(): Promise<boolean> {
  const m = detail.value
  if (!m || infoSaving.value) return false
  infoError.value = ''
  if (!infoTitle.value.trim()) { infoError.value = t('mat.titleRequired'); return false }
  infoSaving.value = true
  try {
    const tags = infoTags.value.split(/[,，]/).map((tag) => tag.trim()).filter(Boolean).slice(0, 16)
    await store.save(props.materialId, { title: infoTitle.value.trim(), content: m.content, groupName: infoGroup.value.trim() || null, tags, aiSearchable: infoAi.value, version: m.version })
    infoDirty.value = false
    infoSavedNotice.value = true
    return true
  } catch (error) {
    infoError.value = error instanceof ApiError && error.code === 'PROJECT_MATERIAL_TITLE_CONFLICT'
      ? t('mat.titleConflict')
      : error instanceof ApiError && error.code === 'PROJECT_MATERIAL_VERSION_CONFLICT'
        ? t('mat.versionConflict')
        : error instanceof Error ? error.message : t('mat.saveFailed')
    return false
  } finally {
    infoSaving.value = false
  }
}

async function downloadCurrent() {
  if (downloading.value || !detail.value) return
  downloading.value = true
  actionError.value = ''
  try {
    const result = await downloadProjectMaterialRequest(detail.value.projectId, props.materialId)
    saveBlobAsFile(result.blob, result.filename)
  } catch {
    actionError.value = t('mat.previewFailed')
  } finally {
    downloading.value = false
  }
}

async function beforeClose(): Promise<boolean> {
  if (detailDrawerView.value === 'info') return infoDirty.value ? saveInfo() : true
  return editorRef.value ? editorRef.value.flushForClose() : true
}

defineExpose({ beforeClose })
</script>

<template>
  <div class="detail-drawer-shell">
    <header class="detail-header">
      <div class="detail-heading">
        <p class="eyebrow">{{ detail && (isNewDraft || isTextEditableMaterial(detail)) ? t('mat.mdEyebrow') : t('mat.docEyebrow') }}</p>
        <h2 class="detail-title" :title="headerTitle">{{ headerTitle }}</h2>
        <div v-if="detail && !isNewDraft" class="detail-meta">
          <span v-if="detail.originalFilename" class="mono">{{ detail.originalFilename }}</span><span v-else>{{ formatLabel }}</span>
          <span>·</span><span class="mono">{{ formatFileSize(detail.fileSize) }}</span>
          <span>·</span><span class="mono">v{{ detail.currentVersion }}</span>
          <span>·</span><span class="mono">{{ updatedLabel }}</span>
          <span class="detail-status" :class="{ deprecated: detail.status === 'DEPRECATED' }"><i></i>{{ detail.status === 'ACTIVE' ? t('mat.statusActive') : t('mat.statusDeprecated') }}</span>
        </div>
      </div>
      <div class="detail-header-actions">
        <ElButton v-if="detail && !isNewDraft && detailDrawerView === 'content'" size="small" :icon="Download" :loading="downloading" :disabled="downloading" @click="downloadCurrent">{{ t('mat.downloadOriginal') }}</ElButton>
        <ElButton size="small" class="close-icon-btn" :icon="Close" :aria-label="t('mat.close')" data-testid="close-detail-drawer" @click="emit('requestClose')" />
      </div>
    </header>

    <div v-if="detail && !isNewDraft" class="detail-viewbar">
      <ElRadioGroup :model-value="detailDrawerView" size="small" @update:model-value="(val: string | number | boolean | undefined) => detailDrawerView = val === 'info' ? 'info' : 'content'">
        <ElRadioButton value="content">{{ isTextEditableMaterial(detail) ? t('mat.modeSplit') : t('mat.preview') }}</ElRadioButton>
        <ElRadioButton value="info">{{ t('mat.info') }}</ElRadioButton>
      </ElRadioGroup>
    </div>

    <div v-if="justUploadedId === props.materialId && detailDrawerView === 'content'" class="material-upload-success-banner" role="status">
      <span>{{ t('mat.uploadSuccess') }}</span>
      <small>{{ t('mat.uploadHint') }}</small>
    </div>
    <div v-if="actionError" class="drawer-action-error" role="alert">{{ actionError }}</div>

    <div v-if="!detail" class="detail-loading-body">
      <div v-if="store.detailError" class="detail-load-error" role="alert">
        <p>{{ store.detailError }}</p><ElButton size="small" type="primary" plain @click="store.open(props.materialId)">{{ t('mat.retry') }}</ElButton>
      </div>
      <ListSkeleton v-else variant="row" :count="5" />
    </div>

    <div v-else-if="detailDrawerView === 'info'" class="info-body">
      <h3>{{ t('mat.infoReadonly') }}</h3>
      <dl class="kv-grid">
        <dt>{{ t('mat.infoOriginalName') }}</dt><dd class="mono">{{ detail.originalFilename || `${detail.title}.md` }}</dd>
        <dt>{{ t('mat.infoFormat') }}</dt><dd>{{ formatLabel }}</dd>
        <dt>{{ t('mat.infoSize') }}</dt><dd class="mono">{{ formatFileSize(detail.fileSize) }}</dd>
        <dt>{{ t('mat.infoVersion') }}</dt><dd class="mono">v{{ detail.currentVersion }}</dd>
        <dt>{{ t('mat.infoUpdated') }}</dt><dd class="mono">{{ updatedLabel }}</dd>
        <dt>{{ t('mat.infoStatus') }}</dt><dd>{{ detail.status === 'ACTIVE' ? t('mat.statusActive') : t('mat.statusDeprecated') }}</dd>
        <dt>{{ t('mat.infoStorage') }}</dt><dd>{{ t('mat.infoStorageValue') }}</dd>
      </dl>

      <h3>{{ t('mat.infoEditable') }}</h3>
      <div class="info-form-card">
        <div v-if="infoSavedNotice" class="info-saved-inline" role="status">{{ t('mat.infoSaved') }}</div>
        <label class="info-field"><span>{{ t('mat.fieldTitle') }} *</span><ElInput v-model="infoTitle" maxlength="160" /></label>
        <div class="info-field-row">
          <label class="info-field"><span>{{ t('mat.colGroup') }}</span><ElInput v-model="infoGroup" :placeholder="t('mat.groupPh')" maxlength="128" /></label>
          <label class="info-field"><span>{{ t('mat.colTags') }}</span><ElInput v-model="infoTags" :placeholder="t('mat.fieldTagsPh')" /></label>
        </div>
        <div class="info-form-bottom"><ElCheckbox v-model="infoAi">{{ t('mat.aiSearchable') }}</ElCheckbox><small>{{ t('mat.infoSaveHint') }}</small></div>
        <div v-if="infoError" class="info-error" role="alert" data-testid="info-error">{{ infoError }}</div>
      </div>
      <div class="info-actions"><ElButton type="primary" data-testid="save-info-button" :loading="infoSaving" :disabled="infoSaving || !infoDirty" @click="saveInfo">{{ t('mat.infoSave') }}</ElButton></div>
    </div>

    <MaterialMarkdownEditor v-else-if="isTextEditableMaterial(detail)" ref="editorRef" :material-id="props.materialId" @created="(id: string) => emit('created', id)" @discard-close="emit('discardClose')" />
    <MaterialAttachmentPreview v-else :material-id="props.materialId" />
  </div>
</template>

<style lang="scss" scoped>
.detail-drawer-shell { height: 100%; display: flex; flex-direction: column; overflow: hidden; background: var(--color-surface); }
.detail-header { display: flex; flex-wrap: wrap; align-items: flex-start; justify-content: space-between; gap: 0.75rem 1rem; padding: 0.85rem 1.25rem; border-bottom: 1px solid var(--color-border); flex-shrink: 0; }
.detail-heading { min-width: 0; flex: 1; }.eyebrow { margin: 0; color: var(--color-accent); font-size: var(--font-size-xs); font-weight: 600; letter-spacing: 0.14em; }
.detail-title { margin: 0.25rem 0; font-size: var(--font-size-title); line-height: 1.25; font-weight: 700; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.detail-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; color: var(--color-text-muted); font-size: var(--font-size-sm); }.mono { font-family: var(--font-mono); font-variant-numeric: tabular-nums; }
.detail-status { display: inline-flex; align-items: center; gap: 0.3rem; color: var(--color-text-secondary); font-size: var(--font-size-xs); }.detail-status i { width: 0.4rem; height: 0.4rem; border-radius: 50%; background: var(--color-accent); }.detail-status.deprecated i { background: var(--color-border-strong); }
.detail-header-actions { display: flex; align-items: center; gap: 0.35rem; flex-shrink: 0; }.close-icon-btn { min-width: 2rem; }
.detail-viewbar { display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; padding: 0.4rem 1.25rem; border-bottom: 1px solid var(--color-border); flex-shrink: 0; }
.material-upload-success-banner { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 0.5rem; padding: 0.45rem 1.25rem; background: var(--color-accent-soft); border-bottom: 1px solid var(--color-accent-line); color: var(--color-accent-deep); font-size: var(--font-size-sm); font-weight: 600; flex-shrink: 0; }.material-upload-success-banner small { color: var(--color-text-secondary); font-weight: 400; font-size: var(--font-size-xs); }
.drawer-action-error, .info-error { padding: 0.45rem 1.25rem; background: var(--color-danger-soft); color: var(--color-danger-ink); font-size: var(--font-size-sm); }
.detail-loading-body { flex: 1; padding: 1.25rem; }.detail-load-error { display: grid; justify-items: start; gap: 0.5rem; padding: 1rem; color: var(--color-danger-ink); }
.info-body { flex: 1; overflow-y: auto; padding: 1.25rem 1.5rem 2rem; }.info-body h3 { margin: 0 0 0.7rem; font-size: var(--font-size-md); }.info-body h3 + .kv-grid { margin-bottom: 1.4rem; }
.kv-grid { display: grid; grid-template-columns: 8rem minmax(0, 1fr); margin: 0 0 1.5rem; border-top: 1px solid var(--color-border); }
.kv-grid dt, .kv-grid dd { margin: 0; padding: 0.55rem 0.2rem; border-bottom: 1px solid var(--color-border); font-size: var(--font-size-base); }.kv-grid dt { color: var(--color-text-muted); }.kv-grid dd { color: var(--color-text-primary); word-break: break-word; }
.info-form-card { display: grid; gap: 0.8rem; padding: 1rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.info-field { display: grid; gap: 0.35rem; font-size: var(--font-size-sm); font-weight: 600; }.info-field-row { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.4fr); gap: 0.85rem; }.info-field-row .info-field { min-width: 0; }
.info-form-bottom { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem; }.info-form-bottom small { color: var(--color-text-muted); font-size: var(--font-size-xs); }.info-error { border-radius: var(--radius-sm); padding: 0.5rem 0.7rem; }.info-saved-inline { color: var(--color-accent-strong); font-size: var(--font-size-sm); }.info-actions { margin-top: 1rem; display: flex; justify-content: flex-end; }
@media (max-width: 800px) { .info-field-row { grid-template-columns: 1fr; }.kv-grid { grid-template-columns: 6.5rem minmax(0, 1fr); }.detail-title { font-size: var(--font-size-md); white-space: normal; } }
</style>
