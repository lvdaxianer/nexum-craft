<script setup lang="ts">
import { useRouter } from 'vue-router'
import WorkspaceCreateForm from '../components/WorkspaceCreateForm.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const router = useRouter()
</script>

<template>
  <div class="workspace-create-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">WORKSPACES / NEW ISOLATION</p>
        <h1>{{ t('ws.createPageTitle') }}</h1>
        <p>{{ t('ws.createPageDesc') }}</p>
      </div>
      <RouterLink class="page-heading__back" to="/workspaces">{{ t('ws.backToList') }}</RouterLink>
    </section>

    <WorkspaceCreateForm
      :preset-project-id="String($route.query.project || '') || undefined"
      @created="(workspace) => router.push(`/workspaces/${workspace.id}`)"
      @cancel="router.push('/workspaces')"
    />
  </div>
</template>

<style lang="scss" scoped>
.workspace-create-page { display: grid; gap: 1.25rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.55rem, 3.5vw, 2.1rem); letter-spacing: -0.07em; }
.page-heading p:last-child { margin: 0.7rem 0 0; color: var(--color-text-secondary); }
.page-heading__back { color: var(--color-text-secondary); font-size: 0.78rem; text-decoration: none; }
@media (max-width: 40rem) { .page-heading { align-items: stretch; flex-direction: column; } .page-heading__back { align-self: flex-start; } }
</style>
