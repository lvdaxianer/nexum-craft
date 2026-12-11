<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElCard, ElTag, ElTooltip } from 'element-plus'
import { useScenarioTemplateStore } from '../stores/scenario-template.store'

const props = defineProps<{ templateId: string; pending: boolean }>()
const store = useScenarioTemplateStore()
const template = computed(() => store.findTemplate(props.templateId))
const emit = defineEmits<{
  edit: [id: string]
  review: [id: string, decision: 'APPROVE' | 'REJECT']
  toggleEnabled: [id: string]
  togglePublication: [id: string]
  delete: [id: string]
  versionHistory: [id: string]
}>()

const reviewLabel = computed(() => template.value ? ({ PENDING: '待审核', APPROVED: '已审核', REJECTED: '已驳回' }[template.value.reviewStatus]) : '')
const publicationLabel = computed(() => template.value?.publicationStatus === 'PUBLIC' ? '已发布' : '未发布')
const unavailableLabel = computed(() => template.value?.unavailableReason === 'PROMPT_UNAVAILABLE'
  ? '关联 Prompt 当前不可用'
  : template.value?.unavailableReason === 'SKILL_DISABLED' ? '关联 Skill 当前不可用' : template.value?.unavailableReason ?? '')
const canManage = computed(() => template.value?.reviewStatus === 'APPROVED')
const canDelete = computed(() => Boolean(template.value && !template.value.enabled && template.value.publicationStatus === 'OFFLINE'))
</script>

<template>
  <ElCard v-if="template" class="scenario-template-card" :data-testid="`scenario-template-card-${template.id}`" shadow="never">
    <div class="scenario-template-card__top">
      <span class="scenario-template-card__icon" aria-hidden="true">{{ template.icon || '✦' }}</span>
      <div class="scenario-template-card__states">
        <ElTag size="small" :type="template.reviewStatus === 'REJECTED' ? 'danger' : template.reviewStatus === 'PENDING' ? 'warning' : 'success'">{{ reviewLabel }}</ElTag>
        <ElTag size="small" :type="template.publicationStatus === 'PUBLIC' ? 'success' : 'info'">{{ publicationLabel }}</ElTag>
      </div>
    </div>
    <ElTooltip :content="template.name" :show-after="300" placement="top">
      <h3 class="scenario-template-card__title" :title="template.name">{{ template.name }}</h3>
    </ElTooltip>
    <p class="scenario-template-card__description" :title="template.description">{{ template.description || '暂无描述' }}</p>
    <div class="scenario-template-card__summary">
      <span>Prompt v{{ template.promptVersion }}</span>
      <span>{{ template.skills.length }} 个 Skill</span>
      <span>{{ template.enabled ? '已启用' : '已停用' }}</span>
      <span v-if="template.publishedVersion > 0">当前版本 v{{ template.publishedVersion }}</span>
    </div>
    <p v-if="!template.available && unavailableLabel" class="scenario-template-card__unavailable" role="status">{{ unavailableLabel }}</p>
    <div class="scenario-template-card__actions">
      <ElButton class="secondary-action" :disabled="pending" data-testid="scenario-template-edit-button" @click="emit('edit', template.id)">编辑</ElButton>
      <ElButton v-if="template.publishedVersion > 0" class="secondary-action" :disabled="pending" data-testid="scenario-template-version-history-button" @click="emit('versionHistory', template.id)">版本记录</ElButton>
      <template v-if="template.reviewStatus === 'PENDING'">
        <ElButton type="primary" :loading="pending" :disabled="pending" data-testid="scenario-template-approve-button" @click="emit('review', template.id, 'APPROVE')">通过审核</ElButton>
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="scenario-template-reject-button" @click="emit('review', template.id, 'REJECT')">驳回</ElButton>
      </template>
      <template v-else-if="canManage">
        <ElButton class="secondary-action" :loading="pending" :disabled="pending" data-testid="scenario-template-toggle-enabled-button" @click="emit('toggleEnabled', template.id)">{{ template.enabled ? '停用' : '启用' }}</ElButton>
        <ElTooltip :content="!template.enabled ? '请先启用后再发布' : ''" :disabled="template.enabled && !pending" :show-after="200" placement="top">
          <span class="action-trigger">
            <ElButton class="secondary-action" :loading="pending" :disabled="pending || !template.enabled" data-testid="scenario-template-toggle-publication-button" @click="emit('togglePublication', template.id)">{{ template.publicationStatus === 'PUBLIC' ? '下线' : '发布' }}</ElButton>
          </span>
        </ElTooltip>
      </template>
      <ElButton v-if="canDelete" type="danger" plain :loading="pending" :disabled="pending" data-testid="scenario-template-delete-button" @click="emit('delete', template.id)">删除</ElButton>
    </div>
  </ElCard>
</template>

<style lang="scss" scoped>
.scenario-template-card { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.scenario-template-card :deep(.el-card__body) { display: grid; align-content: start; gap: .75rem; padding: 1.1rem; }
.scenario-template-card__top { display: flex; align-items: center; justify-content: space-between; gap: .5rem; }
.scenario-template-card__icon { display: grid; width: 1.8rem; height: 1.8rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); }
.scenario-template-card__states { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: .35rem; }
.scenario-template-card__title { min-width: 0; margin: .1rem 0 0; overflow: hidden; color: var(--color-text-primary); font-size: .95rem; line-height: 1.5; text-overflow: ellipsis; white-space: nowrap; }
.scenario-template-card__description { display: -webkit-box; min-height: 2.2rem; margin: 0; overflow: hidden; color: var(--color-text-secondary); font-size: .74rem; line-height: 1.5; overflow-wrap: anywhere; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.scenario-template-card__summary { display: flex; flex-wrap: wrap; gap: .45rem; color: var(--color-text-muted); font-size: .68rem; }
.scenario-template-card__summary span + span::before { margin-right: .45rem; content: '·'; }
.scenario-template-card__unavailable { margin: 0; color: var(--color-danger); font-size: .72rem; }
.scenario-template-card__actions { display: flex; flex-wrap: wrap; gap: .45rem; margin-top: .25rem; padding-top: .85rem; border-top: 1px solid var(--color-border); }
.scenario-template-card__actions :deep(.el-button) { flex: 1 1 auto; min-height: 2.2rem; margin-left: 0; padding: 0 .6rem; border-radius: var(--radius-sm); font-size: .68rem; font-weight: 800; }
.scenario-template-card__actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.scenario-template-card__actions :deep(.el-button.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
.action-trigger { display: inline-flex; flex: 1 1 auto; }
.action-trigger :deep(.el-button) { width: 100%; }
</style>
