<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import { beginGlobalLoading } from '@/components/feedback/global-loading'
import { useMarketplaceStore } from '../stores/marketplace.store'

const store = useMarketplaceStore()
const { skillState } = storeToRefs(store)
const selectedProjectId = shallowRef('project-nexum')
const pendingId = shallowRef<string | null>(null)
const confirmSkillId = shallowRef<string | null>(null)
const confirmSkillReference = shallowRef<HTMLElement | null>(null)
const publishError = shallowRef('')
const notice = shallowRef('')
const confirmSkill = computed(() => skillState.value.find((skill) => skill.id === confirmSkillId.value))

function delay(milliseconds: number) { return new Promise((resolve) => window.setTimeout(resolve, milliseconds)) }

async function referenceSkill(id: string) {
  pendingId.value = id
  const stopGlobalLoading = beginGlobalLoading()
  try {
    await delay(220)
    store.referenceSkill(id, selectedProjectId.value)
    notice.value = 'Skill 已引用到当前项目'
  } catch (error) {
    notice.value = error instanceof Error ? error.message : 'Skill 引用失败，请重试。'
  } finally {
    pendingId.value = null
    stopGlobalLoading()
  }
}

function requestPublish(id: string, event: MouseEvent) {
  publishError.value = ''
  confirmSkillId.value = id
  confirmSkillReference.value = event.currentTarget as HTMLElement
}

function closePublishConfirm(): void {
  confirmSkillId.value = null
  confirmSkillReference.value = null
}

async function publishSkill() {
  if (!confirmSkill.value) return
  pendingId.value = confirmSkill.value.id
  const stopGlobalLoading = beginGlobalLoading()
  try {
    await delay(280)
    store.setSkillPublic(confirmSkill.value.id, true)
    closePublishConfirm()
    notice.value = 'Skill 已设为公共 Skill'
  } catch (error) {
    publishError.value = error instanceof Error ? error.message : 'Skill 发布失败，请重试。'
    notice.value = error instanceof Error ? error.message : 'Skill 发布失败，请重试。'
  } finally {
    pendingId.value = null
    stopGlobalLoading()
  }
}
</script>

<template>
  <section class="resource-view">
    <div class="resource-view__heading"><div><span class="resource-kicker">SKILL MARKETPLACE</span><h2>公共 Skill</h2><p>平台管理员发布公共能力，项目可以按需引用。</p></div><label class="project-scope">当前项目<select v-model="selectedProjectId"><option value="project-nexum">Nexum Craft 平台</option><option value="project-payment">支付流程探索</option></select></label></div>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p>
    <div class="resource-grid">
      <article v-for="skill in skillState" :key="skill.id" class="resource-card">
        <div class="resource-card__top"><span class="resource-icon">✦</span><span class="scope-badge" :class="{ 'is-private': !skill.public }">{{ skill.public ? '公共 Skill' : '项目 Skill' }}</span></div>
        <h3>{{ skill.name }}</h3><p>{{ skill.description }}</p>
        <div class="tag-list"><span v-for="tag in skill.tags" :key="tag">#{{ tag }}</span></div>
        <div class="resource-meta"><span>{{ skill.version }}</span><span>{{ skill.installs }} 次引用</span><span>{{ skill.publisher }}</span></div>
        <div class="resource-actions"><ElButton type="primary" :loading="pendingId === skill.id" :disabled="pendingId === skill.id || skill.referencedProjectIds.includes(selectedProjectId)" @click="referenceSkill(skill.id)">{{ skill.referencedProjectIds.includes(selectedProjectId) ? '当前项目已引用' : '引用到项目' }}</ElButton><ElButton v-if="!skill.public" class="secondary-action" :disabled="pendingId === skill.id" @click="requestPublish(skill.id, $event)">设为公共 Skill</ElButton></div>
      </article>
    </div>
    <ActionConfirmPopover :open="Boolean(confirmSkill)" :reference="confirmSkillReference" title="发布为公共 Skill？" description="发布后所有项目都可以引用此能力，后续变更也会影响公共目录。" :error="publishError" :submitting="pendingId === confirmSkillId" @close="closePublishConfirm" @confirm="publishSkill" />
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.resource-kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.resource-view h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -0.04em; }
.resource-view__heading p { margin: 0.45rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; }
.project-scope { display: grid; gap: 0.35rem; color: var(--color-text-muted); font-size: 0.67rem; }
.project-scope select { min-width: 12rem; padding: 0.55rem 0.65rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-text-primary); }
.notice { margin: 0; padding: 0.65rem 0.8rem; border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.72rem; }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15rem, 18rem)); gap: 0.75rem; }
.resource-card { display: grid; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.resource-card__top { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
.resource-icon { display: grid; place-items: center; width: 1.8rem; height: 1.8rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); }
.scope-badge, .tag-list span { padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.62rem; }
.scope-badge.is-private { background: var(--color-cool-soft); color: var(--color-cool); }
.resource-card h3 { margin: 1.25rem 0 0; color: var(--color-text-primary); font-size: 1rem; }
.resource-card p { min-height: 3.2rem; margin: 0.5rem 0 0.8rem; color: var(--color-text-secondary); font-size: 0.76rem; line-height: 1.6; }
.tag-list { display: flex; flex-wrap: wrap; gap: 0.35rem; }
.tag-list span { background: var(--color-fill); color: var(--color-text-muted); }
.resource-meta { display: flex; flex-wrap: wrap; gap: 0.45rem; margin-top: 1rem; color: var(--color-text-muted); font-size: 0.65rem; }
.resource-meta span + span::before { margin-right: 0.45rem; content: '·'; }
.resource-actions { display: flex; flex-wrap: wrap; gap: 0.45rem; margin-top: 1.1rem; padding-top: 0.85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button) { min-height: 2.2rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.resource-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.resource-actions :deep(.el-button:disabled) { cursor: wait; opacity: 0.55; }
.resource-actions :deep(.el-button.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .project-scope select { width: 100%; } .resource-grid { grid-template-columns: 1fr; } }
</style>
