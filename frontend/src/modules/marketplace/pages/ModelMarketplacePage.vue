<script setup lang="ts">
import { computed, onMounted, reactive, shallowRef } from 'vue'
import { ElButton, ElInput, ElOption, ElSelect } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import ModelCard from '../components/ModelCard.vue'
import ModelFormDrawer from '../components/ModelFormDrawer.vue'
import { MODEL_SERVICE_SOURCE_LABELS, MODEL_TYPE_LABELS, useMarketplaceStore, type ModelFormValues, type ModelType } from '../stores/marketplace.store'

type ModelTypeFilter = ModelType | 'all'
type ModelStatusFilter = 'all' | 'enabled' | 'disabled'

const store = useMarketplaceStore()
const filters = reactive<{ keyword: string; type: ModelTypeFilter; status: ModelStatusFilter }>({ keyword: '', type: 'all', status: 'all' })
const drawerOpen = shallowRef(false)
const drawerMode = shallowRef<'create' | 'edit'>('create')
const editingModelId = shallowRef<string | null>(null)
const formSubmitting = shallowRef(false)
const formError = shallowRef('')
const pendingId = shallowRef<string | null>(null)
const probingId = shallowRef<string | null>(null)
const deletingModelId = shallowRef<string | null>(null)
const deletingModelReference = shallowRef<HTMLElement | null>(null)
const deleteSubmitting = shallowRef(false)
const deleteError = shallowRef('')
const togglingModelId = shallowRef<string | null>(null)
const togglingModelReference = shallowRef<HTMLElement | null>(null)
const toggleError = shallowRef('')
const notice = shallowRef('')

const typeOptions: Array<{ value: ModelTypeFilter; label: string }> = [
  { value: 'all', label: '全部类型' },
  { value: 'text-generation', label: MODEL_TYPE_LABELS['text-generation'] },
  { value: 'multimodal', label: MODEL_TYPE_LABELS.multimodal },
]
const statusOptions: Array<{ value: ModelStatusFilter; label: string }> = [
  { value: 'all', label: '全部状态' },
  { value: 'enabled', label: '已启用' },
  { value: 'disabled', label: '已停用' },
]

const filteredModelIds = computed(() => store.modelState.filter((model) => {
  const keyword = filters.keyword.trim().toLowerCase()
  const matchesKeyword = !keyword || [model.name, model.model, MODEL_SERVICE_SOURCE_LABELS[model.provider]].some((value) => value.toLowerCase().includes(keyword))
  const matchesType = filters.type === 'all' || model.type === filters.type
  const matchesStatus = filters.status === 'all' || (filters.status === 'enabled' ? model.enabled : !model.enabled)
  return matchesKeyword && matchesType && matchesStatus
}).map((model) => model.id))
const hasActiveFilters = computed(() => Boolean(filters.keyword.trim()) || filters.type !== 'all' || filters.status !== 'all')
const deleteTitle = computed(() => `确认删除“${store.findModel(deletingModelId.value ?? '')?.name ?? '该模型'}”？`)

/**
 * 创建延迟，用于模拟后端操作的等待状态。
 *
 * @returns 延迟完成的 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
/**
 * 打开新增模型抽屉。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function openCreateDrawer(): void {
  drawerMode.value = 'create'
  editingModelId.value = null
  formError.value = ''
  drawerOpen.value = true
}

/**
 * 打开编辑模型抽屉。
 *
 * @param id - 模型 ID
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function openEditDrawer(id: string): void {
  drawerMode.value = 'edit'
  editingModelId.value = id
  formError.value = ''
  drawerOpen.value = true
}

/**
 * 关闭模型表单抽屉。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function closeDrawer(): void {
  if (!formSubmitting.value) drawerOpen.value = false
}

/**
 * 保存模型表单。
 *
 * @param values - 模型表单数据
 * @returns 异步保存结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
async function saveModel(values: ModelFormValues): Promise<void> {
  formSubmitting.value = true
  formError.value = ''
  try {
    if (drawerMode.value === 'create') {
      await store.createModel(values)
      notice.value = '模型已探测并保存'
    } else if (editingModelId.value) {
      await store.updateModel(editingModelId.value, values)
      notice.value = '模型已探测并更新'
    } else {
      throw new Error('缺少待编辑的模型')
    }
    drawerOpen.value = false
  } catch (error) {
    formError.value = error instanceof Error ? error.message : '模型保存失败，请重试。'
  } finally {
    formSubmitting.value = false
  }
}

/**
 * 设置模型默认状态。
 *
 * @param id - 模型 ID
 * @returns 异步操作结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
async function setDefault(id: string): Promise<void> {
  pendingId.value = id
  try {
    await store.setModelDefault(id)
    notice.value = '默认模型已更新，后续 Agent 会话将优先使用该类型模型。'
  } catch (error) {
    notice.value = error instanceof Error ? error.message : '默认模型更新失败，请重试。'
  } finally {
    pendingId.value = null
  }
}

/**
 * 切换模型启停状态。
 *
 * @param id - 模型 ID
 * @returns 异步操作结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
async function toggleEnabled(id: string): Promise<void> {
  const model = store.findModel(id)
  if (!model) return
  const shouldDisable = model.enabled
  if (shouldDisable) {
    togglingModelId.value = id
    toggleError.value = ''
  }
  pendingId.value = id
  try {
    await store.setModelEnabled(id, !model.enabled)
    notice.value = model.enabled ? '模型已停用' : '模型已启用'
  } catch (error) {
    toggleError.value = error instanceof Error ? error.message : '模型状态更新失败，请重试。'
  } finally {
    pendingId.value = null
    if (shouldDisable && !toggleError.value) closeToggleConfirm()
  }
}

function requestToggleEnabled(id: string, event: MouseEvent): void {
  const model = store.findModel(id)
  if (!model || !model.enabled) {
    void toggleEnabled(id)
    return
  }
  toggleError.value = ''
  togglingModelId.value = id
  togglingModelReference.value = event.currentTarget as HTMLElement
}

/**
 * 探测模型能力并展示后端实测耗时。
 *
 * @param id - 模型 ID
 * @returns 异步探测结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
async function probeModel(id: string): Promise<void> {
  probingId.value = id
  try {
    const result = await store.probeModel(id)
    notice.value = result.probeStatus === 'success'
      ? `模型探测成功，耗时 ${result.probeLatencyMs ?? 0} ms`
      : result.probeMessage || '模型探测失败'
  } catch (error) {
    notice.value = error instanceof Error ? error.message : '模型探测失败，请重试。'
  } finally {
    probingId.value = null
  }
}

/**
 * 打开删除确认。
 *
 * @param id - 模型 ID
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function requestDelete(id: string, event: MouseEvent): void {
  deletingModelId.value = id
  deletingModelReference.value = event.currentTarget as HTMLElement
  deleteError.value = ''
}

function closeDeleteConfirm(): void {
  deletingModelId.value = null
  deletingModelReference.value = null
}

function closeToggleConfirm(): void {
  togglingModelId.value = null
  togglingModelReference.value = null
}

/**
 * 确认删除模型。
 *
 * @returns 异步删除结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
async function confirmDelete(): Promise<void> {
  if (!deletingModelId.value) return
  deleteSubmitting.value = true
  deleteError.value = ''
  try {
    await store.removeModel(deletingModelId.value)
    notice.value = '模型已删除'
    closeDeleteConfirm()
  } catch (error) {
    deleteError.value = error instanceof Error ? error.message : '模型删除失败，请重试。'
  } finally {
    deleteSubmitting.value = false
  }
}

/**
 * 清除模型筛选条件。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function clearFilters(): void {
  filters.keyword = ''
  filters.type = 'all'
  filters.status = 'all'
}

onMounted(() => {
  void store.loadModels()
})
</script>

<template>
  <section class="resource-view">
    <header class="resource-view__heading">
      <div>
        <span class="resource-kicker">MODEL MARKETPLACE</span>
        <h2>模型广场</h2>
        <p>统一管理公司 Key 下可用模型、默认模型和上下文能力。</p>
      </div>
      <div class="resource-view__header-actions">
        <span class="resource-view__policy">Key 由平台统一托管</span>
        <ElButton data-testid="model-create-button" type="primary" @click="openCreateDrawer">新建模型</ElButton>
      </div>
    </header>

    <section class="model-toolbar" aria-label="模型筛选">
      <ElInput v-model="filters.keyword" clearable placeholder="搜索模型名称、标识或来源" />
      <ElSelect v-model="filters.type" aria-label="模型类型筛选"><ElOption v-for="option in typeOptions" :key="option.value" :value="option.value" :label="option.label" /></ElSelect>
      <ElSelect v-model="filters.status" aria-label="模型状态筛选"><ElOption v-for="option in statusOptions" :key="option.value" :value="option.value" :label="option.label" /></ElSelect>
      <ElButton v-if="hasActiveFilters" text @click="clearFilters">清除筛选</ElButton>
    </section>

    <p v-if="notice" class="notice" role="status">{{ notice }}</p>
    <p v-if="store.modelError" class="notice notice--error" role="alert">{{ store.modelError }}</p>
    <div v-if="store.modelLoading" class="loading-state" role="status">正在加载模型目录…</div>
    <div v-if="filteredModelIds.length" class="resource-grid">
      <ModelCard
        v-for="id in filteredModelIds"
        :key="id"
        :model-id="id"
        :pending="pendingId === id"
        :probe-pending="probingId === id"
        @edit="openEditDrawer"
        @set-default="setDefault"
        @toggle-enabled="requestToggleEnabled"
        @remove="requestDelete"
        @probe="probeModel"
      />
    </div>
    <div v-else-if="!store.modelLoading" class="empty-state">
      <strong>没有匹配的模型</strong>
      <span>调整筛选条件，或新建一个模型配置。</span>
      <ElButton v-if="hasActiveFilters" text type="primary" @click="clearFilters">清除筛选</ElButton>
    </div>

    <ModelFormDrawer
      :open="drawerOpen"
      :mode="drawerMode"
      :model-id="editingModelId"
      :submitting="formSubmitting"
      :submit-error="formError"
      @close="closeDrawer"
      @submit="saveModel"
    />
    <ActionConfirmPopover
      :open="Boolean(deletingModelId)"
      :reference="deletingModelReference"
      :title="deleteTitle"
      description="删除后模型将从平台目录移除。"
      :submitting="deleteSubmitting"
      :error="deleteError"
      danger
      @close="closeDeleteConfirm"
      @confirm="confirmDelete"
    />
    <ActionConfirmPopover
      :open="Boolean(togglingModelId)"
      :reference="togglingModelReference"
      title="确认停用模型？"
      description="停用后，新的 Agent 会话将不能选择此模型；当前默认模型不能直接停用。"
      :submitting="pendingId === togglingModelId"
      :error="toggleError"
      danger
      @close="closeToggleConfirm"
      @confirm="togglingModelId && toggleEnabled(togglingModelId)"
    />
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.resource-kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.resource-view h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -0.04em; }
.resource-view__heading p { margin: 0.45rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; }
.resource-view__header-actions { display: flex; align-items: center; gap: 0.85rem; }
.resource-view__policy { color: var(--color-text-muted); font-size: 0.7rem; }
.resource-view__header-actions :deep(.el-button) { min-height: 2.4rem; border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); font-weight: 800; }
.model-toolbar { display: grid; grid-template-columns: minmax(14rem, 1.5fr) minmax(10rem, 0.7fr) minmax(10rem, 0.7fr) auto; gap: 0.6rem; align-items: center; padding: 0.8rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.model-toolbar :deep(.el-input__wrapper), .model-toolbar :deep(.el-select__wrapper) { background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; }
.model-toolbar :deep(.el-button) { color: var(--color-accent); font-weight: 700; }
.notice { margin: 0; padding: 0.65rem 0.8rem; border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.72rem; }
.notice--error { border-color: var(--color-danger); background: color-mix(in srgb, var(--color-danger) 10%, transparent); color: var(--color-danger); }
.loading-state { padding: 2.5rem 1rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); color: var(--color-text-secondary); text-align: center; }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15rem, 18rem)); gap: 0.75rem; }
.empty-state { display: grid; justify-items: center; gap: 0.45rem; padding: 3rem 1rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); color: var(--color-text-secondary); text-align: center; }
.empty-state strong { color: var(--color-text-primary); }
.empty-state span { font-size: 0.76rem; }
@media (max-width: 56rem) { .model-toolbar { grid-template-columns: 1fr 1fr; } .model-toolbar :deep(.el-input) { grid-column: 1 / -1; } }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .resource-view__header-actions { align-items: stretch; flex-direction: column; } .model-toolbar { grid-template-columns: 1fr; } .model-toolbar :deep(.el-input) { grid-column: auto; } .resource-grid { grid-template-columns: 1fr; } }
</style>
