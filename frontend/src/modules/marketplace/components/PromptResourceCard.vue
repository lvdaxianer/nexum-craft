<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElTag } from 'element-plus'
import { usePromptStore } from '../stores/prompt.store'

const props = defineProps<{ promptId: string; pending: boolean }>()
const store = usePromptStore()
const prompt = computed(() => store.findPrompt(props.promptId))
const emit = defineEmits<{
  edit: [id: string]
  review: [id: string, decision: 'APPROVE' | 'REJECT']
  toggleEnabled: [id: string]
  togglePublication: [id: string]
}>()

const reviewLabel = computed(() => prompt.value ? ({ PENDING: '待审核', APPROVED: '已审核', REJECTED: '已驳回' }[prompt.value.reviewStatus]) : '')
const publicationLabel = computed(() => prompt.value?.publicationStatus === 'PUBLIC' ? '已发布' : '未发布')
const canManage = computed(() => prompt.value?.reviewStatus === 'APPROVED')
</script>

<template>
  <article v-if="prompt" class="resource-card" :data-testid="`prompt-card-${prompt.id}`">
    <div class="resource-card__top">
      <span class="resource-icon" aria-hidden="true">✧</span>
      <div class="resource-card__states">
        <ElTag size="small" :type="prompt.reviewStatus === 'REJECTED' ? 'danger' : prompt.reviewStatus === 'PENDING' ? 'warning' : 'success'">{{ reviewLabel }}</ElTag>
        <ElTag size="small" :type="prompt.publicationStatus === 'PUBLIC' ? 'success' : 'info'">{{ publicationLabel }}</ElTag>
      </div>
    </div>
    <h3>{{ prompt.name }}</h3>
    <p>{{ prompt.description || '暂无描述' }}</p>
    <pre class="prompt-preview">{{ prompt.content }}</pre>
    <div class="tag-list">
      <span v-for="tag in prompt.tags" :key="tag">#{{ tag }}</span>
      <span v-if="prompt.tags.length === 0">未设置标签</span>
    </div>
    <div class="resource-meta"><span>v{{ prompt.version }}</span><span>{{ prompt.enabled ? '已启用' : '已停用' }}</span></div>
    <p v-if="prompt.reviewComment" class="review-comment">审核意见：{{ prompt.reviewComment }}</p>
    <div class="resource-actions">
      <ElButton class="secondary-action" :disabled="pending" data-testid="prompt-edit-button" @click="emit('edit', prompt.id)">编辑</ElButton>
      <template v-if="prompt.reviewStatus === 'PENDING'">
        <ElButton type="primary" :loading="pending" :disabled="pending" data-testid="prompt-approve-button" @click="emit('review', prompt.id, 'APPROVE')">通过审核</ElButton>
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="prompt-reject-button" @click="emit('review', prompt.id, 'REJECT')">驳回</ElButton>
      </template>
      <template v-else-if="canManage">
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="prompt-toggle-enabled-button" @click="emit('toggleEnabled', prompt.id)">{{ prompt.enabled ? '停用' : '启用' }}</ElButton>
        <ElButton class="secondary-action" :loading="pending" :disabled="pending || !prompt.enabled" data-testid="prompt-toggle-publication-button" @click="emit('togglePublication', prompt.id)">{{ prompt.publicationStatus === 'PUBLIC' ? '下线' : '发布' }}</ElButton>
      </template>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.resource-card { display: grid; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.resource-card__top { display: flex; align-items: center; justify-content: space-between; gap: .5rem; }
.resource-card__states { display: flex; flex-wrap: wrap; gap: .35rem; justify-content: flex-end; }
.resource-icon { display: grid; width: 1.8rem; height: 1.8rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); }
.resource-card h3 { margin: 1.25rem 0 0; color: var(--color-text-primary); font-size: 1rem; }
.resource-card p { min-height: 2.4rem; margin: .5rem 0 .8rem; color: var(--color-text-secondary); font-size: .76rem; line-height: 1.6; }
.prompt-preview { min-height: 4.5rem; margin: 0 0 .8rem; padding: .65rem; overflow: hidden; border-radius: var(--radius-sm); background: var(--color-surface-inset); color: var(--color-text-secondary); font: inherit; font-size: .7rem; line-height: 1.5; white-space: pre-wrap; }
.tag-list { display: flex; flex-wrap: wrap; gap: .35rem; }
.tag-list span { padding: .25rem .45rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-size: .62rem; }
.resource-meta { display: flex; flex-wrap: wrap; gap: .45rem; margin-top: 1rem; color: var(--color-text-muted); font-size: .65rem; }
.resource-meta span + span::before { margin-right: .45rem; content: '·'; }
.resource-card .review-comment { min-height: 0; margin-top: .7rem; padding: .55rem; border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: .7rem; }
.resource-actions { display: flex; flex-wrap: wrap; gap: .45rem; margin-top: 1.1rem; padding-top: .85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button) { flex: 1 1 auto; min-height: 2.2rem; margin-left: 0; padding: 0 .6rem; border-radius: var(--radius-sm); font-size: .68rem; font-weight: 800; }
.resource-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.resource-actions :deep(.el-button.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
</style>
