<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElTag } from 'element-plus'
import { useMarketplaceStore } from '../stores/marketplace.store'
import type { SkillReviewDecision } from '../skill.types'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = defineProps<{ skillId: string; pendingTab: boolean }>()
const emit = defineEmits<{
  review: [id: string, decision: SkillReviewDecision]
  delete: [id: string]
  versionHistory: [id: string]
  toggleEnabled: [id: string]
  togglePublication: [id: string]
  toggleGlobal: [id: string]
  togglePersonal: [id: string]
}>()

const store = useMarketplaceStore()
const skill = computed(() => store.findSkill(props.skillId))
const pending = computed(() => Boolean(store.skillPendingActions[props.skillId]))
const canManageState = computed(() => skill.value?.reviewStatus === 'APPROVED')
const canReferenceGlobal = computed(() => canManageState.value && skill.value?.enabled && skill.value?.current)
const canDelete = computed(() => skill.value && !skill.value.enabled && skill.value.publicationStatus === 'OFFLINE')
const inPersonalLibrary = computed(() => skill.value ? store.isSkillInPersonalLibrary(skill.value.id) : false)

function formatFileSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}
</script>

<template>
  <article v-if="skill" class="resource-card" :data-testid="`skill-card-${skill.id}`">
    <div class="resource-card__top">
      <span class="resource-icon" aria-hidden="true">✦</span>
      <h3 class="resource-card__title" :title="skill.name">{{ skill.name }}</h3>
    </div>
    <div class="resource-card__states" :aria-label="t('mk.skillStatesAria')">
      <ElTag size="small" :type="skill.reviewStatus === 'REJECTED' ? 'danger' : pendingTab ? 'warning' : 'success'">
        {{ pendingTab ? t('mk.reviewPending') : skill.reviewStatus === 'REJECTED' ? t('mk.reviewRejected') : t('mk.reviewApproved') }}
      </ElTag>
      <ElTag v-if="!pendingTab" size="small" :type="skill.enabled ? 'success' : 'info'" effect="plain" data-testid="skill-enabled-status">
        {{ skill.enabled ? t('mk.enabledLabel') : t('mk.disabledLabel') }}
      </ElTag>
      <ElTag
        size="small"
        :type="skill.publicationStatus === 'PUBLIC' ? 'success' : 'info'"
        data-testid="skill-publication-status"
      >
        <span class="publication-dot" aria-hidden="true" />{{ skill.publicationStatus === 'PUBLIC' ? t('mk.public') : t('mk.offline') }}
      </ElTag>
      <ElTag v-if="skill.globalReferenced" size="small" type="warning" data-testid="skill-global-status">
        {{ t('mk.runtimeGlobal') }}
      </ElTag>
    </div>
    <p class="resource-card__description" :title="skill.description" data-testid="skill-description-preview">{{ skill.description || t('pj.noDescription') }}</p>
    <div class="tag-list">
      <span v-for="tag in skill.tags" :key="tag">#{{ tag }}</span>
      <span v-if="skill.tags.length === 0">{{ t('mk.noTags') }}</span>
    </div>
    <div class="resource-meta">
      <span>v{{ skill.version }}</span>
      <span>{{ formatFileSize(skill.fileSize) }}</span>
      <span class="resource-meta__file" :title="skill.originalFilename">{{ skill.originalFilename }}</span>
    </div>
    <p v-if="skill.reviewComment" class="review-comment">{{ t('mk.reviewCommentPrefix') }}{{ skill.reviewComment }}</p>
    <div class="resource-actions">
      <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="skill-version-history-button" @click="emit('versionHistory', skill.id)">{{ t('mk.versionHistory') }}</ElButton>
      <template v-if="pendingTab">
        <ElButton type="primary" :loading="pending" :disabled="pending" data-testid="skill-approve-button" @click="emit('review', skill.id, 'APPROVE')">{{ t('mk.approve') }}</ElButton>
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="skill-reject-button" @click="emit('review', skill.id, 'REJECT')">{{ t('mk.reject') }}</ElButton>
      </template>
      <template v-else-if="canManageState">
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="skill-toggle-enabled-button" @click="emit('toggleEnabled', skill.id)">{{ skill.enabled ? t('mk.disable') : t('mk.enable') }}</ElButton>
        <ElButton v-if="skill.enabled || skill.publicationStatus === 'PUBLIC'" class="secondary-action" :loading="pending" :disabled="pending || !skill.enabled" data-testid="skill-toggle-publication-button" @click="emit('togglePublication', skill.id)">{{ skill.publicationStatus === 'PUBLIC' ? t('mk.unpublish') : t('mk.publish') }}</ElButton>
        <ElButton v-if="canReferenceGlobal" class="secondary-action" :loading="pending" :disabled="pending" data-testid="skill-toggle-global-button" @click="emit('toggleGlobal', skill.id)">{{ skill.globalReferenced ? t('mk.toggleGlobalOff') : t('mk.toggleGlobalOn') }}</ElButton>
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="skill-toggle-personal-button" @click="emit('togglePersonal', skill.id)">{{ inPersonalLibrary ? t('mk.removeFromPersonal') : t('mk.addToPersonal') }}</ElButton>
      </template>
      <ElButton v-if="canDelete" type="danger" plain :loading="pending" :disabled="pending" data-testid="skill-delete-button" @click="emit('delete', skill.id)">{{ t('common.delete') }}</ElButton>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.resource-card { display: grid; align-content: start; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.resource-card__top { display: flex; align-items: center; gap: 0.6rem; min-width: 0; }
.resource-card__states { display: flex; flex-wrap: wrap; gap: 0.3rem; margin-top: 0.65rem; }
.resource-card__states :deep(.el-tag) { height: 1.35rem; padding: 0 0.45rem; border-radius: var(--radius-sm); font-size: 0.64rem; font-weight: 700; }
.publication-dot { display: inline-block; width: 0.35rem; height: 0.35rem; margin-right: 0.25rem; border-radius: 50%; background: currentcolor; vertical-align: middle; }
.resource-icon { display: grid; flex-shrink: 0; place-items: center; width: 2rem; height: 2rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); }
.resource-card__title { min-width: 0; margin: 0; overflow: hidden; color: var(--color-text-primary); font-size: 0.95rem; line-height: 1.4; text-overflow: ellipsis; white-space: nowrap; }
.resource-card__description { display: -webkit-box; height: 3.65rem; margin: 0.65rem 0; overflow: hidden; color: var(--color-text-secondary); font-size: 0.76rem; line-height: 1.6; overflow-wrap: anywhere; -webkit-box-orient: vertical; -webkit-line-clamp: 3; line-clamp: 3; }
.resource-card .review-comment { min-height: 0; margin-top: 0.7rem; padding: 0.55rem; border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.7rem; }
.tag-list { display: flex; flex-wrap: nowrap; gap: 0.35rem; min-height: 1.4rem; overflow: hidden; }
.tag-list span { flex-shrink: 0; max-width: 100%; overflow: hidden; padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-size: 0.62rem; text-overflow: ellipsis; white-space: nowrap; }
.resource-meta { display: flex; flex-wrap: nowrap; gap: 0.45rem; min-width: 0; margin-top: 0.85rem; overflow: hidden; color: var(--color-text-muted); font-size: 0.65rem; white-space: nowrap; }
.resource-meta span { flex-shrink: 0; }
.resource-meta span + span::before { margin-right: 0.45rem; content: '·'; }
.resource-meta .resource-meta__file { min-width: 0; flex-shrink: 1; overflow: hidden; text-overflow: ellipsis; }
.resource-actions { display: flex; flex-wrap: wrap; gap: 0.45rem; margin-top: 1.1rem; padding-top: 0.85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button) { flex: 1 1 auto; min-height: 2.2rem; margin-left: 0; padding: 0 0.6rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.resource-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.resource-actions :deep(.el-button:disabled) { cursor: wait; opacity: 0.55; }
.resource-actions :deep(.el-button.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
.resource-actions :deep(.el-button--danger) { color: var(--color-danger); }
</style>
