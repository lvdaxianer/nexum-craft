<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { ElButton, ElDrawer, ElEmpty, ElTag } from 'element-plus'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { usePromptStore } from '../stores/prompt.store'

const props = defineProps<{ open: boolean; promptId: string | null }>()
const emit = defineEmits<{ close: [] }>()
const store = usePromptStore()
const view = shallowRef<'list' | 'detail'>('list')
const selectedVersion = shallowRef<number | null>(null)
const versionState = computed(() => props.promptId ? store.versionStates[props.promptId] : undefined)
const prompt = computed(() => props.promptId ? store.findPrompt(props.promptId) : undefined)
const detailBusy = computed(() => Boolean(versionState.value?.detailLoading))

watch(() => [props.open, props.promptId] as const, ([open, id]) => {
  if (!open || !id) return
  view.value = 'list'
  selectedVersion.value = null
  void store.loadPromptVersions(id)
}, { immediate: true })

function close(): void {
  if (detailBusy.value) return
  view.value = 'list'
  selectedVersion.value = null
  emit('close')
}

async function openDetail(version: number): Promise<void> {
  if (!props.promptId || detailBusy.value) return
  selectedVersion.value = version
  view.value = 'detail'
  await store.loadPromptVersion(props.promptId, version)
}

function backToList(): void {
  if (!detailBusy.value) view.value = 'list'
}

function retryList(): void {
  if (props.promptId) void store.loadPromptVersions(props.promptId)
}

function retryDetail(): void {
  if (props.promptId && selectedVersion.value != null) void store.loadPromptVersion(props.promptId, selectedVersion.value)
}

function formatVersionDate(value: string): string {
  return new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}
</script>

<template>
  <ElDrawer
    data-testid="prompt-version-history-drawer"
    class="prompt-version-drawer"
    :model-value="open"
    size="min(100%, 40rem)"
    :show-close="false"
    :close-on-press-escape="!detailBusy"
    @close="close"
  >
    <template #header>
      <div class="version-drawer__heading">
        <div>
          <span class="resource-kicker">PROMPT VERSION HISTORY</span>
          <h3>{{ view === 'list' ? '版本历史' : '版本详情' }}</h3>
        </div>
        <div class="version-drawer__heading-side">
          <span v-if="versionState && view === 'list'" class="version-drawer__count">{{ versionState.total }} 个版本</span>
          <ElButton text aria-label="关闭版本历史" :disabled="detailBusy" @click="close">×</ElButton>
        </div>
      </div>
    </template>

    <div v-if="prompt" class="version-drawer__target">
      <span class="version-drawer__target-badge" aria-hidden="true">PROMPT</span>
      <strong>{{ prompt.name }}</strong>
    </div>

    <template v-if="view === 'list'">
      <p v-if="versionState?.error" class="state-error" role="alert">{{ versionState.error }} <ElButton text @click="retryList">重试</ElButton></p>
      <ListSkeleton v-else-if="versionState?.loading && !versionState.items.length" variant="row" :count="3" />
      <ListEmpty v-else-if="!versionState?.items.length" title="暂无版本记录" description="发布或保存 Prompt 后，可以在这里查看历史快照。" />
      <div v-else class="version-list" aria-label="Prompt 版本列表">
        <ElButton
          v-for="item in versionState.items"
          :key="item.id"
          text
          class="version-row"
          :class="{ 'version-row--current': item.current }"
          :data-testid="`prompt-version-row-v${item.version}`"
          :disabled="detailBusy"
          @click="openDetail(item.version)"
        >
          <span class="version-row__version"><strong>v{{ item.version }}</strong><ElTag v-if="item.current" size="small" type="success">当前</ElTag></span>
          <span class="version-row__meta"><span>创建于 {{ formatVersionDate(item.createdAt) }}</span><span>查看只读详情</span></span>
          <span class="version-row__arrow" aria-hidden="true">›</span>
        </ElButton>
      </div>
    </template>

    <template v-else>
      <ElButton text data-testid="prompt-version-back" :disabled="detailBusy" @click="backToList">‹ 返回版本列表</ElButton>
      <p v-if="versionState?.detailError" class="state-error" role="alert">{{ versionState.detailError }} <ElButton text @click="retryDetail">重试</ElButton></p>
      <ListSkeleton v-else-if="detailBusy" variant="row" :count="3" />
      <div v-else-if="versionState?.detail" data-testid="prompt-version-detail" class="version-detail">
        <div class="version-detail__heading">
          <div><span class="resource-kicker">PROMPT SNAPSHOT</span><h4>v{{ versionState.detail.version }}</h4></div>
          <ElTag v-if="versionState.detail.current" type="success">当前版本</ElTag>
        </div>
        <p class="version-detail__meta">创建于 {{ formatVersionDate(versionState.detail.createdAt) }}</p>
        <pre class="version-detail__content">{{ versionState.detail.content }}</pre>
      </div>
      <ElEmpty v-else description="暂无版本详情" />
    </template>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.prompt-version-drawer :deep(.el-drawer) { border-left: 1px solid var(--color-border-strong); background: var(--color-surface); box-shadow: var(--shadow-xl); }
.prompt-version-drawer :deep(.el-drawer__header) { margin: 0; padding: 1.15rem 1.35rem .9rem; border-bottom: 1px solid var(--color-border); color: inherit; }
.prompt-version-drawer :deep(.el-drawer__body) { padding: 1rem 1.35rem 1.35rem; }
.version-drawer__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; width: 100%; }
.version-drawer__heading h3 { margin: .35rem 0 0; color: var(--color-text-primary); font-size: 1.15rem; }
.version-drawer__heading-side { display: flex; align-items: center; gap: .7rem; }
.version-drawer__heading-side :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.version-drawer__count { color: var(--color-text-muted); font-size: .72rem; white-space: nowrap; }
.resource-kicker { color: var(--color-accent); font-size: .65rem; font-weight: 800; letter-spacing: .12em; }
.version-drawer__target { display: flex; align-items: center; gap: .6rem; margin-bottom: 1rem; padding: .6rem .7rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.version-drawer__target-badge { padding: .25rem .45rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: .56rem; font-weight: 800; letter-spacing: .04em; }
.version-drawer__target strong { overflow: hidden; color: var(--color-text-primary); font-size: .82rem; text-overflow: ellipsis; white-space: nowrap; }
.version-list { display: grid; gap: .6rem; }
.version-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: .9rem; width: 100%; min-height: 4.1rem; padding: .8rem .9rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); text-align: left; }
.version-row:hover:not(.is-disabled), .version-row:focus-visible:not(.is-disabled) { border-color: var(--color-accent); background: var(--color-accent-soft); }
.version-row--current { border-color: var(--color-accent-line); background: linear-gradient(100deg, var(--color-accent-soft), transparent 60%), var(--color-surface); }
.version-row__version { display: grid; justify-items: center; gap: .3rem; min-width: 2.8rem; }
.version-row__version strong { color: var(--color-text-primary); font-size: 1rem; }
.version-row__meta { display: grid; min-width: 0; gap: .25rem; color: var(--color-text-muted); font-size: .7rem; }
.version-row__meta span { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.version-row__arrow { color: var(--color-accent); font-size: 1.35rem; }
.state-error { margin: 0; color: var(--color-danger); font-size: .78rem; }
.state-error :deep(.el-button) { color: var(--color-danger); }
.version-detail { display: grid; gap: .8rem; margin-top: .8rem; }
.version-detail__heading { display: flex; align-items: start; justify-content: space-between; gap: .8rem; }
.version-detail__heading h4 { margin: .35rem 0 0; color: var(--color-text-primary); font-size: 1.25rem; }
.version-detail__meta { margin: 0; color: var(--color-text-muted); font-size: .72rem; }
.version-detail__content { min-height: 14rem; margin: 0; padding: .9rem; overflow: auto; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); color: var(--color-text-secondary); font: inherit; font-size: .78rem; line-height: 1.65; white-space: pre-wrap; overflow-wrap: anywhere; }
@media (max-width: 40rem) { .version-row { grid-template-columns: auto minmax(0, 1fr); } .version-row__arrow { grid-column: 1 / -1; display: none; } }
</style>
