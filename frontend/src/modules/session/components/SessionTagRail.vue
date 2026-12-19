<script setup lang="ts">
import { ElButton, ElColorPicker, ElDrawer, ElInput, ElMessage, ElMessageBox, ElPopover, ElTooltip } from 'element-plus'
import { computed, onBeforeUnmount, shallowRef } from 'vue'
import { useRoute } from 'vue-router'
import type { SessionTagRecord } from '../quick-session-api'
import { useSessionStore } from '../stores/session.store'
import { useI18n } from '@/i18n'
import { notifyError } from '@/utils/notify'

const { t } = useI18n()

interface Props {
  selectedTagId: string
}

const DEFAULT_TAG_COLOR = '#16a34a'
const PRESET_TAG_COLORS = ['#16a34a', '#0d9488', '#2f6fde', '#7c3aed', '#db2777', '#ea580c', '#c47d0e', '#d6453d']

const props = defineProps<Props>()
const emit = defineEmits<{ select: [tagId: string] }>()
const route = useRoute()
const sessionStore = useSessionStore()
const isArchiveActive = computed(() => route?.name === 'session-archive')

const editorOpen = shallowRef(false)
const editingTagId = shallowRef<string | null>(null)
const draftName = shallowRef('')
const draftColor = shallowRef(DEFAULT_TAG_COLOR)
const saving = shallowRef(false)
const editorError = shallowRef('')
const openActionsTagId = shallowRef<string | null>(null)
let actionsTimer: ReturnType<typeof setTimeout> | undefined

const dialogTitle = computed(() => t(editingTagId.value ? 'session.tagDialogEdit' : 'session.tagDialogCreate'))

/**
 * 生成标签圆点按钮的选中态配色，兼容任意合法 CSS 颜色。
 * @param tag 会话标签
 * @return 行内样式
 */
function tagButtonStyle(tag: SessionTagRecord): Record<string, string> {
  const active = props.selectedTagId === tag.id
  return {
    borderColor: active ? tag.color : 'transparent',
    backgroundColor: active ? `color-mix(in srgb, ${tag.color} 15%, transparent)` : 'transparent',
  }
}

/**
 * 打开新建标签弹窗并填入默认颜色。
 * @return 无返回值
 */
function openCreateDialog(): void {
  editingTagId.value = null
  draftName.value = ''
  draftColor.value = DEFAULT_TAG_COLOR
  editorError.value = ''
  editorOpen.value = true
}

/**
 * 打开标签编辑弹窗，可修改名称和颜色。
 * @param tag 待编辑标签
 * @return 无返回值
 */
function openEditDialog(tag: SessionTagRecord): void {
  closeTagActions()
  editingTagId.value = tag.id
  draftName.value = tag.name
  draftColor.value = tag.color || DEFAULT_TAG_COLOR
  editorError.value = ''
  editorOpen.value = true
}

/**
 * 提交标签创建或更新；失败时保留弹窗输入并展示可重试错误。
 * @return 无返回值
 */
async function saveTag(): Promise<void> {
  const name = draftName.value.trim()
  if (saving.value || !name) return
  saving.value = true
  editorError.value = ''
  try {
    const input = { name, color: draftColor.value || DEFAULT_TAG_COLOR }
    if (editingTagId.value) await sessionStore.updateTag(editingTagId.value, input)
    else await sessionStore.createTag(input)
    editorOpen.value = false
    ElMessage.success(t(editingTagId.value ? 'session.tagUpdatedToast' : 'session.tagCreatedToast'))
  } catch (error) {
    editorError.value = error instanceof Error ? error.message : t('session.tagSaveFailed')
  } finally {
    saving.value = false
  }
}

/**
 * 删除标签前要求确认，避免误删筛选入口。
 * @param tag 待删除标签
 * @return 无返回值
 */
async function deleteTag(tag: SessionTagRecord): Promise<void> {
  closeTagActions()
  try {
    await ElMessageBox.confirm(t('session.tagDeleteConfirm', { name: tag.name }), t('session.tagDeleteTitle'), {
      type: 'warning',
      confirmButtonText: t('session.delete'),
      cancelButtonText: t('session.cancel'),
    })
    await sessionStore.deleteTag(tag.id)
    if (props.selectedTagId === tag.id) emit('select', '')
    ElMessage.success(t('session.tagDeletedToast'))
  } catch (error) {
    if (error instanceof Error) notifyError(error.message)
  }
}

function showTagActions(id: string): void {
  if (actionsTimer) clearTimeout(actionsTimer)
  openActionsTagId.value = id
}

function scheduleHideTagActions(): void {
  if (actionsTimer) clearTimeout(actionsTimer)
  actionsTimer = setTimeout(() => { openActionsTagId.value = null }, 160)
}

function cancelHideTagActions(): void {
  if (actionsTimer) clearTimeout(actionsTimer)
}

function closeTagActions(): void {
  if (actionsTimer) clearTimeout(actionsTimer)
  openActionsTagId.value = null
}

onBeforeUnmount(() => { if (actionsTimer) clearTimeout(actionsTimer) })
</script>

<template>
  <aside class="session-tag-rail" data-testid="session-tag-rail" :aria-label="t('session.tagRailAria')">
    <ElTooltip :content="t('session.allTooltip')" placement="right" :show-after="180">
      <button
        class="tag-rail-item tag-rail-item--all"
        :class="{ 'is-active': !props.selectedTagId }"
        type="button"
        :aria-label="t('session.allTooltip')"
        :aria-pressed="!props.selectedTagId"
        data-testid="filter-all-sessions"
        @click="emit('select', '')"
      >
        <span class="tag-rail-item__all-icon" aria-hidden="true"></span>
        <span class="tag-rail-item__short-text">{{ t('session.all') }}</span>
        <span class="tag-rail-item__mobile-text">{{ t('session.allMobile') }}</span>
      </button>
    </ElTooltip>

    <div class="session-tag-rail__divider" aria-hidden="true"></div>

    <div v-if="sessionStore.tagError" class="session-tag-rail__alert" role="alert">
      <ElTooltip :content="`${sessionStore.tagError} · ${t('session.retry')}`" placement="right">
        <button class="tag-rail-item tag-rail-item--error" type="button" :aria-label="t('session.tagLoadFailed')" @click="sessionStore.loadTags">!</button>
      </ElTooltip>
    </div>

    <nav v-else class="session-tag-rail__list" :aria-label="t('session.tagFilterAria')">
      <div v-if="sessionStore.tagLoading && !sessionStore.tags.length" class="session-tag-rail__loading" role="status">{{ t('session.loading') }}</div>
      <div
        v-for="tag in sessionStore.tags"
        :key="tag.id"
        class="tag-rail-tag"
        @mouseenter="showTagActions(tag.id)"
        @mouseleave="scheduleHideTagActions"
      >
        <ElPopover
          :visible="openActionsTagId === tag.id"
          placement="right-start"
          :width="208"
          :show-arrow="false"
          :persistent="false"
          popper-class="tag-actions-popover"
          @update:visible="(visible: boolean) => { if (!visible) closeTagActions() }"
        >
          <template #reference>
            <button
              class="tag-dot"
              type="button"
              :style="tagButtonStyle(tag)"
              :aria-label="tag.name"
              :aria-pressed="props.selectedTagId === tag.id"
              :data-testid="`filter-tag-${tag.id}`"
              @focus="showTagActions(tag.id)"
              @blur="scheduleHideTagActions"
              @click="emit('select', tag.id)"
            >
              <span class="tag-dot__circle" :style="{ backgroundColor: tag.color }" aria-hidden="true"></span>
              <span class="tag-dot__label">{{ tag.name }}</span>
            </button>
          </template>
          <div class="tag-actions" @mouseenter="cancelHideTagActions" @mouseleave="scheduleHideTagActions">
            <div class="tag-actions__head">
              <span :style="{ backgroundColor: tag.color }" aria-hidden="true"></span>
              <strong>{{ tag.name }}</strong>
            </div>
            <div class="tag-actions__buttons">
              <button type="button" :data-testid="`edit-tag-${tag.id}`" @click="openEditDialog(tag)">{{ t('session.editRename') }}</button>
              <button type="button" class="tag-actions__danger" :data-testid="`delete-tag-${tag.id}`" @click="deleteTag(tag)">{{ t('session.delete') }}</button>
            </div>
          </div>
        </ElPopover>
        <span class="tag-rail-tag__mobile-name">{{ tag.name }}</span>
      </div>
    </nav>

    <div class="session-tag-rail__footer">
      <ElTooltip :content="t('session.createTagTooltip')" placement="right" :show-after="180">
        <button class="tag-rail-item tag-rail-item--add" data-testid="create-tag" type="button" :aria-label="t('session.createTag')" @click="openCreateDialog">
          <span aria-hidden="true">＋</span>
          <span class="tag-rail-item__mobile-text">{{ t('session.createTag') }}</span>
        </button>
      </ElTooltip>
      <div class="session-tag-rail__divider" aria-hidden="true"></div>
      <ElTooltip v-if="isArchiveActive" :content="t('session.backToActive')" placement="right" :show-after="180">
        <RouterLink class="tag-rail-item tag-rail-item--back" to="/sessions" :aria-label="t('session.backToActive')" data-testid="back-to-active-sessions">
          <span aria-hidden="true">←</span>
          <span class="tag-rail-item__short-text">{{ t('session.sessionsShort') }}</span>
          <span class="tag-rail-item__mobile-text">{{ t('session.activeSessions') }}</span>
        </RouterLink>
      </ElTooltip>
      <ElTooltip :content="t('session.archiveTooltip')" placement="right" :show-after="180">
        <RouterLink class="tag-rail-item tag-rail-item--archive" :class="{ 'is-active': isArchiveActive }" to="/sessions/archive" :aria-label="t('session.archiveTooltip')">
          <span aria-hidden="true">□</span>
          <span class="tag-rail-item__short-text">{{ t('session.archiveShort') }}</span>
          <span class="tag-rail-item__mobile-text">{{ t('session.archiveTooltip') }}</span>
        </RouterLink>
      </ElTooltip>
    </div>

    <ElDrawer
      v-model="editorOpen"
      :title="dialogTitle"
      size="min(100%, 28rem)"
      destroy-on-close
      class="tag-editor-dialog"
      :close-on-click-modal="!saving"
      :close-on-press-escape="!saving"
      :show-close="!saving"
    >
      <form class="tag-editor" @submit.prevent="saveTag">
        <label for="tag-editor-name">{{ t('session.tagNameLabel') }}</label>
        <ElInput id="tag-editor-name" v-model="draftName" maxlength="24" :placeholder="t('session.tagNamePlaceholder')" :disabled="saving" data-testid="tag-name-input" />
        <label>{{ t('session.tagColorLabel') }}</label>
        <div class="tag-editor__colors">
          <button
            v-for="color in PRESET_TAG_COLORS"
            :key="color"
            class="tag-editor__swatch"
            :class="{ 'is-active': draftColor.toLowerCase() === color }"
            type="button"
            :style="{ backgroundColor: color }"
            :aria-label="t('session.chooseColor', { color })"
            :aria-pressed="draftColor.toLowerCase() === color"
            :disabled="saving"
            @click="draftColor = color"
          ></button>
          <ElColorPicker v-model="draftColor" :disabled="saving" />
        </div>
        <div class="tag-editor__preview" aria-live="polite">
          <span :style="{ backgroundColor: draftColor }" aria-hidden="true"></span>
          <span>{{ draftName.trim() || t('session.tagPreview') }}</span>
        </div>
        <p v-if="editorError" class="tag-editor__error" role="alert">{{ editorError }}</p>
      </form>
      <template #footer>
        <ElButton :disabled="saving" @click="editorOpen = false">{{ t('session.cancel') }}</ElButton>
        <ElButton type="primary" :loading="saving" :disabled="saving || !draftName.trim()" data-testid="save-tag" @click="saveTag">
          {{ saving ? t('session.saving') : t('session.save') }}
        </ElButton>
      </template>
    </ElDrawer>
  </aside>
</template>

<style lang="scss" scoped>
.session-tag-rail {
  display: flex;
  min-width: 0;
  flex-direction: column;
  align-items: center;
  gap: 0.55rem;
  padding: 0.9rem 0.4rem;
  border-right: 1px solid var(--color-border);
  background: var(--color-surface-inset);
}

.tag-rail-item {
  display: flex;
  width: 100%;
  max-width: 4.1rem;
  min-height: 2.85rem;
  flex: 0 0 auto;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.2rem;
  padding: 0.32rem 0.2rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font: inherit;
  font-size: 1rem;
  text-decoration: none;
  transition: background 150ms ease, color 150ms ease, border-color 150ms ease;
}

.tag-rail-item__short-text {
  font-size: 0.56rem;
  font-weight: 650;
  line-height: 1.1;
}

.tag-rail-item:hover,
.tag-rail-item:focus-visible {
  background: var(--color-fill-subtle);
  color: var(--color-text-primary);
  outline: 0;
}

.tag-rail-item.is-active {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.tag-rail-item__all-icon {
  width: 0.95rem;
  height: 0.95rem;
  border: 2px solid currentcolor;
  border-radius: 50%;
  box-shadow: inset 0 0 0 2px var(--color-surface-inset);
  background: currentcolor;
}

.tag-rail-item__mobile-text {
  display: none;
}

.tag-rail-item--add {
  color: var(--color-accent);
  font-size: 1.2rem;
}

.tag-rail-item--add:hover,
.tag-rail-item--add:focus-visible {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.tag-rail-item--error {
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-weight: 900;
}

.session-tag-rail__divider {
  width: 1.65rem;
  height: 1px;
  flex: 0 0 auto;
  background: var(--color-border);
}

.session-tag-rail__list {
  display: flex;
  width: 100%;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  align-items: center;
  gap: 0.4rem;
  overflow-y: auto;
  padding: 0.1rem 0;
  scrollbar-width: none;
}

.session-tag-rail__loading,
.session-tag-rail__alert {
  color: var(--color-text-muted);
  font-size: 0.64rem;
  text-align: center;
}

.tag-rail-tag {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.tag-dot {
  display: flex;
  width: 100%;
  max-width: 4.1rem;
  min-height: 2.85rem;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 0.22rem;
  padding: 0.32rem 0.2rem;
  border: 1.5px solid transparent;
  border-radius: var(--radius-md);
  background: transparent;
  cursor: pointer;
  font: inherit;
  transition: border-color 150ms ease, background 150ms ease;
}

.tag-dot:hover,
.tag-dot:focus-visible {
  background: var(--color-fill-subtle);
  outline: 0;
}

.tag-dot__circle {
  width: 0.78rem;
  height: 0.78rem;
  flex: 0 0 auto;
  border-radius: 50%;
  box-shadow: 0 0 0 1px rgba(15, 23, 18, 0.08), inset 0 1px 1px rgba(255, 255, 255, 0.25);
}

.tag-dot__label {
  max-width: 100%;
  overflow: hidden;
  color: var(--color-text-secondary);
  font-size: 0.58rem;
  font-weight: 650;
  line-height: 1.2;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tag-dot.is-active .tag-dot__label {
  color: var(--color-text-primary);
  font-weight: 700;
}

.tag-rail-tag__mobile-name {
  display: none;
}

.session-tag-rail__footer {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 0.45rem;
}

.tag-editor {
  display: grid;
  gap: 0.55rem;
}

.tag-editor label {
  margin-top: 0.25rem;
  color: var(--color-text-secondary);
  font-size: 0.75rem;
  font-weight: 700;
}

.tag-editor__colors {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.55rem;
  padding: 0.35rem 0;
}

.tag-editor__swatch {
  width: 1.65rem;
  height: 1.65rem;
  padding: 0;
  border: 2px solid transparent;
  border-radius: 50%;
  box-shadow: 0 0 0 1px var(--color-border-strong);
  cursor: pointer;
}

.tag-editor__swatch.is-active {
  border-color: var(--color-surface);
  box-shadow: 0 0 0 2px var(--color-accent);
}

.tag-editor__preview {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  margin-top: 0.25rem;
  padding: 0.55rem 0.7rem;
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
  color: var(--color-text-primary);
  font-size: 0.8rem;
  font-weight: 650;
}

.tag-editor__preview > span:first-child {
  width: 0.8rem;
  height: 0.8rem;
  border-radius: 50%;
}

.tag-editor__error {
  margin: 0;
  color: var(--color-danger);
  font-size: 0.72rem;
}

.tag-editor-dialog :deep(.el-button--primary) {
  border-color: var(--color-accent);
  background: var(--color-accent);
}

@media (max-width: 40rem) {
  .session-tag-rail {
    align-items: stretch;
    padding: 0.9rem;
  }

  .tag-rail-item {
    width: 100%;
    min-height: 0;
    flex-direction: row;
    justify-content: flex-start;
    gap: 0.65rem;
    padding: 0.65rem 0.75rem;
    font-size: 0.82rem;
  }

  .tag-rail-item__short-text,
  .tag-dot__label {
    display: none;
  }

  .tag-rail-item__mobile-text {
    display: inline;
  }

  .session-tag-rail__divider {
    width: 100%;
  }

  .session-tag-rail__list {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    grid-auto-rows: auto;
    align-content: start;
    align-items: stretch;
    overflow: visible;
  }

  .tag-rail-tag {
    flex-direction: row;
    gap: 0.5rem;
    padding: 0.35rem 0.45rem;
    border: 1px solid var(--color-border);
    border-radius: var(--radius-md);
  }

  .tag-dot {
    width: 1.9rem;
    min-height: 1.9rem;
    height: 1.9rem;
    padding: 0;
  }

  .tag-dot__circle {
    width: 1.05rem;
    height: 1.05rem;
  }

  .tag-rail-tag__mobile-name {
    display: block;
    min-width: 0;
    overflow: hidden;
    color: var(--color-text-secondary);
    font-size: 0.75rem;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .session-tag-rail__footer {
    align-items: stretch;
  }
}
</style>

<style lang="scss">
.tag-actions-popover.el-popover.el-popper {
  padding: 0.45rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl);
}

.tag-actions {
  display: grid;
  gap: 0.45rem;
}

.tag-actions__head {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.35rem 0.4rem;
}

.tag-actions__head > span {
  width: 0.7rem;
  height: 0.7rem;
  flex: 0 0 auto;
  border-radius: 50%;
}

.tag-actions__head strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.78rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tag-actions__buttons {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 0.3rem;
}

.tag-actions__buttons button {
  padding: 0.42rem 0.55rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: var(--color-fill-subtle);
  color: var(--color-text-secondary);
  cursor: pointer;
  font: inherit;
  font-size: 0.7rem;
  font-weight: 650;
}

.tag-actions__buttons button:hover {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.tag-actions__buttons .tag-actions__danger {
  background: var(--color-danger-soft);
  color: var(--color-danger);
}

.tag-actions__buttons .tag-actions__danger:hover {
  background: var(--color-danger-line);
  color: var(--color-danger);
}
</style>
