<script setup lang="ts">
import { computed, onMounted, reactive, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElInput, ElOption, ElSelect } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { useWorkspaceStore } from '../stores/workspace.store'

const route = useRoute()
const router = useRouter()
const projectStore = useProjectStore()
const workspaceStore = useWorkspaceStore()
const { projectState } = storeToRefs(projectStore)
const selectedProjectId = shallowRef(String(route.query.project || projectState.value[0]?.id || ''))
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
      branch: project.type === 'git' ? form.branch.trim() || `workspace/${form.name.trim().toLowerCase().replaceAll(' ', '-')}` : '无 Git 分支',
      path: `/data/nexum/projects/${project.id.replace('project-', '')}/workspaces/${form.name.trim().toLowerCase().replaceAll(' ', '-')}`,
      tags: form.tags.split(',').map((tag) => tag.trim()).filter(Boolean),
    })
    await router.push(`/workspaces/${workspace.id}`)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '工作区创建失败，请重试。'
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <div class="workspace-create-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">WORKSPACES / NEW ISOLATION</p>
        <h1>新建工作区</h1>
        <p>为项目创建独立路径，代码、资源和 Agent 运行范围互不干扰。</p>
      </div>
      <RouterLink class="page-heading__back" to="/workspaces">返回工作区列表</RouterLink>
    </section>

    <ListSkeleton v-if="isLoadingProjects" variant="card" :count="2" />
    <ListEmpty v-else-if="hasNoProjects" title="还没有可选择的项目" description="工作区必须归属于项目，请先创建一个项目，再为它添加独立的工作区。">
      <RouterLink to="/projects/new">新建项目 <span aria-hidden="true">＋</span></RouterLink>
    </ListEmpty>
    <form v-else class="create-layout" @submit.prevent="submit">
      <section class="surface-panel">
        <p class="surface-panel__eyebrow">PROJECT BOUNDARY</p>
        <h2>所属项目</h2>
        <label class="field"><span>选择项目</span><ElSelect v-model="selectedProjectId"><ElOption v-for="project in projectState" :key="project.id" :value="project.id" :label="project.name" /></ElSelect></label>
        <p class="field-hint">项目类型：{{ selectedProject?.type === 'git' ? 'Git 仓库' : selectedProject?.type === 'folder' ? '普通文件夹' : '空白探索' }}</p>
      </section>
      <section class="surface-panel">
        <p class="surface-panel__eyebrow">WORKSPACE DETAILS</p>
        <h2>隔离设置</h2>
        <div class="form-fields">
          <label class="field"><span>工作区名称</span><ElInput v-model="form.name" required placeholder="例如：支付流程验证" /></label>
          <label v-if="selectedProject?.type === 'git'" class="field"><span>Git 分支</span><ElInput v-model="form.branch" placeholder="例如：feat/payment-flow" /></label>
          <label class="field"><span>工作区标签</span><ElInput v-model="form.tags" placeholder="多个标签用逗号分隔，例如：探索, 前端" /></label>
          <div class="path-preview"><span>物理隔离路径</span><code>/data/nexum/projects/{{ selectedProject?.id?.replace('project-', '') || 'project' }}/workspaces/{{ form.name.trim().toLowerCase().replaceAll(' ', '-') || 'workspace' }}</code></div>
        </div>
        <div class="form-actions"><RouterLink class="form-actions__cancel" to="/workspaces">取消</RouterLink><ElButton class="form-actions__submit" type="primary" native-type="submit" :loading="isSubmitting" :disabled="isSubmitting">{{ isSubmitting ? '正在创建…' : '创建工作区' }}</ElButton></div>
        <p v-if="errorMessage" class="form-error" role="alert">{{ errorMessage }} 当前输入已保留，请重试。</p>
      </section>
    </form>
  </div>
</template>

<style lang="scss" scoped>
.workspace-create-page { display: grid; gap: 1.25rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow, .surface-panel__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.55rem, 3.5vw, 2.1rem); letter-spacing: -0.07em; }
.page-heading p:last-child { margin: 0.7rem 0 0; color: var(--color-text-secondary); }
.page-heading__back, .form-actions__cancel { color: var(--color-text-secondary); font-size: 0.78rem; text-decoration: none; }
.create-layout { display: grid; grid-template-columns: minmax(17rem, 0.8fr) minmax(0, 1.2fr); gap: 1rem; }
.surface-panel { min-width: 0; padding: clamp(0.85rem, 2vw, 1.1rem); border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.surface-panel h2 { margin: 0 0 1rem; color: var(--color-text-primary); font-size: 1rem; }
.form-fields { display: grid; gap: 0.7rem; }
.field { display: grid; gap: 0.4rem; color: var(--color-text-secondary); font-size: 0.78rem; font-weight: 700; }
.field :deep(.el-input__wrapper), .field :deep(.el-select__wrapper) { min-height: 2.7rem; background: var(--color-surface-inset); }
.field-hint, .path-preview { margin: 0; padding: 0.8rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-md); color: var(--color-text-muted); font-size: 0.76rem; line-height: 1.6; }
.path-preview { display: grid; gap: 0.35rem; }
.path-preview code { overflow-wrap: anywhere; color: var(--color-text-secondary); font-size: 0.7rem; }
.form-actions { display: flex; align-items: center; justify-content: flex-end; gap: 1rem; margin-top: 1.25rem; }
.form-actions__submit { min-height: 2.55rem; padding: 0 0.9rem; border: 0; border-radius: var(--radius-md); background: var(--color-accent); color: var(--color-on-accent); font-weight: 800; }
.form-actions__submit:hover:not(:disabled) { background: var(--color-accent-strong); color: var(--color-on-accent); }
.form-actions__submit:disabled { cursor: wait; opacity: 0.6; }
.form-error { margin: 0.85rem 0 0; color: var(--color-danger); font-size: 0.74rem; line-height: 1.5; }
@media (max-width: 56rem) { .create-layout { grid-template-columns: 1fr; } }
@media (max-width: 40rem) { .page-heading { align-items: stretch; flex-direction: column; } .page-heading__back { align-self: flex-start; } }
</style>
