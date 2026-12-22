<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import { ElButton, ElEmpty, ElMessage, ElMessageBox, ElTag } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import SkillUploadDialog from './SkillUploadDialog.vue'
import { useMarketplaceStore } from '../stores/marketplace.store'
import { useI18n } from '@/i18n'
import { notifyError } from '@/utils/notify'

const { t } = useI18n()
const router = useRouter()
const store = useMarketplaceStore()
const { personalSkills, personalSkillsError, personalSkillsLoading, personalSyncState, personalUploadPending } = storeToRefs(store)
const uploadOpen = shallowRef(false)
const uploadError = shallowRef('')

const syncLabel = computed(() => personalSyncState.value === 'synced'
  ? t('mk.personalSynced')
  : personalSyncState.value === 'stale' ? t('mk.personalSyncPending') : t('mk.personalNotSynced'))

onMounted(() => { void store.loadPersonalSkills() })

function goToPublicMarketplace(): void {
  void router.push('/marketplace/skill')
}

async function uploadPersonalSkill(input: { file: File }): Promise<void> {
  uploadError.value = ''
  try {
    const records = await store.uploadPersonalSkill(input)
    uploadOpen.value = false
    ElMessage.success(t('mk.personalUploadSuccess', { count: records.length }))
  } catch (error) {
    uploadError.value = error instanceof Error ? error.message : t('mk.personalUploadFailed')
  }
}

async function removePublicSkill(id: string, name: string): Promise<void> {
  try {
    await ElMessageBox.confirm(t('mk.removeFromPersonalConfirm', { name }), t('mk.removeFromPersonalTitle'), {
      type: 'warning', confirmButtonText: t('mk.removeFromPersonal'), cancelButtonText: t('common.cancel'),
    })
    await store.removeSkillFromPersonalLibrary(id)
    ElMessage.success(t('mk.removeFromPersonalSuccess'))
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    notifyError(error instanceof Error ? error.message : t('mk.removeFromPersonalFailed'))
  }
}
</script>

<template>
  <section class="personal-panel" data-testid="my-skills-panel" aria-labelledby="my-skills-title">
    <div class="personal-panel__heading">
      <div>
        <span class="personal-panel__kicker">PERSONAL LIBRARY</span>
        <h3 id="my-skills-title">{{ t('mk.mySkillsTitle') }}</h3>
        <p>{{ t('mk.mySkillsDesc') }}</p>
      </div>
      <div class="personal-panel__actions">
        <ElTag :type="personalSyncState === 'synced' ? 'success' : 'warning'" effect="plain" data-testid="personal-sync-status">{{ syncLabel }}</ElTag>
        <ElButton data-testid="browse-public-skills" @click="goToPublicMarketplace">{{ t('mk.browsePublicSkills') }}</ElButton>
        <ElButton type="primary" data-testid="personal-skill-upload-button" @click="uploadOpen = true">{{ t('mk.uploadPersonal') }}</ElButton>
      </div>
    </div>

    <p v-if="personalSkillsError" class="personal-panel__error" role="alert">
      {{ personalSkillsError }}
      <ElButton text @click="store.loadPersonalSkills()">{{ t('common.retry') }}</ElButton>
    </p>
    <ListSkeleton v-else-if="personalSkillsLoading && personalSkills.length === 0" variant="row" :count="3" />
    <ElEmpty v-else-if="personalSkills.length === 0" :description="t('mk.mySkillsEmpty')">
      <ElButton type="primary" plain @click="uploadOpen = true">{{ t('mk.uploadPersonal') }}</ElButton>
      <ElButton plain data-testid="empty-browse-public-skills" @click="goToPublicMarketplace">{{ t('mk.browsePublicSkills') }}</ElButton>
    </ElEmpty>
    <div v-else class="personal-grid">
      <article v-for="skill in personalSkills" :key="skill.id" class="personal-card" :data-testid="`personal-skill-${skill.id}`">
        <div class="personal-card__top">
          <span class="personal-card__icon" aria-hidden="true">✦</span>
          <div class="personal-card__title">
            <strong :title="skill.name">{{ skill.name }}</strong>
            <span>{{ skill.personal ? t('mk.personalUploadSource') : t('mk.personalMarketplaceSource') }}</span>
          </div>
          <ElTag size="small" type="success" effect="plain">v{{ skill.version }}</ElTag>
        </div>
        <p class="personal-card__description">{{ skill.description || t('pj.noDescription') }}</p>
        <div class="personal-card__meta">
          <span>SHA-256 {{ skill.sha256.slice(0, 12) }}…</span>
          <span>{{ skill.originalFilename }}</span>
        </div>
        <ElButton
          v-if="!skill.personal"
          class="personal-card__remove"
          text
          type="danger"
          :loading="Boolean(store.skillPendingActions[skill.id])"
          :disabled="Boolean(store.skillPendingActions[skill.id])"
          @click="removePublicSkill(skill.id, skill.name)"
        >{{ t('mk.removeFromPersonal') }}</ElButton>
      </article>
    </div>

    <SkillUploadDialog :open="uploadOpen" :personal="true" :submitting="personalUploadPending" :error="uploadError" @close="uploadOpen = false" @submit="uploadPersonalSkill" />
  </section>
</template>

<style lang="scss" scoped>
.personal-panel { display: grid; gap: 0.85rem; padding: 1rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-lg); background: linear-gradient(120deg, var(--color-accent-soft), transparent 48%), var(--color-surface); }
.personal-panel__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.personal-panel__kicker { color: var(--color-accent); font-size: 0.62rem; font-weight: 900; letter-spacing: 0.14em; }
.personal-panel h3 { margin: 0.3rem 0 0; color: var(--color-text-primary); font-size: 1.05rem; }
.personal-panel__heading p { margin: 0.35rem 0 0; color: var(--color-text-secondary); font-size: 0.72rem; }
.personal-panel__actions { display: flex; align-items: center; gap: 0.5rem; }
.personal-panel__actions :deep(.el-button) { min-height: 2.2rem; border-radius: var(--radius-sm); font-weight: 800; }
.personal-panel__error { margin: 0; padding: 0.75rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-md); color: var(--color-danger); font-size: 0.75rem; }
.personal-panel__error :deep(.el-button) { color: var(--color-danger); }
.personal-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15rem, 1fr)); gap: 0.6rem; }
.personal-card { display: grid; min-width: 0; gap: 0.55rem; padding: 0.8rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: color-mix(in srgb, var(--color-surface) 82%, transparent); }
.personal-card__top { display: flex; align-items: center; gap: 0.55rem; min-width: 0; }
.personal-card__icon { display: grid; flex-shrink: 0; width: 1.7rem; height: 1.7rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); }
.personal-card__title { display: grid; min-width: 0; flex: 1; gap: 0.15rem; }
.personal-card__title strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.78rem; text-overflow: ellipsis; white-space: nowrap; }
.personal-card__title span, .personal-card__meta { color: var(--color-text-muted); font-size: 0.62rem; }
.personal-card__description { display: -webkit-box; min-height: 2.6rem; margin: 0; overflow: hidden; color: var(--color-text-secondary); font-size: 0.7rem; line-height: 1.5; -webkit-box-orient: vertical; -webkit-line-clamp: 2; }
.personal-card__meta { display: flex; gap: 0.55rem; min-width: 0; overflow: hidden; white-space: nowrap; }
.personal-card__meta span { overflow: hidden; text-overflow: ellipsis; }
.personal-card__remove { justify-self: start; padding: 0; font-size: 0.68rem; }
@media (max-width: 40rem) { .personal-panel__heading { align-items: stretch; flex-direction: column; } .personal-panel__actions { justify-content: space-between; } }
</style>
