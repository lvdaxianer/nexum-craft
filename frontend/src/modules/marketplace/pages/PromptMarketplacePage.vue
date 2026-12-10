<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { ElButton, ElEmpty, ElMessage, ElTabPane, ElTabs } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import PromptEditDrawer from '../components/PromptEditDrawer.vue'
import PromptResourceCard from '../components/PromptResourceCard.vue'
import { usePromptStore } from '../stores/prompt.store'
import type { PromptFormInput, PromptReviewStatus } from '../prompt.types'

const store = usePromptStore()
const activeTab = shallowRef<'ALL' | PromptReviewStatus>('ALL')
const drawerOpen = shallowRef(false)
const drawerMode = shallowRef<'create' | 'edit'>('create')
const editId = shallowRef<string | null>(null)
const submitting = shallowRef(false)
const submitError = shallowRef('')
const target = computed(() => editId.value ? store.findPrompt(editId.value) ?? null : null)
const visiblePrompts = computed(() => activeTab.value === 'ALL' ? store.state.items : store.state.items.filter((prompt) => prompt.reviewStatus === activeTab.value))

onMounted(() => { void store.loadPrompts() })

function openCreate(): void { drawerMode.value = 'create'; editId.value = null; submitError.value = ''; drawerOpen.value = true }
function openEdit(id: string): void { drawerMode.value = 'edit'; editId.value = id; submitError.value = ''; drawerOpen.value = true }
function closeDrawer(): void { if (!submitting.value) drawerOpen.value = false }

async function submitPrompt(input: PromptFormInput): Promise<void> {
  submitting.value = true; submitError.value = ''
  try {
    if (drawerMode.value === 'create') await store.createPrompt(input)
    else if (editId.value) await store.updatePrompt(editId.value, input)
    drawerOpen.value = false
    ElMessage.success(drawerMode.value === 'create' ? 'Prompt 已创建。' : 'Prompt 已保存。')
  } catch (error) { submitError.value = error instanceof Error ? error.message : 'Prompt 保存失败，请重试。' } finally { submitting.value = false }
}

async function review(id: string, decision: 'APPROVE' | 'REJECT'): Promise<void> {
  const prompt = store.findPrompt(id); if (!prompt) return
  try { await store.reviewPrompt(id, { decision, lockVersion: prompt.lockVersion }); ElMessage.success(decision === 'APPROVE' ? 'Prompt 已通过审核。' : 'Prompt 已驳回。') }
  catch (error) { ElMessage.error(error instanceof Error ? error.message : 'Prompt 审核失败，请重试。') }
}
async function toggleEnabled(id: string): Promise<void> { const prompt = store.findPrompt(id); if (!prompt) return; try { await store.setPromptEnabled(id, { published: prompt.enabled, lockVersion: prompt.lockVersion }); ElMessage.success(prompt.enabled ? 'Prompt 已停用。' : 'Prompt 已启用。') } catch (error) { ElMessage.error(error instanceof Error ? error.message : 'Prompt 状态更新失败，请重试。') } }
async function togglePublication(id: string): Promise<void> { const prompt = store.findPrompt(id); if (!prompt) return; const published = prompt.publicationStatus !== 'PUBLIC'; try { await store.setPromptPublication(id, { published, lockVersion: prompt.lockVersion }); ElMessage.success(published ? 'Prompt 已发布。' : 'Prompt 已下线。') } catch (error) { ElMessage.error(error instanceof Error ? error.message : 'Prompt 发布状态更新失败，请重试。') } }
</script>

<template>
  <section class="resource-view">
    <div class="resource-view__heading">
      <div><span class="resource-kicker">PROMPT MARKETPLACE</span><h2>Prompt 资源</h2><p>Prompt 先经过审核，再由管理员启用或发布到资源广场。</p></div>
      <ElButton type="primary" data-testid="prompt-create-button" @click="openCreate">新建 Prompt</ElButton>
    </div>
    <ElTabs v-model="activeTab" class="prompt-tabs">
      <ElTabPane label="全部" name="ALL" />
      <ElTabPane label="待审核" name="PENDING" />
      <ElTabPane label="已审核" name="APPROVED" />
      <ElTabPane label="已驳回" name="REJECTED" />
    </ElTabs>
    <p v-if="store.state.error" class="state-error" role="alert">{{ store.state.error }} <ElButton text @click="store.loadPrompts()">重试</ElButton></p>
    <ListSkeleton v-else-if="store.state.loading && store.state.items.length === 0" variant="card" />
    <ElEmpty v-else-if="visiblePrompts.length === 0" description="暂无 Prompt" />
    <div v-else class="resource-grid"><PromptResourceCard v-for="prompt in visiblePrompts" :key="prompt.id" :prompt="prompt" :pending="Boolean(store.pendingActions[prompt.id])" @edit="openEdit" @review="review" @toggle-enabled="toggleEnabled" @toggle-publication="togglePublication" /></div>
    <PromptEditDrawer :open="drawerOpen" :mode="drawerMode" :prompt="target" :submitting="submitting" :error="submitError" @close="closeDrawer" @submit="submitPrompt" />
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; }
.resource-kicker { color: var(--color-accent); font-size: .65rem; font-weight: 800; letter-spacing: .12em; }
.resource-view__heading h2 { margin: .45rem 0; color: var(--color-text-primary); }
.resource-view__heading p { margin: 0; color: var(--color-text-secondary); font-size: .8rem; }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(17rem, 1fr)); gap: 1rem; }
.state-error { margin: 0; color: var(--color-danger); font-size: .78rem; }
</style>
