<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { workspaceStatusLabels, useWorkspaceStore, type WorkspaceRecord } from '../stores/workspace.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  workspaceId: string
}

const props = defineProps<Props>()
const emit = defineEmits<{
  contextmenu: [payload: { workspaceId: string; x: number; y: number }]
}>()
const router = useRouter()
const store = useWorkspaceStore()

const scrollRef = ref<HTMLElement | null>(null)
const canScrollLeft = ref(false)
const canScrollRight = ref(false)
const stripState = ref<'idle' | 'loading' | 'error'>('idle')

const currentWorkspace = computed<WorkspaceRecord | undefined>(() => store.getWorkspaceById(props.workspaceId))
const projectId = computed(() => currentWorkspace.value?.projectId ?? '')
const projectState = computed(() => store.getProjectWorkspaceState(projectId.value))

/** 同项目、未归档的工作区，按更新时间倒序 */
const tabs = computed(() =>
  projectState.value.items
    .filter((workspace) => !workspace.archived)
    .slice()
    .sort((a, b) => b.updatedAt.localeCompare(a.updatedAt)),
)
const activeIndex = computed(() => tabs.value.findIndex((workspace) => workspace.id === props.workspaceId))

async function load(): Promise<void> {
  if (stripState.value === 'loading') return
  stripState.value = 'loading'
  if (!store.getWorkspaceById(props.workspaceId)) {
    await store.loadWorkspaceDetail(props.workspaceId)
  }
  if (!projectId.value) {
    stripState.value = 'idle'
    return
  }
  const state = store.getProjectWorkspaceState(projectId.value)
  if (!state.items.length) await store.loadWorkspacesByProject(projectId.value)
  stripState.value = projectState.value.error ? 'error' : 'idle'
}

function updateScrollFlags(): void {
  const el = scrollRef.value
  if (!el) return
  canScrollLeft.value = el.scrollLeft > 2
  canScrollRight.value = el.scrollLeft + el.clientWidth < el.scrollWidth - 2
}

function scrollBy(direction: 1 | -1): void {
  const el = scrollRef.value
  el?.scrollBy?.({ left: direction * el.clientWidth * 0.8, behavior: 'smooth' })
}

async function scrollActiveIntoView(): Promise<void> {
  await nextTick()
  const active = scrollRef.value?.querySelector('[data-active="true"]')
  active?.scrollIntoView?.({ inline: 'nearest', block: 'nearest' })
  updateScrollFlags()
}

function switchWorkspace(id: string): void {
  if (id === props.workspaceId) return
  void router.push(`/workspaces/${id}/session`)
}

/**
 * 在工作区标签上打开受限右键菜单。
 *
 * @param event 浏览器右键事件
 * @param id 被右击的工作区标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function handleContextMenu(event: MouseEvent, id: string): void {
  event.preventDefault()
  emit('contextmenu', { workspaceId: id, x: event.clientX, y: event.clientY })
}

let resizeObserver: ResizeObserver | null = null

watch(() => props.workspaceId, () => { void load() }, { immediate: true })

watch(activeIndex, () => { void scrollActiveIntoView() })

watch(tabs, () => { void scrollActiveIntoView() })

onMounted(() => {
  if (scrollRef.value) {
    if (typeof ResizeObserver !== 'undefined') {
      resizeObserver = new ResizeObserver(updateScrollFlags)
      resizeObserver.observe(scrollRef.value)
    }
    scrollRef.value.addEventListener('scroll', updateScrollFlags, { passive: true })
  }
  void scrollActiveIntoView()
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  scrollRef.value?.removeEventListener('scroll', updateScrollFlags)
})
</script>

<template>
  <nav
    v-if="tabs.length > 0 || stripState === 'loading'"
    class="ws-tab-strip"
    :class="{ 'ws-tab-strip--faded-l': canScrollLeft, 'ws-tab-strip--faded-r': canScrollRight }"
    :aria-label="t('ws.tabSwitchAria')"
    data-testid="workspace-tab-strip"
  >
    <button
      v-if="canScrollLeft"
      class="ws-tab-strip__nav"
      type="button"
      :aria-label="t('ws.scrollLeft')"
      @click="scrollBy(-1)"
    >‹</button>
    <div ref="scrollRef" class="ws-tab-strip__scroll">
      <button
        v-for="workspace in tabs"
        :key="workspace.id"
        class="ws-tab"
        :class="{ 'ws-tab--active': workspace.id === workspaceId }"
        :data-active="workspace.id === workspaceId"
        :data-testid="`workspace-tab-${workspace.id}`"
        type="button"
        :aria-current="workspace.id === workspaceId ? 'page' : undefined"
        :title="`${workspace.name} · ${workspaceStatusLabels[workspace.status]}`"
        @click="switchWorkspace(workspace.id)"
        @contextmenu="handleContextMenu($event, workspace.id)"
      >
        <span class="status-dot" :class="`is-${workspace.status}`" aria-hidden="true"></span>
        <span class="ws-tab__name">{{ workspace.name }}</span>
        <span class="ws-tab__branch">{{ workspace.branch }}</span>
      </button>
    </div>
    <button
      v-if="canScrollRight"
      class="ws-tab-strip__nav"
      type="button"
      :aria-label="t('ws.scrollRight')"
      @click="scrollBy(1)"
    >›</button>
    <RouterLink class="ws-tab-strip__new" to="/workspaces/new" :aria-label="t('ws.newWorkspaceAria')" data-testid="workspace-tab-new">＋</RouterLink>
    <span class="ws-tab-strip__count" aria-hidden="true">{{ activeIndex + 1 }}/{{ tabs.length }}</span>
  </nav>
  <p v-else-if="stripState === 'error'" class="ws-tab-strip__error" role="alert">
    {{ projectState.error }}
    <button type="button" @click="load">{{ t('common.retry') }}</button>
  </p>
</template>

<style lang="scss" scoped>
.ws-tab-strip {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.3rem;
  padding: 0.2rem 0.35rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.ws-tab-strip--faded-l .ws-tab-strip__scroll {
  mask-image: linear-gradient(to right, transparent, #000 1.6rem);
}

.ws-tab-strip--faded-r .ws-tab-strip__scroll {
  mask-image: linear-gradient(to right, #000 calc(100% - 1.6rem), transparent);
}

.ws-tab-strip--faded-l.ws-tab-strip--faded-r .ws-tab-strip__scroll {
  mask-image: linear-gradient(to right, transparent, #000 1.6rem, #000 calc(100% - 1.6rem), transparent);
}

.ws-tab-strip__scroll {
  display: flex;
  flex: 1;
  gap: 0.3rem;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;

  &::-webkit-scrollbar { display: none; }
}

.ws-tab {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  flex: 0 0 auto;
  padding: 0.22rem 0.6rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.72rem;
  font-weight: 700;
  white-space: nowrap;

  &:hover {
    border-color: var(--color-accent-line);
    background: var(--color-accent-soft);
  }
}

.ws-tab--active {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.ws-tab__name {
  max-width: 12rem;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ws-tab__branch {
  max-width: 9rem;
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 0.64rem;
  font-weight: 600;
  overflow-wrap: anywhere;
  text-overflow: ellipsis;
}

.status-dot {
  width: 0.5rem;
  height: 0.5rem;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-text-muted);
}

.status-dot.is-ready { background: var(--color-accent); }
.status-dot.is-running { background: var(--color-warning); box-shadow: 0 0 0 0.2rem var(--color-warning-soft); }
.status-dot.is-paused { background: var(--color-text-muted); }

.ws-tab-strip__nav {
  display: grid;
  width: 1.5rem;
  height: 1.5rem;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.8rem;

  &:hover { border-color: var(--color-accent-line); color: var(--color-accent); }
}

.ws-tab-strip__new {
  display: grid;
  width: 1.5rem;
  height: 1.5rem;
  flex: 0 0 auto;
  place-items: center;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-accent);
  font-size: 0.85rem;
  text-decoration: none;

  &:hover { background: var(--color-accent-soft); }
}

.ws-tab-strip__count {
  flex: 0 0 auto;
  padding-right: 0.2rem;
  color: var(--color-text-muted);
  font-size: 0.62rem;
  font-variant-numeric: tabular-nums;
}

.ws-tab-strip__error {
  margin: 0;
  padding: 0.4rem 0.8rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-lg);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.7rem;

  button {
    margin-left: 0.45rem;
    border: 0;
    background: transparent;
    color: inherit;
    cursor: pointer;
    font: inherit;
    font-weight: 800;
    text-decoration: underline;
  }
}
</style>
