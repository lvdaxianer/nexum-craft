<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElInput, ElMessageBox } from 'element-plus'
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import WorkspaceCreateForm from '@/modules/workspace/components/WorkspaceCreateForm.vue'
import WorkspaceCloneDialog from '@/modules/workspace/components/WorkspaceCloneDialog.vue'
import WorkspaceDrawer from '@/modules/workspace/components/WorkspaceDrawer.vue'
import ProjectRepositoryManager from './ProjectRepositoryManager.vue'
import { useWorkspaceClone } from '@/modules/workspace/useWorkspaceClone'
import { PROJECT_CONTEXT_MAX_LENGTH, PROJECT_DESCRIPTION_MAX_LENGTH, PROJECT_NAME_MAX_LENGTH } from '../constants'
import { useProjectStore } from '../stores/project.store'
import { useWorkspaceStore, workspaceStatusLabels } from '@/modules/workspace/stores/workspace.store'
import type { WorkspaceRecord } from '@/modules/workspace/stores/workspace.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

type DrawerTab = 'workspaces' | 'members' | 'settings'

interface Props {
  projectId: string
  initialTab?: DrawerTab
}

const props = withDefaults(defineProps<Props>(), { initialTab: 'workspaces' })
const emit = defineEmits<{ close: []; deleted: [id: string] }>()

const router = useRouter()
const projectStore = useProjectStore()
const workspaceStore = useWorkspaceStore()
const cloneFlow = useWorkspaceClone()
const {
  branches: cloneBranches,
  branchesLoading: cloneBranchesLoading,
  branchError: cloneBranchError,
  cloneError,
  confirm: confirmCloneRequest,
  currentBranch: cloneCurrentBranch,
  dialogProjectType,
  isCloning,
  open: openCloneRequest,
  close: closeCloneRequest,
  retryBranches: retryCloneBranchesRequest,
  source: cloneSource,
} = cloneFlow

const activeTab = shallowRef<DrawerTab>(props.initialTab)
const createOpen = shallowRef(false)
const detailWorkspaceId = shallowRef<string | null>(null)
const workspaceView = shallowRef<'active' | 'archived'>('active')
const archivingId = shallowRef<string | null>(null)
const deletingId = shallowRef<string | null>(null)
const deleteSubmitting = shallowRef(false)
const lifecycleSubmitting = shallowRef(false)
const projectDeleting = shallowRef(false)
const projectMetadataEditing = shallowRef(false)
const projectMetadataSubmitting = shallowRef(false)
const projectNameDraft = shallowRef('')
const projectDescriptionDraft = shallowRef('')
const projectContextDraft = shallowRef('')
const actionError = shallowRef('')

watch(() => props.initialTab, (tab) => { activeTab.value = tab })

const project = computed(() => projectStore.getProjectById(props.projectId))
const projectArchived = computed(() => Boolean(project.value?.archived))
const projectDetailState = computed(() => projectStore.getProjectDetailState(props.projectId))
const projectWorkspaceState = computed(() => workspaceStore.getProjectWorkspaceState(props.projectId))
const allProjectWorkspaces = computed(() => workspaceStore.getWorkspacesByProject(props.projectId))
const activeWorkspaces = computed(() => allProjectWorkspaces.value.filter((workspace) => !workspace.archived))
const archivedWorkspaces = computed(() => allProjectWorkspaces.value.filter((workspace) => workspace.archived))
const visibleWorkspaces = computed(() => (workspaceView.value === 'archived' ? archivedWorkspaces.value : activeWorkspaces.value))
const isLoadingWorkspaces = computed(() => projectWorkspaceState.value.loading && !allProjectWorkspaces.value.length)
const drawerLoadError = computed(() => projectDetailState.value.error || projectWorkspaceState.value.error)

async function loadDrawerData(): Promise<void> {
  await Promise.all([
    projectStore.loadProjectDetail(props.projectId),
    workspaceStore.loadWorkspacesByProject(props.projectId),
  ])
}

onMounted(() => { void loadDrawerData() })

async function toggleProjectArchive(): Promise<void> {
  if (!project.value || lifecycleSubmitting.value) return
  lifecycleSubmitting.value = true
  actionError.value = ''
  try {
    if (project.value.archived) {
      await projectStore.restoreProject(project.value.id)
    } else {
      await projectStore.archiveProject(project.value.id)
    }
  } catch (error) {
    actionError.value = error instanceof Error ? error.message : t('pj.actionFailed')
  } finally {
    lifecycleSubmitting.value = false
  }
}

/**
 * 将活动项目的名称和描述复制到编辑草稿。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
function startProjectMetadataEdit(): void {
  if (!project.value || project.value.archived || projectMetadataSubmitting.value) return
  actionError.value = ''
  projectNameDraft.value = project.value.name
  projectDescriptionDraft.value = project.value.description
  projectContextDraft.value = project.value.context
  projectMetadataEditing.value = true
}

/**
 * 取消项目资料编辑并清除本地草稿。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
function cancelProjectMetadataEdit(): void {
  if (projectMetadataSubmitting.value) return
  projectMetadataEditing.value = false
  actionError.value = ''
}

/**
 * 校验项目资料草稿的前端必填边界。
 * @return 是否允许提交
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
function validateProjectMetadata(): boolean {
  if (projectNameDraft.value.trim()) return true
  actionError.value = t('pj.nameRequired')
  return false
}

/**
 * 保存项目名称和描述，并在成功后退出编辑态。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
async function saveProjectMetadata(): Promise<void> {
  if (!project.value || project.value.archived || projectMetadataSubmitting.value || !validateProjectMetadata()) return
  projectMetadataSubmitting.value = true
  actionError.value = ''
  try {
    await projectStore.updateProject(project.value.id, {
      name: projectNameDraft.value.trim(),
      description: projectDescriptionDraft.value.trim(),
      context: projectContextDraft.value.trim(),
    })
    projectMetadataEditing.value = false
  } catch (error) {
    actionError.value = error instanceof Error ? error.message : t('pj.metaSaveFailed')
  } finally {
    projectMetadataSubmitting.value = false
  }
}

async function requestProjectDelete(): Promise<void> {
  if (!project.value?.archived || projectDeleting.value) return
  actionError.value = ''
  try {
    await ElMessageBox.confirm(
      t('pj.deleteConfirm', { name: project.value.name }),
      t('pj.deleteTitle'),
      { type: 'warning', confirmButtonText: t('pj.confirmDelete'), cancelButtonText: t('common.cancel') },
    )
  } catch {
    return
  }
  if (!project.value?.archived || projectDeleting.value) return
  projectDeleting.value = true
  try {
    const deletedProjectId = project.value.id
    await projectStore.deleteProject(deletedProjectId)
    emit('deleted', deletedProjectId)
    emit('close')
  } catch (error) {
    actionError.value = error instanceof Error ? error.message : t('pj.deleteFailed')
  } finally {
    projectDeleting.value = false
  }
}

async function toggleArchive(workspace: WorkspaceRecord, archive: boolean): Promise<void> {
  if (archivingId.value || projectArchived.value) return
  archivingId.value = workspace.id
  actionError.value = ''
  try {
    if (archive) await workspaceStore.archiveWorkspace(workspace.id)
    else await workspaceStore.restoreWorkspace(workspace.id)
  } catch (error) {
    actionError.value = error instanceof Error ? error.message : t('pj.actionFailed')
  } finally {
    archivingId.value = null
  }
}

const tabs: Array<{ key: DrawerTab; label: string }> = [
  { key: 'workspaces', label: t('pj.tabWorkspaces') },
  { key: 'members', label: t('pj.tabMembers') },
  { key: 'settings', label: t('pj.tabSettings') },
]

function enterWorkspace(workspace: WorkspaceRecord): void {
  void router.push(`/workspaces/${workspace.id}/session`)
}

function openClone(workspace: WorkspaceRecord): void {
  void openCloneRequest(workspace.id)
}

function closeClone(): void {
  closeCloneRequest()
}

function retryCloneBranches(): void {
  void retryCloneBranchesRequest()
}

async function confirmClone(payload: { name: string; branch?: string }): Promise<void> {
  try {
    const clone = await confirmCloneRequest(payload)
    if (clone) {
      emit('close')
      await router.push(`/workspaces/${clone.id}/session`)
    }
  } catch {
    // 克隆错误由共享流程保留在当前表单状态中。
  }
}

function requestDelete(workspace: WorkspaceRecord): void {
  actionError.value = ''
  deletingId.value = workspace.id
}

function cancelDelete(): void {
  if (!deleteSubmitting.value) deletingId.value = null
}

async function confirmDelete(): Promise<void> {
  if (!deletingId.value) return
  deleteSubmitting.value = true
  actionError.value = ''
  try {
    await workspaceStore.deleteWorkspace(deletingId.value)
    deletingId.value = null
  } catch (error) {
    actionError.value = error instanceof Error ? error.message : t('pj.deleteFailed')
  } finally {
    deleteSubmitting.value = false
  }
}

function handleCreated(workspace: WorkspaceRecord): void {
  createOpen.value = false
  void router.push(`/workspaces/${workspace.id}/session`)
}
</script>

<template>
  <AppDrawer
    eyebrow="PROJECT"
    :title="project?.name ?? t('pj.drawerFallback')"
    :aria-label="t('pj.drawerAria', { name: project?.name ?? t('pj.drawerFallback') })"
    data-testid="project-drawer"
    @close="emit('close')"
  >
    <template #subheader>
    <nav class="project-drawer__tabs" :aria-label="t('pj.tabsAria')">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        class="project-drawer__tab"
        :class="{ 'project-drawer__tab--active': activeTab === tab.key }"
        type="button"
        :data-tab="tab.key"
        @click="activeTab = tab.key"
      >{{ tab.label }}<span v-if="tab.key === 'workspaces'" class="project-drawer__tab-count">{{ activeWorkspaces.length }}</span></button>
    </nav>
    <p v-if="actionError" class="project-drawer__error" role="alert">{{ actionError }}</p>
    <p v-if="drawerLoadError" class="project-drawer__error" role="alert">{{ drawerLoadError }} <ElButton link type="primary" @click="loadDrawerData">{{ t('common.retry') }}</ElButton></p>
    </template>

    <div v-show="activeTab === 'workspaces'" class="project-drawer__tab-body">
      <div class="project-drawer__toolbar">
        <span class="workspace-filter" role="tablist" :aria-label="t('pj.wsFilterAria')">
          <button class="workspace-filter__item" :class="{ 'workspace-filter__item--on': workspaceView === 'active' }" type="button" data-testid="filter-active" @click="workspaceView = 'active'">{{ t('pj.wsActive', { count: activeWorkspaces.length }) }}</button>
          <button class="workspace-filter__item" :class="{ 'workspace-filter__item--on': workspaceView === 'archived' }" type="button" data-testid="filter-archived" @click="workspaceView = 'archived'">{{ t('pj.wsArchived', { count: archivedWorkspaces.length }) }}</button>
        </span>
        <ElButton size="small" type="primary" :disabled="projectArchived" data-testid="drawer-create-workspace" @click="createOpen = true">{{ projectArchived ? t('pj.projectArchived') : t('pj.newWorkspacePlus') }}</ElButton>
      </div>
      <ListSkeleton v-if="isLoadingWorkspaces" variant="row" :count="3" />
      <ListEmpty v-else-if="!visibleWorkspaces.length" :title="workspaceView === 'archived' ? t('pj.wsEmptyArchived') : t('pj.wsEmptyActive')" :description="workspaceView === 'archived' ? t('pj.wsEmptyArchivedDesc') : t('pj.wsEmptyActiveDesc')">
        <button v-if="workspaceView === 'active' && !projectArchived" type="button" @click="createOpen = true">{{ t('pj.newWorkspacePlus') }}</button>
      </ListEmpty>
      <ul v-else class="workspace-rows">
        <li v-for="workspace in visibleWorkspaces" :key="workspace.id" class="workspace-row" :class="{ 'workspace-row--archived': workspace.archived }">
          <span class="workspace-row__status" :class="`is-${workspace.status}`" aria-hidden="true"></span>
          <span class="workspace-row__main">
            <strong>{{ workspace.name }}</strong>
            <small>{{ workspace.branch }} · {{ workspace.archived ? t('pj.archived') : workspaceStatusLabels[workspace.status] }}</small>
          </span>
          <span class="workspace-row__actions">
            <template v-if="deletingId === workspace.id">
              <span class="workspace-row__confirm">
                <span class="workspace-row__confirm-copy">{{ t('ws.deleteConfirmDesc', { name: workspace.name }) }}</span>
                <ElButton size="small" type="danger" :loading="deleteSubmitting" :disabled="deleteSubmitting" @click="confirmDelete">{{ deleteSubmitting ? t('pj.deleting') : t('pj.confirmDelete') }}</ElButton>
                <ElButton size="small" :disabled="deleteSubmitting" @click="cancelDelete">{{ t('common.cancel') }}</ElButton>
              </span>
            </template>
            <template v-else-if="workspace.archived">
              <ElButton size="small" text type="primary" :loading="archivingId === workspace.id" :disabled="projectArchived" :data-testid="`drawer-restore-${workspace.id}`" @click="toggleArchive(workspace, false)">{{ t('pj.restoreBtn') }}</ElButton>
              <ElButton size="small" text type="danger" :data-testid="`drawer-delete-${workspace.id}`" @click="requestDelete(workspace)">{{ t('common.delete') }}</ElButton>
            </template>
            <template v-else>
              <ElButton size="small" text type="primary" :disabled="projectArchived" @click="enterWorkspace(workspace)">{{ t('pj.enter') }}</ElButton>
              <ElButton size="small" text type="primary" :disabled="projectArchived" :data-testid="`drawer-clone-${workspace.id}`" @click="openClone(workspace)">{{ t('ws.cloneSession') }}</ElButton>
              <ElButton size="small" text :data-testid="`drawer-detail-${workspace.id}`" @click="detailWorkspaceId = workspace.id">{{ t('ws.detail') }}</ElButton>
              <ElButton size="small" text :loading="archivingId === workspace.id" :disabled="projectArchived" :data-testid="`drawer-archive-${workspace.id}`" @click="toggleArchive(workspace, true)">{{ t('pj.archive') }}</ElButton>
              <ElButton size="small" text type="danger" :data-testid="`drawer-delete-${workspace.id}`" @click="requestDelete(workspace)">{{ t('common.delete') }}</ElButton>
            </template>
          </span>
        </li>
      </ul>
    </div>

    <div v-show="activeTab === 'members'" class="project-drawer__tab-body">
      <ul v-if="project?.members?.length" class="member-rows" data-testid="member-list">
        <li v-for="member in project.members" :key="member.id" class="member-row">
          <span class="member-row__avatar" aria-hidden="true">{{ member.name.slice(0, 1) }}</span>
          <span class="member-row__main"><strong>{{ member.name }}</strong></span>
          <span class="member-row__role">{{ member.role }}</span>
        </li>
      </ul>
      <p v-if="project?.members?.length" class="project-drawer__hint">{{ t('pj.membersHint', { count: project.memberCount, shown: project.members.length }) }}</p>
      <ListEmpty v-else :title="t('pj.membersEmptyTitle')" :description="t('pj.membersEmptyDesc', { count: project?.memberCount ?? 0 })">
        <RouterLink to="/organization/users" @click="emit('close')">{{ t('pj.goOrg') }}</RouterLink>
      </ListEmpty>
    </div>

    <div v-show="activeTab === 'settings'" class="project-drawer__tab-body">
      <ProjectRepositoryManager v-if="project" :project-id="projectId" :disabled="project.archived" />
      <div v-if="project" class="project-settings__heading">
        <span>{{ t('pj.metaTitle') }}</span>
        <ElButton
          v-if="!project.archived && !projectMetadataEditing"
          size="small"
          text
          type="primary"
          data-testid="drawer-edit-project"
          @click="startProjectMetadataEdit"
        >{{ t('pj.edit') }}</ElButton>
      </div>
      <div v-if="project && projectMetadataEditing" class="project-metadata-form">
        <label class="project-metadata-form__field">
          <span>{{ t('pj.nameLabel') }}</span>
          <ElInput v-model="projectNameDraft" :maxlength="PROJECT_NAME_MAX_LENGTH" autocomplete="off" data-testid="drawer-project-name-input" :disabled="projectMetadataSubmitting" />
        </label>
        <label class="project-metadata-form__field">
          <span>{{ t('pj.descLabel') }}</span>
          <ElInput v-model="projectDescriptionDraft" :maxlength="PROJECT_DESCRIPTION_MAX_LENGTH" show-word-limit type="textarea" :rows="4" data-testid="drawer-project-description-input" :disabled="projectMetadataSubmitting" />
        </label>
        <label class="project-metadata-form__field">
          <span>{{ t('pj.contextLabel') }} <small>{{ t('pj.optional') }}</small></span>
          <ElInput v-model="projectContextDraft" :maxlength="PROJECT_CONTEXT_MAX_LENGTH" show-word-limit type="textarea" :rows="6" data-testid="drawer-project-context-input" :disabled="projectMetadataSubmitting" />
        </label>
        <div class="project-metadata-form__actions">
          <ElButton size="small" :disabled="projectMetadataSubmitting" data-testid="drawer-cancel-project" @click="cancelProjectMetadataEdit">{{ t('common.cancel') }}</ElButton>
          <ElButton size="small" type="primary" :loading="projectMetadataSubmitting" :disabled="projectMetadataSubmitting" data-testid="drawer-save-project" @click="saveProjectMetadata">{{ projectMetadataSubmitting ? t('common.saving') : t('common.save') }}</ElButton>
        </div>
      </div>
      <dl v-if="project && !projectMetadataEditing" class="settings-list">
        <div><dt>{{ t('pj.nameLabel') }}</dt><dd>{{ project.name }}</dd></div>
        <div><dt>{{ t('pj.descLabel') }}</dt><dd>{{ project.description || t('pj.noDescription') }}</dd></div>
        <div><dt>{{ t('pj.contextLabel') }}</dt><dd class="settings-list__context">{{ project.context || t('pj.noContext') }}</dd></div>
        <div><dt>{{ t('pj.typeLabel') }}</dt><dd>{{ project.type === 'git' ? t('ws.projectTypeGit') : project.type === 'folder' ? t('ws.projectTypeFolder') : t('ws.projectTypeBlank') }}</dd></div>
        <div><dt>{{ t('pj.sourceLabel') }}</dt><dd>{{ project.source }}</dd></div>
        <div><dt>{{ t('pj.tabMembers') }} / {{ t('pj.tabWorkspaces') }}</dt><dd>{{ t('pj.memberWsLabel', { members: project.memberCount, count: activeWorkspaces.length }) }}</dd></div>
        <div><dt>{{ t('pj.statusLabel') }}</dt><dd>{{ project.archived ? t('pj.archived') : t('pj.statusActive') }}</dd></div>
      </dl>
      <div v-if="project" class="lifecycle-block">
        <div>
          <strong>{{ project.archived ? t('pj.restoreProject') : t('pj.archiveProject') }}</strong>
          <p>{{ project.archived ? t('pj.restoreDesc') : t('pj.archiveDesc') }}</p>
        </div>
        <ElButton
          :type="project.archived ? 'primary' : 'warning'"
          plain
          :loading="lifecycleSubmitting"
          :disabled="lifecycleSubmitting"
          data-testid="drawer-project-lifecycle"
          @click="toggleProjectArchive"
        >{{ lifecycleSubmitting ? t('ws.taskProcessing') : (project.archived ? t('pj.restoreProject') : t('pj.archiveProject')) }}</ElButton>
      </div>
      <div v-if="project?.archived" class="lifecycle-block lifecycle-block--danger">
        <div>
          <strong>{{ t('pj.deleteSectionTitle') }}</strong>
          <p>{{ t('pj.deleteSectionDesc') }}</p>
        </div>
        <ElButton size="small" type="danger" plain :loading="projectDeleting" :disabled="projectDeleting" data-testid="drawer-delete-project" @click="requestProjectDelete">
          {{ projectDeleting ? t('pj.deleting') : t('pj.deleteProject') }}
        </ElButton>
      </div>
      <p class="project-drawer__hint">{{ t('pj.metaHint') }}</p>
    </div>

    <Transition name="create-slide">
      <div v-if="createOpen" class="project-drawer__create" data-testid="drawer-create-panel">
        <div class="panel-heading">
          <h3>{{ t('pj.newWsTitle') }}</h3>
          <button class="project-drawer__panel-close" type="button" :aria-label="t('pj.closeNewAria')" @click="createOpen = false">✕</button>
        </div>
        <WorkspaceCreateForm :preset-project-id="projectId" @created="handleCreated" @cancel="createOpen = false" />
      </div>
    </Transition>

    <WorkspaceDrawer
      v-if="detailWorkspaceId"
      :workspace-id="detailWorkspaceId"
      :z-index="42"
      @close="detailWorkspaceId = null"
      @deleted="detailWorkspaceId = null"
    />

    <WorkspaceCloneDialog
      :open="Boolean(cloneSource)"
      :workspace-name="cloneSource?.name || ''"
      :project-type="dialogProjectType"
      :current-branch="cloneCurrentBranch"
      :branches="cloneBranches"
      :branches-loading="cloneBranchesLoading"
      :branch-error="cloneBranchError"
      :error="cloneError"
      :submitting="isCloning"
      @close="closeClone"
      @confirm="confirmClone"
      @retry-branches="retryCloneBranches"
    />
  </AppDrawer>
</template>

<style lang="scss" scoped>
.project-drawer__tabs {
  display: flex;
  gap: 0.4rem;
  border-bottom: 1px solid var(--color-border);
  padding-bottom: 0.6rem;
}

.project-drawer__tab {
  padding: 0.4rem 0.7rem;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.76rem;
  font-weight: 700;
}

.project-drawer__tab--active {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.project-drawer__tab-count {
  display: inline-block;
  margin-left: 0.35rem;
  padding: 0.02rem 0.38rem;
  border-radius: var(--radius-pill);
  background: var(--color-fill);
  color: var(--color-text-secondary);
  font-size: 0.68rem;
  font-variant-numeric: tabular-nums;
}

.project-drawer__tab--active .project-drawer__tab-count {
  background: var(--color-accent-soft-strong);
  color: var(--color-accent);
}

.project-drawer__tab-body {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 0.7rem;
}

.project-drawer__toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.project-settings__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--color-text-primary);
  font-size: 0.78rem;
  font-weight: 800;
}

.project-metadata-form {
  display: grid;
  gap: 0.75rem;
  padding: 0.85rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.project-metadata-form__field {
  display: grid;
  gap: 0.35rem;
  color: var(--color-text-muted);
  font-size: 0.7rem;
  font-weight: 700;
}

.project-metadata-form__field :deep(.el-input__wrapper),
.project-metadata-form__field :deep(.el-textarea__inner) {
  background: var(--color-surface);
  box-shadow: 0 0 0 1px var(--color-border) inset;
  color: var(--color-text-primary);
}

.project-metadata-form__field :deep(.el-textarea__inner) { resize: vertical; }

.project-metadata-form__actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.45rem;
}

.project-drawer__error {
  margin: 0;
  padding: 0.5rem 0.7rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.72rem;
}

.lifecycle-block {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.85rem;
  border: 1px solid var(--color-warning-soft, var(--color-border));
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.lifecycle-block strong { color: var(--color-text-primary); font-size: 0.8rem; }
.lifecycle-block p { margin: 0.3rem 0 0; color: var(--color-text-muted); font-size: 0.66rem; line-height: 1.5; }

.lifecycle-block--danger {
  align-items: flex-start;
  border-color: var(--color-danger-line);
  background: var(--color-danger-soft);
}

.lifecycle-block--danger > div:first-child { min-width: 0; flex: 1; }
.lifecycle-block--danger > .el-button { flex-shrink: 0; }

.project-drawer__hint {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.workspace-rows {
  display: grid;
  gap: 0.45rem;
  margin: 0;
  padding: 0;
  list-style: none;
}

.workspace-row {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.6rem 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.workspace-row__status {
  width: 0.5rem;
  height: 0.5rem;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-text-muted);
}

.workspace-row__status.is-ready { background: var(--color-accent); }
.workspace-row__status.is-running { background: var(--color-warning); box-shadow: 0 0 0 0.2rem var(--color-warning-soft); }

.workspace-row__main {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 0.15rem;
}

.workspace-row__main strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.78rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.workspace-row__main small {
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 0.64rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.workspace-row__confirm { display: flex; gap: 0.35rem; }

.workspace-row__actions {
  display: flex;
  flex: 0 0 auto;
  flex-wrap: wrap;
  justify-content: flex-end;
  align-items: center;
  margin-left: auto;
}

.workspace-row__actions .el-button {
  margin-left: 0;
  padding: 0.35rem 0.45rem;
}

.workspace-row--archived { opacity: 0.72; }

.workspace-filter {
  display: inline-flex;
  gap: 0.25rem;
  padding: 0.15rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
}

.workspace-filter__item {
  padding: 0.25rem 0.55rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 0.68rem;
  font-weight: 700;
}

.workspace-filter__item:hover:not(.workspace-filter__item--on) {
  color: var(--color-text-primary);
}

.workspace-filter__item--on {
  background: var(--color-accent);
  box-shadow: 0 2px 8px color-mix(in srgb, var(--color-accent) 35%, transparent);
  color: var(--color-on-accent);
  font-weight: 800;
}

.member-rows {
  display: grid;
  gap: 0.45rem;
  margin: 0;
  padding: 0;
  list-style: none;
}

.member-row {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.member-row__avatar {
  display: grid;
  width: 1.9rem;
  height: 1.9rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 50%;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.72rem;
  font-weight: 800;
}

.member-row__main { flex: 1; min-width: 0; }
.member-row__main strong { color: var(--color-text-primary); font-size: 0.78rem; }
.member-row__role { color: var(--color-text-muted); font-size: 0.66rem; }

.settings-list {
  display: grid;
  margin: 0;
}

.settings-list > div {
  display: grid;
  grid-template-columns: 6rem minmax(0, 1fr);
  gap: 0.8rem;
  padding: 0.7rem 0;
  border-bottom: 1px solid var(--color-fill);
}

.settings-list dt { color: var(--color-text-muted); font-size: 0.7rem; }
.settings-list dd { margin: 0; overflow-wrap: anywhere; color: var(--color-text-secondary); font-size: 0.76rem; }

.project-drawer__create {
  position: absolute;
  z-index: 2;
  inset: 0;
  display: flex;
  flex-direction: column;
  gap: 0.75rem;
  padding: 1.1rem;
  overflow-y: auto;
  background: var(--color-surface);
}

.panel-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.project-drawer__panel-close {
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 1rem;
}

.project-drawer__panel-close:hover { color: var(--color-accent); }

.panel-heading h3 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.95rem;
}

.create-slide-enter-active,
.create-slide-leave-active { transition: transform 200ms ease, opacity 200ms ease; }
.create-slide-enter-from,
.create-slide-leave-to { opacity: 0; transform: translateX(-1rem); }
</style>
