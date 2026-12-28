<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElTag, ElTooltip } from 'element-plus'
import { usePromptStore } from '../stores/prompt.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = defineProps<{ promptId: string; pending: boolean }>()
const store = usePromptStore()
const prompt = computed(() => store.findPrompt(props.promptId))
const emit = defineEmits<{
  edit: [id: string]
  review: [id: string, decision: 'APPROVE' | 'REJECT']
  toggleEnabled: [id: string]
  togglePublication: [id: string]
  delete: [id: string]
  versionHistory: [id: string]
}>()

const reviewLabel = computed(() => prompt.value ? ({ get PENDING() { return t('mk.reviewPending') }, get APPROVED() { return t('mk.reviewApproved') }, get REJECTED() { return t('mk.reviewRejected') } }[prompt.value.reviewStatus]) : '')
const publicationLabel = computed(() => prompt.value?.publicationStatus === 'PUBLIC' ? t('mk.public') : t('mk.offline'))
const canManage = computed(() => prompt.value?.reviewStatus === 'APPROVED')
const canDelete = computed(() => Boolean(prompt.value && !prompt.value.enabled && prompt.value.publicationStatus === 'OFFLINE'))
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
    <ElTooltip :content="prompt.name" :show-after="300" placement="top" :disabled="!prompt.name">
      <h3 class="resource-card__title" :title="prompt.name">{{ prompt.name }}</h3>
    </ElTooltip>
    <p v-if="prompt.description" class="resource-card__description" :title="prompt.description">{{ prompt.description }}</p>
    <pre class="prompt-preview" :title="prompt.preview ?? prompt.content ?? ''" data-testid="prompt-card-preview">{{ prompt.preview ?? prompt.content ?? '' }}</pre>
    <div class="resource-meta"><span>v{{ prompt.version }}</span><span>{{ prompt.enabled ? t('mk.enabledLabel') : t('mk.disabledLabel') }}</span></div>
    <div class="resource-actions">
      <ElButton class="secondary-action" :disabled="pending" data-testid="prompt-edit-button" @click="emit('edit', prompt.id)">{{ t('mk.editModel') }}</ElButton>
      <ElButton class="secondary-action" :disabled="pending" data-testid="prompt-version-history-button" @click="emit('versionHistory', prompt.id)">{{ t('mk.versionRecord') }}</ElButton>
      <template v-if="prompt.reviewStatus === 'PENDING'">
        <ElButton type="primary" :loading="pending" :disabled="pending" data-testid="prompt-approve-button" @click="emit('review', prompt.id, 'APPROVE')">{{ t('mk.approve') }}</ElButton>
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="prompt-reject-button" @click="emit('review', prompt.id, 'REJECT')">{{ t('mk.reject') }}</ElButton>
      </template>
      <template v-else-if="canManage">
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="prompt-toggle-enabled-button" @click="emit('toggleEnabled', prompt.id)">{{ prompt.enabled ? t('mk.disable') : t('mk.enable') }}</ElButton>
        <ElTooltip :content="!prompt.enabled ? t('mk.publishFirst') : ''" :disabled="prompt.enabled && !pending" :show-after="200" placement="top">
          <span class="action-trigger">
            <ElButton class="secondary-action" :loading="pending" :disabled="pending || !prompt.enabled" data-testid="prompt-toggle-publication-button" @click="emit('togglePublication', prompt.id)">{{ prompt.publicationStatus === 'PUBLIC' ? t('mk.unpublish') : t('mk.publish') }}</ElButton>
          </span>
        </ElTooltip>
      </template>
      <ElButton v-if="canDelete" type="danger" plain :loading="pending" :disabled="pending" data-testid="prompt-delete-button" @click="emit('delete', prompt.id)">{{ t('common.delete') }}</ElButton>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.resource-card { display: grid; align-content: start; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.resource-card__top { display: flex; align-items: center; justify-content: space-between; gap: .5rem; }
.resource-card__states { display: flex; flex-wrap: wrap; gap: .35rem; justify-content: flex-end; }
.resource-icon { display: grid; width: 1.8rem; height: 1.8rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); }
.resource-card__title { min-width: 0; margin: .9rem 0 0; overflow: hidden; color: var(--color-text-primary); font-size: .95rem; line-height: 1.5; text-overflow: ellipsis; white-space: nowrap; cursor: default; }
.resource-card__description { display: -webkit-box; overflow: hidden; margin: .35rem 0 0; color: var(--color-text-secondary); font-size: .74rem; line-height: 1.5; overflow-wrap: anywhere; -webkit-box-orient: vertical; -webkit-line-clamp: 2; line-clamp: 2; }
.prompt-preview { display: -webkit-box; height: 5.7rem; margin: .65rem 0 .8rem; padding: .6rem .65rem; overflow: hidden; border-radius: var(--radius-sm); background: var(--color-surface-inset); color: var(--color-text-secondary); font: inherit; font-size: .72rem; line-height: 1.5; overflow-wrap: anywhere; white-space: pre-wrap; word-break: break-word; -webkit-box-orient: vertical; -webkit-line-clamp: 4; line-clamp: 4; }
.resource-meta { display: flex; flex-wrap: wrap; gap: .45rem; margin-top: 1rem; color: var(--color-text-muted); font-size: .65rem; }
.resource-meta span + span::before { margin-right: .45rem; content: '·'; }
.resource-actions { display: flex; flex-wrap: wrap; gap: .45rem; margin-top: 1.1rem; padding-top: .85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button) { flex: 1 1 auto; min-height: 2.2rem; margin-left: 0; padding: 0 .6rem; border-radius: var(--radius-sm); font-size: .68rem; font-weight: 800; }
.resource-actions .action-trigger { display: inline-flex; flex: 1 1 auto; }
.resource-actions .action-trigger :deep(.el-button) { width: 100%; }
.resource-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.resource-actions :deep(.el-button.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
.resource-actions :deep(.el-button.is-disabled:not(.is-loading)),
.resource-actions :deep(.el-button.is-disabled:not(.is-loading):hover),
.resource-actions :deep(.el-button.is-disabled:not(.is-loading):focus) { border-color: var(--color-border); background: var(--color-fill); color: var(--color-text-muted); cursor: not-allowed; opacity: .75; }
</style>
