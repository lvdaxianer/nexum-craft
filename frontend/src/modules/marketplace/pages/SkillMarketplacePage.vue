<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDialog, ElDrawer, ElEmpty, ElInput, ElLink, ElMessage, ElMessageBox, ElTable, ElTableColumn, ElTabPane, ElTabs, ElTag } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import SkillResourceCard from '../components/SkillResourceCard.vue'
import SkillUploadDialog from '../components/SkillUploadDialog.vue'
import { useMarketplaceStore } from '../stores/marketplace.store'
import { getSkillVersionContentUrl } from '../api'
import type { SkillReviewDecision, SkillReviewTab, SkillUploadInput } from '../skill.types'

const store = useMarketplaceStore()
const { skillTabs } = storeToRefs(store)
const activeTab = shallowRef<SkillReviewTab>('REVIEWED')
const uploadOpen = shallowRef(false)
const uploadError = shallowRef('')
const uploadSubmitting = shallowRef(false)
const reviewOpen = shallowRef(false)
const reviewSkillId = shallowRef<string | null>(null)
const reviewDecision = shallowRef<SkillReviewDecision>('APPROVE')
const reviewComment = shallowRef('')
const reviewSubmitting = shallowRef(false)
const versionDrawerOpen = shallowRef(false)
const versionSkillId = shallowRef<string | null>(null)
const versionSwitching = shallowRef(false)

const activeState = computed(() => activeTab.value === 'PENDING' ? skillTabs.value.pending : skillTabs.value.reviewed)
const reviewedSkillIds = computed(() => skillTabs.value.reviewed.items.map((skill) => skill.id))
const pendingSkillIds = computed(() => skillTabs.value.pending.items.map((skill) => skill.id))
const reviewTarget = computed(() => reviewSkillId.value ? store.findSkill(reviewSkillId.value) : undefined)
const versionTarget = computed(() => versionSkillId.value ? store.findSkill(versionSkillId.value) : undefined)
const versionState = computed(() => versionSkillId.value ? store.skillVersions[versionSkillId.value] : undefined)

onMounted(() => { void store.loadSkills(activeTab.value) })
watch(activeTab, (tab) => { if (activeState.value.items.length === 0 && !activeState.value.loading) void store.loadSkills(tab) })

function showError(error: unknown, fallback: string): void {
  ElMessage.error(error instanceof Error ? error.message : fallback)
}

async function uploadSkill(input: SkillUploadInput): Promise<void> {
  uploadSubmitting.value = true
  uploadError.value = ''
  try {
    await store.uploadSkill(input)
    uploadOpen.value = false
    activeTab.value = 'PENDING'
    ElMessage.success('Skill 已上传，等待审核。')
  } catch (error) {
    uploadError.value = error instanceof Error ? error.message : 'Skill 上传失败，请重试。'
  } finally {
    uploadSubmitting.value = false
  }
}

function openReview(id: string, decision: SkillReviewDecision): void {
  reviewSkillId.value = id
  reviewDecision.value = decision
  reviewComment.value = ''
  reviewOpen.value = true
}

function closeReview(force = false): void {
  if (reviewSubmitting.value && !force) return
  reviewOpen.value = false
  reviewSkillId.value = null
}

async function submitReview(): Promise<void> {
  const target = reviewTarget.value
  if (!target) return
  reviewSubmitting.value = true
  try {
    const input = {
      decision: reviewDecision.value,
      comment: reviewComment.value.trim() || undefined,
      version: target.lockVersion,
    }
    if (target.current) await store.reviewSkill(target.id, input)
    else await store.reviewSkillVersion(target.id, target.version, input)
    closeReview(true)
    if (reviewDecision.value === 'APPROVE') activeTab.value = 'REVIEWED'
    ElMessage.success(reviewDecision.value === 'APPROVE' ? 'Skill 审核已通过。' : 'Skill 已驳回。')
  } catch (error) {
    showError(error, 'Skill 审核失败，请重试。')
  } finally {
    reviewSubmitting.value = false
  }
}

async function toggleEnabled(id: string): Promise<void> {
  const target = store.findSkill(id)
  if (!target) return
  const enabled = !target.enabled
  if (!enabled) {
    try {
      await ElMessageBox.confirm('停用后，Skill 不会再提供给新的使用方。', '确认停用 Skill？', { type: 'warning', confirmButtonText: '确认停用', cancelButtonText: '取消' })
    } catch { return }
  }
  try {
    await store.setSkillEnabled(id, { enabled, version: target.resourceLockVersion ?? target.lockVersion })
    ElMessage.success(enabled ? 'Skill 已启用。' : 'Skill 已停用。')
  } catch (error) {
    showError(error, 'Skill 状态更新失败，请重试。')
  }
}

async function togglePublication(id: string): Promise<void> {
  const target = store.findSkill(id)
  if (!target) return
  const published = target.publicationStatus !== 'PUBLIC'
  if (published) {
    try {
      await ElMessageBox.confirm('发布后，已审核通过且启用的 Skill 会进入公共目录。', '确认发布 Skill？', { confirmButtonText: '确认发布', cancelButtonText: '取消' })
    } catch { return }
  }
  try {
    await store.setSkillPublication(id, { published, version: target.resourceLockVersion ?? target.lockVersion })
    ElMessage.success(published ? 'Skill 已发布。' : 'Skill 已下线。')
  } catch (error) {
    showError(error, 'Skill 发布状态更新失败，请重试。')
  }
}

async function deleteSkill(id: string): Promise<void> {
  const target = store.findSkill(id)
  if (!target) return
  try {
    await ElMessageBox.confirm(`删除“${target.name}”？删除后需要重新上传才能恢复。`, '确认删除 Skill？', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' })
    await store.removeSkill(id)
    ElMessage.success('Skill 已删除。')
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    showError(error, 'Skill 删除失败，请重试。')
  }
}

async function openVersionHistory(id: string): Promise<void> {
  versionSkillId.value = id
  versionDrawerOpen.value = true
  await store.loadSkillVersions(id)
}

function closeVersionHistory(): void {
  if (!versionSwitching.value) {
    versionDrawerOpen.value = false
    versionSkillId.value = null
  }
}

async function switchCurrentVersion(version: number): Promise<void> {
  const target = versionTarget.value
  const record = versionState.value?.items.find((item) => item.version === version)
  if (!target || !record || record.current || record.reviewStatus !== 'APPROVED') return
  try {
    await ElMessageBox.confirm(`将 v${version} 设置为“${target.name}”的当前版本？`, '确认切换当前版本？', { type: 'warning', confirmButtonText: '确认切换', cancelButtonText: '取消' })
  } catch { return }
  versionSwitching.value = true
  try {
    await store.setSkillCurrentVersion(target.id, version, target.resourceLockVersion ?? target.lockVersion)
    ElMessage.success(`已切换到 v${version}，旧版本仍保持不变。`)
  } catch (error) {
    showError(error, '当前版本切换失败，请重试。')
  } finally {
    versionSwitching.value = false
  }
}
</script>

<template>
  <section class="resource-view">
    <div class="resource-view__heading">
      <div>
        <span class="resource-kicker">SKILL MARKETPLACE</span>
        <h2>Skill 资源</h2>
        <p>上传 Skill 后先进入待审核，审核通过后才能启用或发布。</p>
      </div>
      <ElButton type="primary" data-testid="skill-upload-button" @click="uploadOpen = true">上传 Skill</ElButton>
    </div>

    <ElTabs v-model="activeTab" class="skill-tabs">
      <ElTabPane label="已审核" name="REVIEWED">
        <div class="tab-toolbar">
          <span>已审核资源：{{ skillTabs.reviewed.total }}</span>
          <ElButton text :loading="skillTabs.reviewed.loading" @click="store.loadSkills('REVIEWED')">刷新</ElButton>
        </div>
        <p v-if="skillTabs.reviewed.error" class="state-error" role="alert">{{ skillTabs.reviewed.error }} <ElButton text @click="store.loadSkills('REVIEWED')">重试</ElButton></p>
        <ListSkeleton v-else-if="skillTabs.reviewed.loading && skillTabs.reviewed.items.length === 0" variant="card" />
        <ElEmpty v-else-if="skillTabs.reviewed.items.length === 0" description="暂无已审核 Skill" />
        <div v-else class="resource-grid"><SkillResourceCard v-for="id in reviewedSkillIds" :key="id" :skill-id="id" :pending-tab="false" @version-history="openVersionHistory" @toggle-enabled="toggleEnabled" @toggle-publication="togglePublication" @delete="deleteSkill" /></div>
      </ElTabPane>
      <ElTabPane label="待审核" name="PENDING">
        <div class="tab-toolbar">
          <span>待审核资源：{{ skillTabs.pending.total }}</span>
          <ElButton text :loading="skillTabs.pending.loading" @click="store.loadSkills('PENDING')">刷新</ElButton>
        </div>
        <p v-if="skillTabs.pending.error" class="state-error" role="alert">{{ skillTabs.pending.error }} <ElButton text @click="store.loadSkills('PENDING')">重试</ElButton></p>
        <ListSkeleton v-else-if="skillTabs.pending.loading && skillTabs.pending.items.length === 0" variant="card" />
        <ElEmpty v-else-if="skillTabs.pending.items.length === 0" description="暂无待审核 Skill" />
        <div v-else class="resource-grid"><SkillResourceCard v-for="id in pendingSkillIds" :key="id" :skill-id="id" :pending-tab="true" @version-history="openVersionHistory" @review="openReview" @delete="deleteSkill" /></div>
      </ElTabPane>
    </ElTabs>

    <SkillUploadDialog :open="uploadOpen" :submitting="uploadSubmitting" :error="uploadError" @close="uploadOpen = false" @submit="uploadSkill" />

    <ElDialog
      data-testid="skill-review-dialog"
      :model-value="reviewOpen"
      class="skill-review-dialog"
      :show-close="false"
      :teleported="false"
      destroy-on-close
      :close-on-click-modal="false"
      :close-on-press-escape="!reviewSubmitting"
      @close="closeReview()"
    >
      <template #header>
        <div class="skill-review-dialog__heading">
          <div>
            <p>SKILL REVIEW</p>
            <h2>{{ reviewDecision === 'APPROVE' ? '通过 Skill 审核' : '驳回 Skill 审核' }}</h2>
          </div>
          <ElButton text aria-label="关闭审核对话框" :disabled="reviewSubmitting" @click="closeReview()">×</ElButton>
        </div>
      </template>

      <div v-if="reviewTarget" class="skill-review-dialog__target">
        <span class="skill-review-dialog__target-badge" aria-hidden="true">SKILL</span>
        <strong>{{ reviewTarget.name }}</strong>
      </div>
      <ElInput v-model="reviewComment" type="textarea" :rows="4" :placeholder="reviewDecision === 'APPROVE' ? '可选：填写审核备注' : '请填写驳回原因'" :disabled="reviewSubmitting" />
      <p v-if="reviewDecision === 'REJECT' && !reviewComment.trim()" class="review-hint">驳回时建议填写清晰的处理意见。</p>

      <div class="skill-review-dialog__actions">
        <ElButton :disabled="reviewSubmitting" @click="closeReview()">取消</ElButton>
        <ElButton type="primary" :loading="reviewSubmitting" :disabled="reviewSubmitting" data-testid="skill-review-submit" @click="submitReview">{{ reviewSubmitting ? '提交中…' : '确认' }}</ElButton>
      </div>
    </ElDialog>

    <ElDrawer
      data-testid="skill-version-drawer"
      class="version-drawer"
      :model-value="versionDrawerOpen"
      title="版本历史"
      size="min(100%, 46rem)"
      :close-on-press-escape="!versionSwitching"
      @close="closeVersionHistory"
    >
      <div v-if="versionTarget" class="version-drawer__heading">
        <div>
          <span class="resource-kicker">SKILL VERSION HISTORY</span>
          <h3>{{ versionTarget.name }}</h3>
        </div>
        <span v-if="versionState" class="version-drawer__count">{{ versionState.total }} 个版本</span>
      </div>
      <p v-if="versionState?.error" class="state-error" role="alert">{{ versionState.error }} <ElButton text @click="versionSkillId && store.loadSkillVersions(versionSkillId)">重试</ElButton></p>
      <ElEmpty v-else-if="versionState?.loading" description="正在加载版本历史" />
      <ElTable v-else :data="versionState?.items ?? []" row-key="id">
        <ElTableColumn prop="version" label="版本" width="90">
          <template #default="scope"><span class="version-number">v{{ scope.row.version }}</span><ElTag v-if="scope.row.current" size="small" type="success">当前</ElTag></template>
        </ElTableColumn>
        <ElTableColumn prop="reviewStatus" label="审核状态" width="110">
          <template #default="scope"><ElTag :type="scope.row.reviewStatus === 'APPROVED' ? 'success' : scope.row.reviewStatus === 'REJECTED' ? 'danger' : 'warning'">{{ scope.row.reviewStatus === 'APPROVED' ? '已通过' : scope.row.reviewStatus === 'REJECTED' ? '已驳回' : '待审核' }}</ElTag></template>
        </ElTableColumn>
        <ElTableColumn prop="originalFilename" label="文件" min-width="150" show-overflow-tooltip />
        <ElTableColumn prop="sha256" label="SHA-256" min-width="150" show-overflow-tooltip />
        <ElTableColumn prop="reviewedBy" label="审核人" width="110">
          <template #default="scope">{{ scope.row.reviewedBy || '—' }}</template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="180" fixed="right">
          <template #default="scope">
            <ElLink :href="getSkillVersionContentUrl(scope.row.skillId, scope.row.version)" target="_blank" type="primary">下载</ElLink>
            <ElButton link type="primary" :disabled="versionSwitching || scope.row.current || scope.row.reviewStatus !== 'APPROVED'" @click="switchCurrentVersion(scope.row.version)">切换为当前版本</ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElDrawer>
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.resource-kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.resource-view h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -0.04em; }
.resource-view__heading p { margin: 0.45rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; }
.resource-view__heading :deep(.el-button) { min-height: 2.35rem; border-radius: var(--radius-sm); font-weight: 800; }
.skill-tabs :deep(.el-tabs__item) { font-weight: 800; }
.skill-tabs :deep(.el-tabs__active-bar) { background: var(--color-accent); }
.tab-toolbar { display: flex; align-items: center; justify-content: space-between; min-height: 2.3rem; color: var(--color-text-muted); font-size: 0.72rem; }
.tab-toolbar :deep(.el-button) { color: var(--color-accent); }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15rem, 18rem)); gap: 0.75rem; }
.state-error { padding: 1.5rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); color: var(--color-text-secondary); font-size: 0.78rem; text-align: center; }
.state-error { color: var(--color-danger); }
.state-error :deep(.el-button) { color: var(--color-danger); }
.review-hint { margin: 0.55rem 0 0; color: var(--color-text-muted); font-size: 0.72rem; }
.version-drawer__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; margin-bottom: 1.1rem; }
.version-drawer__heading h3 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 1.15rem; }
.version-drawer__count { color: var(--color-text-muted); font-size: 0.75rem; }
.version-number { display: inline-block; min-width: 2rem; margin-right: 0.35rem; color: var(--color-text-primary); font-weight: 800; }
.version-drawer :deep(.el-table) { --el-table-header-bg-color: var(--color-surface-inset); --el-table-border-color: var(--color-border); --el-table-row-hover-bg-color: var(--color-accent-soft); background: transparent; color: var(--color-text-secondary); }
.version-drawer :deep(.el-button.is-disabled) { opacity: 0.45; }
.skill-review-dialog :deep(.el-dialog) { width: min(100% - 2rem, 28rem); padding: 1.35rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: var(--shadow-xl); }
.skill-review-dialog :deep(.el-dialog__header) { margin: 0; padding: 0; }
.skill-review-dialog :deep(.el-dialog__body) { padding: 0; }
.skill-review-dialog__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; }
.skill-review-dialog__heading p { margin: 0 0 0.45rem; color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.skill-review-dialog__heading h2 { margin: 0; color: var(--color-text-primary); font-size: 1.25rem; }
.skill-review-dialog__heading :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.skill-review-dialog__target { display: flex; align-items: center; gap: 0.6rem; margin: 1rem 0 0.85rem; padding: 0.6rem 0.7rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.skill-review-dialog__target-badge { padding: 0.25rem 0.45rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.56rem; font-weight: 800; letter-spacing: 0.04em; }
.skill-review-dialog__target strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.82rem; text-overflow: ellipsis; white-space: nowrap; }
.skill-review-dialog :deep(.el-textarea__inner) { background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; }
.skill-review-dialog__actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1.3rem; }
.skill-review-dialog__actions .el-button { min-height: 2.45rem; padding: 0 0.95rem; border-radius: var(--radius-md); font-weight: 700; }
.skill-review-dialog__actions .el-button--primary { border: 0; background: var(--color-accent); color: var(--color-on-accent); font-weight: 800; }
.skill-review-dialog__actions .el-button--primary:hover:not(:disabled) { background: var(--color-accent-strong); }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .resource-grid { grid-template-columns: 1fr; } }
</style>
