<script setup lang="ts">
import { ElMessage, ElMessageBox } from 'element-plus'
import { useSessionStore } from '../stores/session.store'

interface Props {
  selectedTagId: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ select: [tagId: string] }>()
const sessionStore = useSessionStore()

/**
 * 创建一个会话标签并立即加入标签列。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function createTag(): Promise<void> {
  try {
    const result = await ElMessageBox.prompt('为会话分组输入一个名称。', '新建标签', {
      confirmButtonText: '创建',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：产品需求',
      inputValidator: (value) => value.trim() ? true : '标签名称不能为空',
    })
    await sessionStore.createTag({ name: result.value.trim(), color: '#18a058' })
    ElMessage.success('标签已创建')
  } catch (error) {
    if (error instanceof Error) ElMessage.error(error.message)
  }
}

/**
 * 修改标签名称并保持会话列表中的标签引用同步。
 * @param id 标签标识
 * @param name 当前名称
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function renameTag(id: string, name: string): Promise<void> {
  try {
    const result = await ElMessageBox.prompt('修改标签名称。', '重命名标签', {
      confirmButtonText: '保存',
      cancelButtonText: '取消',
      inputValue: name,
      inputValidator: (value) => value.trim() ? true : '标签名称不能为空',
    })
    await sessionStore.updateTag(id, { name: result.value.trim(), color: sessionStore.tags.find((tag) => tag.id === id)?.color ?? '#18a058' })
    ElMessage.success('标签已更新')
  } catch (error) {
    if (error instanceof Error) ElMessage.error(error.message)
  }
}

/**
 * 删除标签前要求确认，避免误删筛选入口。
 * @param id 标签标识
 * @param name 标签名称
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function deleteTag(id: string, name: string): Promise<void> {
  try {
    await ElMessageBox.confirm(`删除“${name}”后，会话仍会保留但不再带有该标签。`, '删除标签', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
    await sessionStore.deleteTag(id)
    if (props.selectedTagId === id) emit('select', '')
    ElMessage.success('标签已删除')
  } catch (error) {
    if (error instanceof Error) ElMessage.error(error.message)
  }
}
</script>

<template>
  <aside class="session-tag-rail" data-testid="session-tag-rail" aria-label="会话标签">
    <div class="session-tag-rail__heading">
      <div>
        <span class="eyebrow">FILTER</span>
        <h2>标签</h2>
      </div>
      <button class="icon-button" type="button" aria-label="新建标签" @click="createTag">＋</button>
    </div>

    <div v-if="sessionStore.tagLoading" class="session-tag-rail__status" role="status">正在加载标签…</div>
    <div v-else-if="sessionStore.tagError" class="session-tag-rail__status session-tag-rail__status--error" role="alert">
      <span>{{ sessionStore.tagError }}</span>
      <button type="button" @click="sessionStore.loadTags">重试</button>
    </div>
    <nav v-else class="session-tag-rail__list" aria-label="标签筛选">
      <button class="tag-filter" :class="{ 'is-active': !props.selectedTagId }" type="button" @click="emit('select', '')">
        <span class="tag-filter__dot tag-filter__dot--all"></span>
        <span>全部会话</span>
      </button>
      <div v-for="tag in sessionStore.tags" :key="tag.id" class="tag-filter-row">
        <button class="tag-filter" :class="{ 'is-active': props.selectedTagId === tag.id }" type="button" @click="emit('select', tag.id)">
          <span class="tag-filter__dot" :style="{ backgroundColor: tag.color }"></span>
          <span class="tag-filter__name">{{ tag.name }}</span>
        </button>
        <button class="tag-filter-row__action" type="button" :aria-label="`重命名${tag.name}`" @click="renameTag(tag.id, tag.name)">⋯</button>
        <button class="tag-filter-row__delete" type="button" :aria-label="`删除${tag.name}`" @click="deleteTag(tag.id, tag.name)">×</button>
      </div>
    </nav>

    <RouterLink class="archive-link" :class="{ 'is-active': $route.name === 'session-archive' }" to="/sessions/archive">
      <span aria-hidden="true">□</span>
      <span>归档会话</span>
    </RouterLink>
  </aside>
</template>

<style lang="scss" scoped>
.session-tag-rail {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1rem;
  padding: 1.25rem 0.9rem;
  border-right: 1px solid var(--color-border);
  background: var(--color-sidebar);
}

.session-tag-rail__heading,
.tag-filter-row,
.archive-link {
  display: flex;
  align-items: center;
}

.session-tag-rail__heading {
  justify-content: space-between;
  padding: 0 0.35rem;
}

.eyebrow {
  color: var(--color-accent);
  font-size: 0.64rem;
  font-weight: 900;
  letter-spacing: 0.14em;
}

h2 {
  margin: 0.25rem 0 0;
  color: var(--color-text-primary);
  font-size: 1.1rem;
}

.icon-button,
.tag-filter-row__action,
.tag-filter-row__delete {
  border: 0;
  background: transparent;
  cursor: pointer;
}

.icon-button {
  width: 2rem;
  height: 2rem;
  border-radius: var(--radius-md);
  color: var(--color-accent);
  font-size: 1.25rem;
}

.icon-button:hover,
.icon-button:focus-visible {
  background: var(--color-accent-soft);
}

.session-tag-rail__list {
  display: grid;
  gap: 0.25rem;
}

.tag-filter-row {
  gap: 0.1rem;
}

.tag-filter {
  display: flex;
  min-width: 0;
  flex: 1;
  align-items: center;
  gap: 0.65rem;
  padding: 0.65rem 0.7rem;
  border: 0;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font: inherit;
  font-size: 0.8rem;
  text-align: left;
}

.tag-filter:hover,
.tag-filter.is-active {
  background: var(--color-accent-soft);
  color: var(--color-text-primary);
  font-weight: 750;
}

.tag-filter__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tag-filter__dot {
  width: 0.55rem;
  height: 0.55rem;
  flex: 0 0 auto;
  border-radius: 50%;
}

.tag-filter__dot--all {
  border: 2px solid var(--color-accent);
  background: transparent;
}

.tag-filter-row__action,
.tag-filter-row__delete {
  width: 1.6rem;
  height: 1.6rem;
  color: var(--color-text-muted);
  font-size: 0.9rem;
}

.tag-filter-row__action:hover,
.tag-filter-row__delete:hover {
  color: var(--color-danger);
}

.session-tag-rail__status {
  display: grid;
  gap: 0.5rem;
  padding: 0.75rem;
  color: var(--color-text-muted);
  font-size: 0.74rem;
  line-height: 1.5;
}

.session-tag-rail__status--error button {
  width: fit-content;
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font: inherit;
  font-weight: 750;
}

.archive-link {
  gap: 0.65rem;
  margin-top: auto;
  padding: 0.7rem;
  border-radius: var(--radius-md);
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  text-decoration: none;
}

.archive-link:hover,
.archive-link.is-active {
  background: var(--color-fill-subtle);
  color: var(--color-text-primary);
}
</style>
