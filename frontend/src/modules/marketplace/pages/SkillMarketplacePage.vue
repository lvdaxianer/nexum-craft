<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElEmpty, ElInput, ElMessage, ElMessageBox, ElOption, ElSelect, ElTabPane, ElTabs } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import SkillResourceCard from '../components/SkillResourceCard.vue'
import SkillUploadDialog from '../components/SkillUploadDialog.vue'
import { useMarketplaceStore } from '../stores/marketplace.store'
import { getSkillVersionContentUrl } from '../api'
import type { SkillResource, SkillReviewDecision, SkillReviewTab, SkillUploadInput } from '../skill.types'
import { notifyError } from '@/utils/notify'

type ReviewStatusFilter = 'all' | 'APPROVED' | 'REJECTED'
type EnabledFilter = 'all' | 'enabled' | 'disabled'
type PublicationFilter = 'all' | 'PUBLIC' | 'OFFLINE'
type GlobalFilter = 'all' | 'referenced' | 'unreferenced'

const reviewStatusOptions: Array<{ value: ReviewStatusFilter; label: string }> = [
  { value: 'all', label: '全部审核状态' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'REJECTED', label: '已驳回' },
]
const enabledOptions: Array<{ value: EnabledFilter; label: string }> = [
  { value: 'all', label: '全部启用状态' },
  { value: 'enabled', label: '已启用' },
  { value: 'disabled', label: '已停用' },
]
const publicationOptions: Array<{ value: PublicationFilter; label: string }> = [
  { value: 'all', label: '全部发布状态' },
  { value: 'PUBLIC', label: '已发布' },
  { value: 'OFFLINE', label: '未发布' },
]
const globalOptions: Array<{ value: GlobalFilter; label: string }> = [
  { value: 'all', label: '全部全局状态' },
  { value: 'referenced', label: '已引用全局' },
  { value: 'unreferenced', label: '未引用全局' },
]

const store = useMarketplaceStore()
const { skillTabs } = storeToRefs(store)
const activeTab = shallowRef<SkillReviewTab>('REVIEWED')
const filters = reactive({
  keyword: '',
  reviewStatus: 'all' as ReviewStatusFilter,
  enabled: 'all' as EnabledFilter,
  publicationStatus: 'all' as PublicationFilter,
  globalReferenced: 'all' as GlobalFilter,
})
let searchTimer: ReturnType<typeof setTimeout> | undefined
const uploadOpen = shallowRef(false)
const uploadError = shallowRef('')
const uploadSubmitting = shallowRef(false)
const reviewOpen = shallowRef(false)
const reviewSkillId = shallowRef<string | null>(null)
const reviewDecision = shallowRef<SkillReviewDecision>('APPROVE')
const reviewComment = shallowRef('')
const reviewSubmitting = shallowRef(false)
const reviewVersion = shallowRef<number | null>(null)
const versionDrawerOpen = shallowRef(false)
const versionSkillId = shallowRef<string | null>(null)
const versionSwitching = shallowRef(false)

const activeState = computed(() => activeTab.value === 'PENDING' ? skillTabs.value.pending : skillTabs.value.reviewed)
const hasStatusFilters = computed(() => activeTab.value === 'REVIEWED' && (
  filters.reviewStatus !== 'all'
  || filters.enabled !== 'all'
  || filters.publicationStatus !== 'all'
  || filters.globalReferenced !== 'all'
))
const hasActiveFilters = computed(() => Boolean(filters.keyword.trim()) || hasStatusFilters.value)
const filteredReviewedIds = computed(() => skillTabs.value.reviewed.items.filter(matchesStatusFilters).map((skill) => skill.id))
const filteredPendingIds = computed(() => skillTabs.value.pending.items.filter(matchesStatusFilters).map((skill) => skill.id))
const activeFilteredIds = computed(() => activeTab.value === 'PENDING' ? filteredPendingIds.value : filteredReviewedIds.value)
const reviewTarget = computed(() => reviewSkillId.value ? store.findSkill(reviewSkillId.value) : undefined)
const versionTarget = computed(() => versionSkillId.value ? store.findSkill(versionSkillId.value) : undefined)
const versionState = computed(() => versionSkillId.value ? store.skillVersions[versionSkillId.value] : undefined)

onMounted(() => { void store.loadSkills(activeTab.value) })
watch(activeTab, (tab) => {
  filters.reviewStatus = 'all'
  filters.enabled = 'all'
  filters.publicationStatus = 'all'
  filters.globalReferenced = 'all'
  if (activeState.value.items.length === 0 && !activeState.value.loading) void refreshTab(tab)
})
watch(() => filters.keyword, (keyword) => {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => { void refreshTab(activeTab.value, keyword) }, 300)
})
onBeforeUnmount(() => { if (searchTimer) clearTimeout(searchTimer) })

function matchesStatusFilters(skill: SkillResource): boolean {
  if (filters.reviewStatus !== 'all' && skill.reviewStatus !== filters.reviewStatus) return false
  if (filters.enabled !== 'all' && (filters.enabled === 'enabled') !== skill.enabled) return false
  if (filters.publicationStatus !== 'all' && skill.publicationStatus !== filters.publicationStatus) return false
  if (filters.globalReferenced !== 'all' && (filters.globalReferenced === 'referenced') !== Boolean(skill.globalReferenced)) return false
  return true
}

async function refreshTab(tab: SkillReviewTab, keyword = filters.keyword): Promise<void> {
  const trimmed = keyword.trim()
  await store.loadSkills(tab, trimmed ? { keyword: trimmed } : {})
}

function clearFilters(): void {
  const hadKeyword = Boolean(filters.keyword)
  filters.keyword = ''
  filters.reviewStatus = 'all'
  filters.enabled = 'all'
  filters.publicationStatus = 'all'
  filters.globalReferenced = 'all'
  if (searchTimer) clearTimeout(searchTimer)
  if (hadKeyword) void refreshTab(activeTab.value, '')
}

function showError(error: unknown, fallback: string): void {
  notifyError(error instanceof Error ? error.message : fallback)
}

async function uploadSkill(input: SkillUploadInput): Promise<void> {
  uploadSubmitting.value = true
  uploadError.value = ''
  try {
    const records = await store.uploadSkill(input)
    uploadOpen.value = false
    activeTab.value = 'PENDING'
    if (records.length === 0) {
      ElMessage.info('未创建任何 Skill。')
      return
    }
    const names = records.map((record) => record.name).join('、')
    ElMessage.success(`成功创建 ${records.length} 个 Skill：${names}`)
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
  reviewVersion.value = null
  reviewOpen.value = true
}

function openVersionReview(id: string, version: number, decision: SkillReviewDecision): void {
  openReview(id, decision)
  reviewVersion.value = version
}

function closeReview(force = false): void {
  if (reviewSubmitting.value && !force) return
  reviewOpen.value = false
  reviewSkillId.value = null
  reviewVersion.value = null
}

const reviewDialogTitle = computed(() => {
  const action = reviewDecision.value === 'APPROVE' ? '通过' : '驳回'
  return reviewVersion.value != null ? `${action} v${reviewVersion.value} 审核` : `${action} Skill 审核`
})

async function submitReview(): Promise<void> {
  const target = reviewTarget.value
  if (!target) return
  reviewSubmitting.value = true
  try {
    const comment = reviewComment.value.trim() || undefined
    if (reviewVersion.value != null) {
      const record = versionState.value?.items.find((item) => item.version === reviewVersion.value)
      await store.reviewSkillVersion(target.id, reviewVersion.value, {
        decision: reviewDecision.value,
        comment,
        version: record?.lockVersion ?? target.resourceLockVersion ?? target.lockVersion,
      })
    } else if (target.current) {
      await store.reviewSkill(target.id, { decision: reviewDecision.value, comment, version: target.lockVersion })
      if (reviewDecision.value === 'APPROVE') activeTab.value = 'REVIEWED'
    } else {
      await store.reviewSkillVersion(target.id, target.version, { decision: reviewDecision.value, comment, version: target.lockVersion })
      if (reviewDecision.value === 'APPROVE') activeTab.value = 'REVIEWED'
    }
    closeReview(true)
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

/**
 * 处理 Runtime Global Registry 引用或取消引用。
 *
 * @param id Skill 资源标识
 */
async function toggleGlobal(id: string): Promise<void> {
  const target = store.findSkill(id)
  if (!target || target.reviewStatus !== 'APPROVED' || !target.enabled || !target.current) return
  const referenced = Boolean(target.globalReferenced)
  try {
    await ElMessageBox.confirm(
      referenced ? '取消后，Runtime 不再把该 Skill 作为全局能力提供。' : '引用后，Runtime 会把该 Skill 注册为全局能力；发布状态不影响此次引用。',
      referenced ? '确认取消全局引用？' : '确认引用全局 Skill？',
      { type: 'warning', confirmButtonText: referenced ? '确认取消' : '确认引用', cancelButtonText: '取消' },
    )
  } catch { return }
  try {
    const version = target.resourceLockVersion ?? target.lockVersion
    if (referenced) await store.cancelSkillGlobalReference(id, version)
    else await store.referenceSkillGlobally(id, { version })
    ElMessage.success(referenced ? '已取消全局引用。' : 'Skill 已引用到 Runtime 全局。')
  } catch (error) {
    showError(error, referenced ? '取消全局引用失败，请重试。' : '引用全局失败，请重试。')
  }
}

async function deleteSkill(id: string): Promise<void> {
  const target = store.findSkill(id)
  if (!target) return
  try {
    await ElMessageBox.confirm(`删除“${target.name}”？删除后会从 Skill 广场隐藏，已绑定场景模板不受影响。`, '确认删除 Skill？', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' })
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

function formatVersionSize(size: number): string {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${Math.round(size / 1024)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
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
        <p>上传 Skill 后先进入待审核；审核通过并启用后可独立引用到 Runtime 全局，发布状态不受影响。</p>
      </div>
      <ElButton type="primary" data-testid="skill-upload-button" @click="uploadOpen = true">上传 Skill</ElButton>
    </div>

    <section class="skill-toolbar" aria-label="Skill 筛选">
      <ElInput v-model="filters.keyword" clearable placeholder="搜索 Skill 名称" data-testid="skill-filter-keyword" />
      <ElSelect v-if="activeTab === 'REVIEWED'" v-model="filters.reviewStatus" aria-label="审核状态筛选" data-testid="skill-filter-review-status">
        <ElOption v-for="option in reviewStatusOptions" :key="option.value" :value="option.value" :label="option.label" />
      </ElSelect>
      <ElSelect v-model="filters.enabled" aria-label="启用状态筛选" data-testid="skill-filter-enabled">
        <ElOption v-for="option in enabledOptions" :key="option.value" :value="option.value" :label="option.label" />
      </ElSelect>
      <ElSelect v-model="filters.publicationStatus" aria-label="发布状态筛选" data-testid="skill-filter-publication">
        <ElOption v-for="option in publicationOptions" :key="option.value" :value="option.value" :label="option.label" />
      </ElSelect>
      <ElSelect v-model="filters.globalReferenced" aria-label="全局引用筛选" data-testid="skill-filter-global">
        <ElOption v-for="option in globalOptions" :key="option.value" :value="option.value" :label="option.label" />
      </ElSelect>
      <ElButton v-if="hasActiveFilters" text data-testid="skill-filter-clear" @click="clearFilters">清除筛选</ElButton>
    </section>

    <ElTabs v-model="activeTab" class="skill-tabs">
      <ElTabPane label="已审核" name="REVIEWED">
        <div class="tab-toolbar">
          <span>已审核资源：{{ hasStatusFilters ? `${filteredReviewedIds.length} / ${skillTabs.reviewed.total}` : skillTabs.reviewed.total }}</span>
          <ElButton text :loading="skillTabs.reviewed.loading" @click="refreshTab('REVIEWED')">刷新</ElButton>
        </div>
        <p v-if="skillTabs.reviewed.error" class="state-error" role="alert">{{ skillTabs.reviewed.error }} <ElButton text @click="refreshTab('REVIEWED')">重试</ElButton></p>
        <ListSkeleton v-else-if="skillTabs.reviewed.loading && skillTabs.reviewed.items.length === 0" variant="card" />
        <ElEmpty v-else-if="skillTabs.reviewed.items.length === 0" :description="filters.keyword.trim() ? '未找到匹配名称的已审核 Skill' : '暂无已审核 Skill'" />
        <ElEmpty v-else-if="filteredReviewedIds.length === 0" description="没有匹配当前状态筛选的 Skill">
          <ElButton type="primary" plain data-testid="skill-empty-clear" @click="clearFilters">清除筛选</ElButton>
        </ElEmpty>
        <div v-else class="resource-grid"><SkillResourceCard v-for="id in filteredReviewedIds" :key="id" :skill-id="id" :pending-tab="false" @version-history="openVersionHistory" @toggle-enabled="toggleEnabled" @toggle-publication="togglePublication" @toggle-global="toggleGlobal" @delete="deleteSkill" /></div>
      </ElTabPane>
      <ElTabPane label="待审核" name="PENDING">
        <div class="tab-toolbar">
          <span>待审核资源：{{ skillTabs.pending.total }}</span>
          <ElButton text :loading="skillTabs.pending.loading" @click="refreshTab('PENDING')">刷新</ElButton>
        </div>
        <p v-if="skillTabs.pending.error" class="state-error" role="alert">{{ skillTabs.pending.error }} <ElButton text @click="refreshTab('PENDING')">重试</ElButton></p>
        <ListSkeleton v-else-if="skillTabs.pending.loading && skillTabs.pending.items.length === 0" variant="card" />
        <ElEmpty v-else-if="skillTabs.pending.items.length === 0" :description="filters.keyword.trim() ? '未找到匹配名称的待审核 Skill' : '暂无待审核 Skill'" />
        <div v-else class="resource-grid"><SkillResourceCard v-for="id in filteredPendingIds" :key="id" :skill-id="id" :pending-tab="true" @version-history="openVersionHistory" @review="openReview" @delete="deleteSkill" /></div>
      </ElTabPane>
    </ElTabs>

    <SkillUploadDialog :open="uploadOpen" :submitting="uploadSubmitting" :error="uploadError" @close="uploadOpen = false" @submit="uploadSkill" />

    <ElDrawer
      data-testid="skill-review-dialog"
      :model-value="reviewOpen"
      size="min(100%, 36rem)"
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
            <h2>{{ reviewDialogTitle }}</h2>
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

      <template #footer>
        <div class="skill-review-dialog__actions">
          <ElButton :disabled="reviewSubmitting" @click="closeReview()">取消</ElButton>
          <ElButton type="primary" :loading="reviewSubmitting" :disabled="reviewSubmitting" data-testid="skill-review-submit" @click="submitReview">{{ reviewSubmitting ? '提交中…' : '确认' }}</ElButton>
        </div>
      </template>
    </ElDrawer>

    <ElDrawer
      data-testid="skill-version-drawer"
      class="version-drawer"
      :model-value="versionDrawerOpen"
      size="min(100%, 40rem)"
      :show-close="false"
      :close-on-press-escape="!versionSwitching"
      @close="closeVersionHistory"
    >
      <template #header>
        <div class="version-drawer__heading">
          <div>
            <span class="resource-kicker">SKILL VERSION HISTORY</span>
            <h3>版本历史</h3>
          </div>
          <div class="version-drawer__heading-side">
            <span v-if="versionState" class="version-drawer__count">{{ versionState.total }} 个版本</span>
            <ElButton text aria-label="关闭版本历史" :disabled="versionSwitching" @click="closeVersionHistory">×</ElButton>
          </div>
        </div>
      </template>

      <div v-if="versionTarget" class="version-drawer__target">
        <span class="version-drawer__target-badge" aria-hidden="true">SKILL</span>
        <strong>{{ versionTarget.name }}</strong>
      </div>

      <p v-if="versionState?.error" class="state-error" role="alert">{{ versionState.error }} <ElButton text @click="versionSkillId && store.loadSkillVersions(versionSkillId)">重试</ElButton></p>
      <ListSkeleton v-else-if="versionState?.loading && !versionState.items.length" variant="row" :count="3" />
      <ListEmpty v-else-if="!versionState?.items.length" title="暂无版本记录" description="上传新版本后，可以在这里追溯与切换历史版本。" />
      <div v-else class="version-list">
        <article v-for="item in versionState.items" :key="item.id" class="version-row" :class="{ 'version-row--current': item.current }">
          <div class="version-row__version">
            <strong>v{{ item.version }}</strong>
            <span v-if="item.current" class="version-row__current-badge">当前</span>
          </div>
          <div class="version-row__meta">
            <span class="version-row__file">{{ item.originalFilename }} · {{ formatVersionSize(item.fileSize) }}</span>
            <span class="version-row__sha" :title="item.sha256">SHA-256 {{ item.sha256 }}</span>
            <span class="version-row__reviewer">审核人 {{ item.reviewedBy || '—' }}</span>
          </div>
          <div class="version-row__side">
            <span class="version-status" :class="`version-status--${item.reviewStatus.toLowerCase()}`">{{ item.reviewStatus === 'APPROVED' ? '已通过' : item.reviewStatus === 'REJECTED' ? '已驳回' : '待审核' }}</span>
            <div class="version-row__actions">
              <template v-if="item.reviewStatus === 'PENDING'">
                <ElButton link type="primary" :disabled="versionSwitching" data-testid="skill-version-approve-button" @click="versionSkillId && openVersionReview(versionSkillId, item.version, 'APPROVE')">通过</ElButton>
                <ElButton link type="danger" :disabled="versionSwitching" data-testid="skill-version-reject-button" @click="versionSkillId && openVersionReview(versionSkillId, item.version, 'REJECT')">驳回</ElButton>
              </template>
              <a class="version-row__download" :href="getSkillVersionContentUrl(item.skillId, item.version)" target="_blank" rel="noopener">下载</a>
              <ElButton link type="primary" :disabled="versionSwitching || item.current || item.reviewStatus !== 'APPROVED'" @click="switchCurrentVersion(item.version)">切换为当前版本</ElButton>
            </div>
          </div>
        </article>
      </div>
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
.skill-toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; padding: 0.7rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.skill-toolbar :deep(.el-input) { flex: 1.4 1 13rem; }
.skill-toolbar :deep(.el-select) { flex: 1 1 9.5rem; }
.skill-toolbar :deep(.el-input__wrapper), .skill-toolbar :deep(.el-select__wrapper) { background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; }
.skill-toolbar :deep(.el-button) { color: var(--color-accent); font-weight: 700; }
.skill-tabs :deep(.el-tabs__item) { font-weight: 800; }
.skill-tabs :deep(.el-tabs__active-bar) { background: var(--color-accent); }
.tab-toolbar { display: flex; align-items: center; justify-content: space-between; min-height: 2.3rem; color: var(--color-text-muted); font-size: 0.72rem; }
.tab-toolbar :deep(.el-button) { color: var(--color-accent); }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15rem, 18rem)); gap: 0.75rem; }
.state-error { padding: 1.5rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); color: var(--color-text-secondary); font-size: 0.78rem; text-align: center; }
.state-error { color: var(--color-danger); }
.state-error :deep(.el-button) { color: var(--color-danger); }
.review-hint { margin: 0.55rem 0 0; color: var(--color-text-muted); font-size: 0.72rem; }
.version-drawer :deep(.el-drawer) {
  border-left: 1px solid var(--color-border-strong);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl);
}
.version-drawer :deep(.el-drawer__header) { margin: 0; padding: 1.15rem 1.35rem 0.9rem; border-bottom: 1px solid var(--color-border); color: inherit; }
.version-drawer :deep(.el-drawer__body) { padding: 1rem 1.35rem 1.35rem; }
.version-drawer__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; width: 100%; }
.version-drawer__heading h3 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 1.15rem; }
.version-drawer__heading-side { display: flex; align-items: center; gap: 0.7rem; }
.version-drawer__heading-side :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.version-drawer__count { color: var(--color-text-muted); font-size: 0.72rem; white-space: nowrap; }
.version-drawer__target { display: flex; align-items: center; gap: 0.6rem; margin-bottom: 1rem; padding: 0.6rem 0.7rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.version-drawer__target-badge { padding: 0.25rem 0.45rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.56rem; font-weight: 800; letter-spacing: 0.04em; }
.version-drawer__target strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.82rem; text-overflow: ellipsis; white-space: nowrap; }
.version-list { display: grid; gap: 0.6rem; }
.version-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 0.9rem; padding: 0.8rem 0.9rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.version-row--current { border-color: var(--color-accent-line); background: linear-gradient(100deg, var(--color-accent-soft), transparent 60%), var(--color-surface); }
.version-row__version { display: grid; justify-items: center; gap: 0.3rem; min-width: 2.6rem; }
.version-row__version strong { color: var(--color-text-primary); font-size: 1rem; letter-spacing: -0.02em; }
.version-row__current-badge { padding: 0.15rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.6rem; font-weight: 800; }
.version-row__meta { display: grid; min-width: 0; gap: 0.25rem; }
.version-row__file { overflow: hidden; color: var(--color-text-primary); font-size: 0.78rem; font-weight: 700; text-overflow: ellipsis; white-space: nowrap; }
.version-row__sha { overflow: hidden; color: var(--color-text-muted); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.64rem; text-overflow: ellipsis; white-space: nowrap; }
.version-row__reviewer { color: var(--color-text-muted); font-size: 0.66rem; }
.version-row__side { display: grid; justify-items: end; gap: 0.4rem; }
.version-status { padding: 0.22rem 0.5rem; border-radius: var(--radius-pill); font-size: 0.62rem; font-weight: 700; }
.version-status--approved { background: var(--color-accent-soft); color: var(--color-accent); }
.version-status--rejected { background: var(--color-danger-soft); color: var(--color-danger); }
.version-status--pending { background: var(--color-warning-soft); color: var(--color-warning); }
.version-row__actions { display: flex; align-items: center; gap: 0.6rem; }
.version-row__actions :deep(.el-button) { font-size: 0.72rem; font-weight: 700; }
.version-row__actions :deep(.el-button.is-disabled) { opacity: 0.45; }
.version-row__download { color: var(--color-accent); font-size: 0.72rem; font-weight: 700; text-decoration: none; }
.version-row__download:hover { text-decoration: underline; }
.skill-review-dialog :deep(.el-drawer) { border-left: 1px solid var(--color-border-strong); background: var(--color-surface); box-shadow: var(--shadow-xl); }
.skill-review-dialog :deep(.el-drawer__header) { margin: 0; padding: 1.15rem 1.35rem; }
.skill-review-dialog :deep(.el-drawer__body) { padding: 1.15rem 1.35rem; }
.skill-review-dialog :deep(.el-drawer__footer) { padding: 0.95rem 1.35rem; }
.skill-review-dialog__heading { display: flex; flex: 1; align-items: start; justify-content: space-between; gap: 1rem; }
.skill-review-dialog__heading p { margin: 0 0 0.45rem; color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.skill-review-dialog__heading h2 { margin: 0; color: var(--color-text-primary); font-size: 1.25rem; }
.skill-review-dialog__heading :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.skill-review-dialog__target { display: flex; align-items: center; gap: 0.6rem; margin: 0 0 0.85rem; padding: 0.6rem 0.7rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.skill-review-dialog__target-badge { padding: 0.25rem 0.45rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.56rem; font-weight: 800; letter-spacing: 0.04em; }
.skill-review-dialog__target strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.82rem; text-overflow: ellipsis; white-space: nowrap; }
.skill-review-dialog :deep(.el-textarea__inner) { background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; }
.skill-review-dialog__actions { display: flex; justify-content: flex-end; gap: 0.5rem; }
.skill-review-dialog__actions .el-button { min-height: 2.45rem; padding: 0 0.95rem; border-radius: var(--radius-md); font-weight: 700; }
.skill-review-dialog__actions .el-button--primary { border: 0; background: var(--color-accent); color: var(--color-on-accent); font-weight: 800; }
.skill-review-dialog__actions .el-button--primary:hover:not(:disabled) { background: var(--color-accent-strong); }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .resource-grid { grid-template-columns: 1fr; } .version-row { grid-template-columns: auto minmax(0, 1fr); } .version-row__side { grid-column: 1 / -1; display: flex; align-items: center; justify-content: space-between; } }
</style>
