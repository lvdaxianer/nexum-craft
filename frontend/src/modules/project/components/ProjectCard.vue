<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { projectScenarioLabels, projectTypeLabels, useProjectStore } from '../stores/project.store'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import { ElButton, ElDropdown, ElDropdownItem, ElDropdownMenu, ElTooltip } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  projectId: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ openDrawer: [projectId: string, tab: 'workspaces' | 'members' | 'settings'] }>()

const router = useRouter()
const store = useProjectStore()
const workspaceStore = useWorkspaceStore()
const project = computed(() => store.getProjectById(props.projectId))
const lifecycleSubmitting = shallowRef(false)
const actionError = shallowRef('')
const projectWorkspaces = computed(() =>
  workspaceStore.workspaceState.filter((workspace) => workspace.projectId === props.projectId && !workspace.archived))

/** 主点击：有工作区进入最近更新的一个；没有则打开抽屉的工作区页签。 */
async function handleLifecycleAction(): Promise<void> {
  if (lifecycleSubmitting.value || !project.value) return
  lifecycleSubmitting.value = true
  actionError.value = ''
  try {
    if (project.value.archived) await store.restoreProject(project.value.id)
    else await store.archiveProject(project.value.id)
  } catch (error) {
    actionError.value = error instanceof Error ? error.message : t('pj.actionFailed')
  } finally {
    lifecycleSubmitting.value = false
  }
}

function handleMenuCommand(command: string): void {
  if (command === 'archive') {
    void handleLifecycleAction()
    return
  }
  emit('openDrawer', props.projectId, command as 'workspaces' | 'members' | 'settings')
}

function openProject(): void {
  if (project.value?.archived) {
    emit('openDrawer', props.projectId, 'settings')
    return
  }
  const target = projectWorkspaces.value[0]
  if (target) {
    void router.push(`/workspaces/${target.id}/session`)
  } else {
    emit('openDrawer', props.projectId, 'workspaces')
  }
}
</script>

<template>
  <article v-if="project" class="project-card" :class="{ 'project-card--archived': project.archived }" :data-project-id="project.id">
    <div class="project-card__topline">
      <span class="project-card__accent" :style="{ background: project.accent }" aria-hidden="true"></span>
      <span class="project-card__type">{{ projectScenarioLabels[project.scenario] }} · {{ projectTypeLabels[project.type] }}</span>
      <span v-if="project.archived" class="project-card__archived">{{ t('pj.archived') }}</span>
      <ElDropdown trigger="click" @command="handleMenuCommand">
        <span class="project-card__more-wrap">
          <ElTooltip :content="t('pj.moreTooltip')" placement="top" :show-after="150">
            <button class="project-card__more" type="button" :aria-label="t('pj.moreAria', { name: project.name })" :data-testid="`project-menu-${project.id}`">•••</button>
          </ElTooltip>
        </span>
        <template #dropdown>
          <ElDropdownMenu>
            <ElDropdownItem command="workspaces">{{ t('pj.menuWorkspaces') }}</ElDropdownItem>
            <ElDropdownItem command="members">{{ t('pj.menuMembers') }}</ElDropdownItem>
            <ElDropdownItem command="settings">{{ t('pj.menuSettings') }}</ElDropdownItem>
            <ElDropdownItem divided :command="'archive'">{{ project.archived ? t('pj.menuRestore') : t('pj.menuArchive') }}</ElDropdownItem>
          </ElDropdownMenu>
        </template>
      </ElDropdown>
    </div>
    <button class="project-card__body" type="button" :data-testid="`project-open-${project.id}`" @click="openProject">
      <h2>{{ project.name }}</h2>
      <p>{{ project.description }}</p>
      <div class="project-card__meta">
        <span>{{ t('ws.wsCount', { count: projectWorkspaces.length }) }}</span>
        <span>{{ t('pj.memberCount', { count: project.memberCount }) }}</span>
        <span>{{ project.updatedAt }}</span>
      </div>
    </button>
    <p v-if="actionError" class="project-card__error" role="alert">{{ actionError }}</p>
    <div class="project-card__footer">
      <button v-if="project.archived" class="project-card__link" type="button" :disabled="lifecycleSubmitting" :data-testid="`project-restore-${project.id}`" @click="handleLifecycleAction">{{ lifecycleSubmitting ? t('pj.restoring') : t('pj.restore') }}</button>
      <button v-else class="project-card__link" type="button" @click="openProject">
        {{ projectWorkspaces.length ? t('pj.enterWs') : t('pj.newWs') }} <span aria-hidden="true">↗</span>
      </button>
      <button class="project-card__drawer" type="button" @click="emit('openDrawer', project.id, 'workspaces')">{{ t('pj.wsManage') }}</button>
      <RouterLink class="project-card__materials" :to="`/projects/${project.id}/materials`" :data-testid="`project-materials-${project.id}`">{{ t('pj.materials') }}</RouterLink>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.project-card {
  display: grid;
  min-width: 0;
  padding: 1.1rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  transition: transform 160ms ease, border-color 160ms ease, box-shadow 160ms ease;
}

.project-card:hover {
  transform: translateY(-2px);
  border-color: var(--color-accent-line);
  box-shadow: var(--shadow-panel);
}

.project-card__topline,
.project-card__meta {
  display: flex;
  align-items: center;
}

.project-card__topline { gap: 0.5rem; }

.project-card__accent {
  width: 0.55rem;
  height: 0.55rem;
  border-radius: 50%;
}

.project-card--archived { opacity: 0.72; }

.project-card__archived {
  padding: 0.1rem 0.45rem;
  border-radius: var(--radius-pill);
  background: var(--color-fill);
  color: var(--color-text-muted);
  font-size: 0.6rem;
  font-weight: 700;
}

.project-card__type,
.project-card__meta {
  color: var(--color-text-muted);
  font-size: 0.68rem;
}

.project-card__topline :deep(.el-dropdown) {
  margin-left: auto;
}

.project-card__more-wrap { display: inline-flex; }

.project-card__more {
  padding: 0.15rem 0.4rem;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  letter-spacing: 0.12em;
}

.project-card__more:hover {
  border-color: var(--color-border);
  background: var(--color-fill-subtle);
  color: var(--color-text-primary);
}

.project-card__body {
  display: grid;
  padding: 0;
  border: 0;
  background: transparent;
  cursor: pointer;
  text-align: left;
}

.project-card__body h2 {
  margin: 1.6rem 0 0;
  color: var(--color-text-primary);
  font-size: 1.15rem;
  letter-spacing: -0.04em;
}

.project-card__body p {
  min-height: 2.7rem;
  margin: 0.6rem 0 1rem;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.6;
}

.project-card__meta {
  flex-wrap: wrap;
  gap: 0.55rem;
}

.project-card__meta span + span::before {
  margin-right: 0.55rem;
  content: '·';
}

.project-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 0.6rem;
  margin-top: 1.25rem;
  padding-top: 0.85rem;
  border-top: 1px solid var(--color-border);
}

.project-card__error {
  margin: 0.7rem 0 0;
  color: var(--color-danger);
  font-size: 0.7rem;
}

.project-card__link,
.project-card__drawer {
  border: 0;
  background: transparent;
  cursor: pointer;
  font-size: 0.76rem;
  font-weight: 800;
}

.project-card__link { color: var(--color-accent); }
.project-card__drawer { color: var(--color-text-muted); }
.project-card__drawer:hover { color: var(--color-accent); }
.project-card__materials { color: var(--color-accent); font-size: 0.76rem; font-weight: 800; text-decoration: none; }
.project-card__materials:hover { text-decoration: underline; }
</style>
