<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
import { ElButton } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useWorkspaceStore, workspaceStatusLabels } from '../stores/workspace.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  workspaceId: string
  zIndex?: number
}

const props = withDefaults(defineProps<Props>(), { zIndex: 40 })
const emit = defineEmits<{ close: []; deleted: [] }>()
const store = useWorkspaceStore()
const workspaceDetailState = computed(() => store.getWorkspaceDetailState(props.workspaceId))
const workspace = computed(() => workspaceDetailState.value.workspace ?? store.getWorkspaceById(props.workspaceId))
const workspaceLoadError = computed(() => workspaceDetailState.value.error)

const showDeleteConfirm = shallowRef(false)
const deleteReference = shallowRef<HTMLElement | null>(null)
const isDeleting = shallowRef(false)
const deleteError = shallowRef('')
watch(() => props.workspaceId, () => {
  void loadWorkspaceDetail()
})

async function loadWorkspaceDetail(): Promise<void> {
  await store.loadWorkspaceDetail(props.workspaceId)
}

onMounted(() => {
  void loadWorkspaceDetail()
})

function requestDeleteWorkspace(event: MouseEvent): void {
  showDeleteConfirm.value = true
  deleteReference.value = event.currentTarget as HTMLElement
}

function closeDeleteWorkspaceConfirm(): void {
  showDeleteConfirm.value = false
  deleteReference.value = null
}

async function deleteCurrentWorkspace(): Promise<void> {
  if (!workspace.value) return
  isDeleting.value = true
  deleteError.value = ''
  try {
    await store.deleteWorkspace(workspace.value.id)
    showDeleteConfirm.value = false
    emit('deleted')
    emit('close')
  } catch (error) {
    deleteError.value = error instanceof Error ? error.message : t('ws.deleteFailed')
  } finally {
    isDeleting.value = false
  }
}

</script>

<template>
  <AppDrawer
    v-if="workspace"
    eyebrow="WORKSPACE"
    :title="workspace.name"
    width="30rem"
    :z-index="zIndex"
    :aria-label="t('ws.detailAria', { name: workspace.name })"
    data-testid="workspace-drawer"
    @close="emit('close')"
  >
    <template #title>
      <div class="workspace-drawer__title">
        <span class="status-dot" :class="`is-${workspace.status}`" aria-hidden="true"></span>
        <h2>{{ workspace.name }}</h2>
      </div>
      <p class="workspace-drawer__sub">{{ workspace.projectName }} · {{ workspaceStatusLabels[workspace.status] }}</p>
    </template>

<div class="workspace-drawer__content">
        <dl class="context-list">
          <div><dt>{{ t('ws.physicalPath') }}</dt><dd><code>{{ workspace.path }}</code></dd></div>
          <div><dt>{{ t('ws.gitBranch') }}</dt><dd>{{ workspace.branch }}</dd></div>
          <div><dt>{{ t('ws.tags') }}</dt><dd class="tag-list"><span v-for="tag in workspace.tags" :key="tag">{{ tag }}</span><span v-if="!workspace.tags.length">{{ t('ws.notSet') }}</span></dd></div>
          <div><dt>{{ t('ws.updated') }}</dt><dd>{{ workspace.updatedAt }}</dd></div>
        </dl>

        <section class="drawer-danger">
          <div>
            <h3>{{ t('ws.deleteSectionTitle') }}</h3>
            <p>{{ t('ws.deleteSectionDesc') }}</p>
          </div>
          <ElButton class="drawer-danger__action" data-testid="drawer-delete-workspace" @click="requestDeleteWorkspace">{{ t('common.delete') }}</ElButton>
        </section>
      </div>

    <ActionConfirmPopover
      :open="showDeleteConfirm"
      :reference="deleteReference"
      :title="t('ws.deleteConfirmTitle')"
     :description="t('ws.deleteConfirmDesc', { name: workspace.name })"
      :submitting="isDeleting"
      :error="deleteError"
      danger
      @close="closeDeleteWorkspaceConfirm"
      @confirm="deleteCurrentWorkspace"
    />

  </AppDrawer>

  <AppDrawer v-else :eyebrow="'WORKSPACE'" :title="t('ws.drawerTitle')" data-testid="workspace-drawer" @close="emit('close')">
    <div v-if="workspaceDetailState.loading" class="workspace-drawer__missing">
      <ListSkeleton variant="row" :count="3" />
    </div>
    <div v-else-if="workspaceLoadError" class="workspace-drawer__missing">
      <strong>{{ workspaceLoadError }}</strong>
      <ElButton type="primary" @click="loadWorkspaceDetail">{{ t('common.retry') }}</ElButton>
    </div>
    <div v-else class="workspace-drawer__missing">
      <strong>{{ t('ws.notFound') }}</strong>
      <ElButton @click="emit('close')">{{ t('common.close') }}</ElButton>
    </div>
  </AppDrawer>
</template>

<style lang="scss" scoped>
.workspace-drawer__title {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.workspace-drawer__title h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.05rem;
}

.status-dot {
  width: 0.55rem;
  height: 0.55rem;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-text-muted);
}

.status-dot.is-ready { background: var(--color-accent); }
.status-dot.is-running { background: var(--color-warning); box-shadow: 0 0 0 0.2rem var(--color-warning-soft); }

.workspace-drawer__sub {
  margin: 0.35rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.workspace-drawer__content {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 0.9rem;
}

.context-list {
  display: grid;
  margin: 0;
}

.context-list > div {
  display: grid;
  grid-template-columns: 5rem minmax(0, 1fr);
  gap: 0.8rem;
  padding: 0.55rem 0;
  border-bottom: 1px solid var(--color-fill);
}

.context-list dt { color: var(--color-text-muted); font-size: 0.68rem; }
.context-list dd { margin: 0; overflow-wrap: anywhere; color: var(--color-text-secondary); font-size: 0.72rem; }
.context-list code { font-size: 0.66rem; }

.tag-list { display: flex; flex-wrap: wrap; gap: 0.3rem; }
.tag-list span { padding: 0.15rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-size: 0.62rem; }

.drawer-section {
  display: grid;
  gap: 0.6rem;
  padding: 0.85rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.drawer-section__heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 0.6rem;
}

.drawer-section__heading h3,
.drawer-danger h3 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.82rem;
}

.drawer-section__note { color: var(--color-text-muted); font-size: 0.62rem; }

.material-dropzone { display: block; width: 100%; }
.material-dropzone :deep(.el-upload) { width: 100%; }
.material-dropzone :deep(.el-upload-dragger) {
  display: grid;
  justify-items: center;
  gap: 0.35rem;
  width: 100%;
  padding: 1rem;
  border: 1.5px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  background: transparent;
  transition: border-color 160ms ease, background 160ms ease;
}
.material-dropzone :deep(.el-upload-dragger:hover) { border-color: var(--color-accent); background: var(--color-accent-soft); }
.material-dropzone__icon { color: var(--color-accent); font-size: 1.1rem; }
.material-dropzone strong { color: var(--color-text-primary); font-size: 0.76rem; }
.material-dropzone small { color: var(--color-text-muted); font-size: 0.64rem; line-height: 1.5; }

.material-locked {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.6rem;
  padding: 0.6rem 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
}

.material-locked__file { display: flex; align-items: center; gap: 0.55rem; min-width: 0; }
.material-file-icon { display: grid; width: 1.8rem; height: 1.8rem; flex: 0 0 auto; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.52rem; font-weight: 800; }
.material-locked__file strong { display: block; overflow: hidden; color: var(--color-text-primary); font-size: 0.74rem; text-overflow: ellipsis; white-space: nowrap; }
.material-locked__file small { color: var(--color-text-muted); font-size: 0.62rem; }
.material-locked__actions { display: flex; align-items: center; gap: 0.35rem; flex: 0 0 auto; }
.material-locked__badge { flex: 0 0 auto; padding: 0.15rem 0.5rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.6rem; font-weight: 700; }
.material-locked.is-pending .material-locked__badge,
.material-locked.is-uploading .material-locked__badge { background: var(--color-fill); color: var(--color-text-muted); }
.material-locked.is-failed { border-color: var(--color-danger-line); background: var(--color-danger-soft); }
.material-locked.is-failed .material-locked__badge { background: var(--color-danger-soft); color: var(--color-danger); }

.material-status { margin: 0; color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.5; }
.material-status--error { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; color: var(--color-danger); }
.material-list { display: grid; gap: 0.45rem; }
.material-submit-row { display: flex; align-items: center; justify-content: space-between; gap: 0.6rem; }
.material-submit-row__hint { color: var(--color-text-secondary); font-size: 0.68rem; }

.drawer-section__convert { justify-self: end; }

.drawer-danger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.85rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-md);
  background: var(--color-danger-soft);
}

.drawer-danger p { margin: 0.3rem 0 0; color: var(--color-text-secondary); font-size: 0.66rem; line-height: 1.5; }
.drawer-danger__action { flex: 0 0 auto; border-color: var(--color-danger-line); color: var(--color-danger); }

.workspace-drawer__missing {
  display: grid;
  flex: 1;
  gap: 0.75rem;
  place-content: center;
  justify-items: center;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
}
</style>
