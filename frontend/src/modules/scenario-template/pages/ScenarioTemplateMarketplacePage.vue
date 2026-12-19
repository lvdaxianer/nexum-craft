<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { ElButton, ElEmpty, ElMessage, ElMessageBox, ElPagination, ElTabPane, ElTabs } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import ScenarioTemplateCard from '../components/ScenarioTemplateCard.vue'
import ScenarioTemplateFormDrawer from '../components/ScenarioTemplateFormDrawer.vue'
import ScenarioTemplateVersionHistoryDrawer from '../components/ScenarioTemplateVersionHistoryDrawer.vue'
import { useScenarioTemplateStore } from '../stores/scenario-template.store'
import type { ScenarioTemplateFormInput, ScenarioTemplateReviewStatus } from '../scenario-template.types'
import { notifyError } from '@/utils/notify'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const store = useScenarioTemplateStore()
const activeTab = shallowRef<'ALL' | ScenarioTemplateReviewStatus>('ALL')
const drawerOpen = shallowRef(false)
const drawerMode = shallowRef<'create' | 'edit'>('create')
const editId = shallowRef<string | null>(null)
const submitting = shallowRef(false)
const submitError = shallowRef('')
const versionDrawerOpen = shallowRef(false)
const versionTemplateId = shallowRef<string | null>(null)
const visibleTemplates = computed(() => activeTab.value === 'ALL'
  ? store.state.items
  : store.state.items.filter((template) => template.reviewStatus === activeTab.value))

onMounted(() => { void store.loadTemplates() })

function openCreate(): void {
  drawerMode.value = 'create'
  editId.value = null
  submitError.value = ''
  drawerOpen.value = true
  void store.loadFormOptions()
}

function openEdit(id: string): void {
  drawerMode.value = 'edit'
  editId.value = id
  submitError.value = ''
  drawerOpen.value = true
  void store.loadFormOptions()
}

function openVersionHistory(id: string): void {
  versionTemplateId.value = id
  versionDrawerOpen.value = true
}

function closeVersionHistory(): void {
  versionDrawerOpen.value = false
  versionTemplateId.value = null
}

function closeDrawer(): void {
  if (!submitting.value) drawerOpen.value = false
}

function changePage(page: number): void {
  void store.loadTemplates(page)
}

function refresh(): void {
  void store.loadTemplates()
}

async function submitTemplate(input: ScenarioTemplateFormInput): Promise<void> {
  submitting.value = true
  submitError.value = ''
  try {
    if (drawerMode.value === 'create') await store.createTemplate(input)
    else if (editId.value) await store.updateTemplate(editId.value, input)
    drawerOpen.value = false
    ElMessage.success(drawerMode.value === 'create' ? t('sc.draftCreated') : t('sc.draftSaved'))
  } catch (error) {
    submitError.value = error instanceof Error ? error.message : t('sc.saveFailed')
  } finally {
    submitting.value = false
  }
}

async function review(id: string, decision: 'APPROVE' | 'REJECT'): Promise<void> {
  try {
    await store.reviewTemplate(id, { decision })
    ElMessage.success(decision === 'APPROVE' ? t('sc.approvedToast') : t('sc.rejectedToast'))
  } catch (error) {
    notifyError(error instanceof Error ? error.message : '审核失败，请重试。')
  }
}

async function toggleEnabled(id: string): Promise<void> {
  const template = store.findTemplate(id)
  if (!template) return
  try {
    await store.setEnabled(id, !template.enabled)
    ElMessage.success(template.enabled ? '场景模板已停用。' : '场景模板已启用。')
  } catch (error) {
    notifyError(error instanceof Error ? error.message : '启停操作失败，请重试。')
  }
}

async function togglePublication(id: string): Promise<void> {
  const template = store.findTemplate(id)
  if (!template) return
  const published = template.publicationStatus !== 'PUBLIC'
  if (published) {
    try {
      await ElMessageBox.confirm('发布后会按当前草稿生成一个不可变版本，后续编辑不会修改已发布版本。', '确认发布场景模板？', {
        type: 'warning', confirmButtonText: '确认发布', cancelButtonText: '取消',
      })
    } catch {
      return
    }
  }
  try {
    await store.setPublication(id, published)
    ElMessage.success(published ? '场景模板已发布并生成版本。' : '场景模板已下线。')
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('sc.pubUpdateFailed'))
  }
}

async function removeTemplate(id: string): Promise<void> {
  const template = store.findTemplate(id)
  if (!template) return
  try {
    await ElMessageBox.confirm(t('sc.deleteConfirm', { name: template.name }), t('sc.deleteTitle'), {
      type: 'warning', confirmButtonText: t('pj.confirmDelete'), cancelButtonText: t('common.cancel'),
    })
    await store.removeTemplate(id)
    ElMessage.success(t('sc.deletedToast'))
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    notifyError(error instanceof Error ? error.message : t('sc.deleteFailed'))
  }
}
</script>

<template>
  <section class="resource-view" aria-labelledby="scenario-template-title">
    <div class="resource-view__heading">
      <div>
        <span class="resource-kicker">SCENARIO TEMPLATE MARKETPLACE</span>
        <h2 id="scenario-template-title">{{ t('sc.pageTitle') }}</h2>
        <p>{{ t('sc.pageDesc') }}</p>
      </div>
      <div class="resource-view__actions">
        <ElButton data-testid="scenario-template-refresh-button" :loading="store.state.loading" :disabled="store.state.loading" @click="refresh">{{ store.state.loading ? t('common.refreshing') : t('common.refresh') }}</ElButton>
        <ElButton type="primary" data-testid="scenario-template-create-button" @click="openCreate">{{ t('sc.createBtn') }}</ElButton>
      </div>
    </div>
    <ElTabs v-model="activeTab" class="scenario-template-tabs">
      <ElTabPane :label="t('session.all')" name="ALL" />
      <ElTabPane :label="t('mk.reviewPending')" name="PENDING" />
      <ElTabPane :label="t('mk.reviewApproved')" name="APPROVED" />
      <ElTabPane :label="t('mk.reviewRejected')" name="REJECTED" />
    </ElTabs>
    <div class="resource-view__list" :aria-busy="store.state.loading">
      <p v-if="store.state.error" class="state-error" role="alert">{{ store.state.error }} <ElButton text @click="refresh">{{ t('common.retry') }}</ElButton></p>
      <ListSkeleton v-else-if="store.state.loading && store.state.items.length === 0" variant="card" />
      <template v-else>
        <div v-if="store.state.loading" class="list-refreshing" role="status" data-testid="scenario-template-list-refreshing">{{ t('sc.listUpdating') }}</div>
        <ElEmpty v-if="visibleTemplates.length === 0" :description="t('sc.empty')" />
        <div v-else class="resource-grid" data-testid="scenario-template-list">
          <ScenarioTemplateCard
            v-for="template in visibleTemplates"
            :key="template.id"
            :template-id="template.id"
            :pending="Boolean(store.pendingActions[template.id])"
            @edit="openEdit"
            @review="review"
            @toggle-enabled="toggleEnabled"
            @toggle-publication="togglePublication"
            @delete="removeTemplate"
            @version-history="openVersionHistory"
          />
        </div>
        <ElPagination
          v-if="store.state.total > store.state.pageSize"
          :current-page="store.state.page"
          :page-size="store.state.pageSize"
          :total="store.state.total"
          background
          layout="prev, pager, next, total"
          @current-change="changePage"
        />
      </template>
    </div>
    <ScenarioTemplateFormDrawer :open="drawerOpen" :mode="drawerMode" :template-id="editId" :submitting="submitting" :error="submitError" @close="closeDrawer" @submit="submitTemplate" />
    <ScenarioTemplateVersionHistoryDrawer :open="versionDrawerOpen" :template-id="versionTemplateId" @close="closeVersionHistory" />
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; }
.resource-view__actions { display: flex; align-items: center; gap: .5rem; flex-shrink: 0; }
.resource-view__list { display: grid; gap: .65rem; }
.list-refreshing { display: flex; align-items: center; padding: .35rem .1rem; color: var(--color-text-secondary); font-size: .74rem; }
.resource-kicker { color: var(--color-accent); font-size: .65rem; font-weight: 800; letter-spacing: .12em; }
.resource-view__heading h2 { margin: .45rem 0; color: var(--color-text-primary); }
.resource-view__heading p { margin: 0; color: var(--color-text-secondary); font-size: .8rem; }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(17rem, 1fr)); gap: 1rem; }
.state-error { margin: 0; color: var(--color-danger); font-size: .78rem; }
@media (max-width: 48rem) { .resource-view__heading { flex-direction: column; } .resource-view__actions { width: 100%; } .resource-view__actions :deep(.el-button) { flex: 1; } }
</style>
