<script setup lang="ts">
import { computed, onMounted, reactive, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElInput, ElOption, ElSelect } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { useWorkspaceStore } from '../stores/workspace.store'
import type { WorkspaceRecord } from '../stores/workspace.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  presetProjectId?: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ created: [workspace: WorkspaceRecord]; cancel: [] }>()

const projectStore = useProjectStore()
const workspaceStore = useWorkspaceStore()
const { projectState } = storeToRefs(projectStore)
const selectedProjectId = shallowRef(props.presetProjectId || projectState.value[0]?.id || '')
const isSubmitting = shallowRef(false)
const errorMessage = shallowRef('')
const form = reactive({ name: '', branch: '', tags: '' })
const selectedProject = computed(() => projectStore.getProjectById(selectedProjectId.value))
const isLoadingProjects = computed(() => projectStore.isRefreshing && !projectState.value.length)
const hasNoProjects = computed(() => !projectStore.isRefreshing && projectState.value.length === 0)

onMounted(() => { void projectStore.loadProjects() })
watch(projectState, (projects) => {
  if (!selectedProjectId.value && projects.length) selectedProjectId.value = projects[0].id
})
watch(() => props.presetProjectId, (id) => { if (id) selectedProjectId.value = id })

async function submit() {
  if (!form.name.trim() || !selectedProject.value) return
  isSubmitting.value = true
  errorMessage.value = ''
  try {
    const project = selectedProject.value
    const workspace = await workspaceStore.createWorkspace({
      name: form.name.trim(),
      projectId: project.id,
      projectName: project.name,
      type: project.type,
      branch: project.type === 'git' ? form.branch.trim() || `workspace/${form.name.trim().toLowerCase().replaceAll(' ', '-')}` : t('ws.noGitBranch'),
      path: `/data/nexum/projects/${project.id.replace('project-', '')}/workspaces/${form.name.trim().toLowerCase().replaceAll(' ', '-')}`,
      tags: form.tags.split(',').map((tag) => tag.trim()).filter(Boolean),
    })
    emit('created', workspace)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : t('ws.createFailed')
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <ListSkeleton v-if="isLoadingProjects" variant="card" :count="2" />
  <ListEmpty v-else-if="hasNoProjects" :title="t('ws.noProjectsTitle')" :description="t('ws.noProjectsDesc')">
    <RouterLink to="/projects/new">{{ t('ws.newProject') }} <span aria-hidden="true">＋</span></RouterLink>
  </ListEmpty>
  <form v-else class="workspace-create-form" data-testid="workspace-create-form" @submit.prevent="submit">
    <section class="surface-panel">
      <p class="surface-panel__eyebrow">PROJECT BOUNDARY</p>
      <h2>{{ t('ws.ownerProject') }}</h2>
      <label class="field"><span>{{ t('ws.selectProject') }}</span><ElSelect v-model="selectedProjectId" :disabled="Boolean(presetProjectId)"><ElOption v-for="project in projectState" :key="project.id" :value="project.id" :label="project.name" /></ElSelect></label>
      <p class="field-hint">{{ t('ws.projectType', { type: selectedProject?.type === 'git' ? t('ws.projectTypeGit') : selectedProject?.type === 'folder' ? t('ws.projectTypeFolder') : t('ws.projectTypeBlank') }) }}</p>
    </section>
    <section class="surface-panel">
      <p class="surface-panel__eyebrow">WORKSPACE DETAILS</p>
      <h2>{{ t('ws.isolationSettings') }}</h2>
      <div class="form-fields">
        <label class="field"><span>{{ t('ws.nameLabel') }}</span><ElInput v-model="form.name" required :placeholder="t('ws.namePlaceholder')" /></label>
        <label v-if="selectedProject?.type === 'git'" class="field"><span>{{ t('ws.branchLabel') }}</span><ElInput v-model="form.branch" :placeholder="t('ws.branchPlaceholder')" /></label>
        <label class="field"><span>{{ t('ws.tagsLabel') }}</span><ElInput v-model="form.tags" :placeholder="t('ws.tagsPlaceholder')" /></label>
        <div class="path-preview"><span>{{ t('ws.pathPreview') }}</span><code>/data/nexum/projects/{{ selectedProject?.id?.replace('project-', '') || 'project' }}/workspaces/{{ form.name.trim().toLowerCase().replaceAll(' ', '-') || 'workspace' }}</code></div>
      </div>
      <div class="form-actions">
        <button class="form-actions__cancel" type="button" @click="emit('cancel')">{{ t('common.cancel') }}</button>
        <ElButton class="form-actions__submit" type="primary" native-type="submit" :loading="isSubmitting" :disabled="isSubmitting">{{ isSubmitting ? t('common.creating') : t('ws.createSubmit') }}</ElButton>
      </div>
      <p v-if="errorMessage" class="form-error" role="alert">{{ errorMessage }}{{ t('ws.createRetryHint') }}</p>
    </section>
  </form>
</template>

<style lang="scss" scoped>
.workspace-create-form { display: grid; gap: 1rem; }
.surface-panel { min-width: 0; padding: clamp(0.85rem, 2vw, 1.1rem); border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.surface-panel__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.surface-panel h2 { margin: 0 0 1rem; color: var(--color-text-primary); font-size: 1rem; }
.form-fields { display: grid; gap: 0.7rem; }
.field { display: grid; gap: 0.4rem; color: var(--color-text-secondary); font-size: 0.78rem; font-weight: 700; }
.field :deep(.el-input__wrapper), .field :deep(.el-select__wrapper) { min-height: 2.7rem; background: var(--color-surface-inset); }
.field-hint, .path-preview { margin: 0; padding: 0.8rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-md); color: var(--color-text-muted); font-size: 0.76rem; line-height: 1.6; }
.path-preview { display: grid; gap: 0.35rem; }
.path-preview code { overflow-wrap: anywhere; color: var(--color-text-secondary); font-size: 0.7rem; }
.form-actions { display: flex; align-items: center; justify-content: flex-end; gap: 1rem; margin-top: 1.25rem; }
.form-actions__cancel { border: 0; background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.78rem; }
.form-actions__submit { min-height: 2.55rem; padding: 0 0.9rem; border: 0; border-radius: var(--radius-md); background: var(--color-accent); color: var(--color-on-accent); font-weight: 800; }
.form-actions__submit:hover:not(:disabled) { background: var(--color-accent-strong); color: var(--color-on-accent); }
.form-actions__submit:disabled { cursor: wait; opacity: 0.6; }
.form-error { margin: 0.85rem 0 0; color: var(--color-danger); font-size: 0.74rem; line-height: 1.5; }
</style>
