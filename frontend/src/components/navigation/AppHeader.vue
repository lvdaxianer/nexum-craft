<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElIcon, ElInput, ElPopover } from 'element-plus'
import { ArrowRight, Key, Search, SwitchButton } from '@element-plus/icons-vue'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { useI18n, type Locale } from '@/i18n'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import SystemNotifyToggle from '@/components/feedback/SystemNotifyToggle.vue'
import HeaderTipsFlip from './HeaderTipsFlip.vue'

const emit = defineEmits<{ toggleSidebar: [] }>()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const { locale, setLocale, t } = useI18n()
const isLogoutDialogOpen = shallowRef(false)
const isUserMenuOpen = shallowRef(false)
const searchKeyword = shallowRef('')
const logoutReference = shallowRef<HTMLElement | null>(null)

const ROUTE_TITLE_KEYS: Record<string, string> = {
  dashboard: 'nav.dashboard',
  projects: 'nav.projects',
  'project-materials': 'mat.title',
  'project-create': 'route.projectCreate',
  sessions: 'route.sessionMode',
  'session-archive': 'route.sessionArchive',
  'project-session-workbench': 'route.cloudSession',
  workspaces: 'route.workspaces',
  'workspace-create': 'route.workspaceCreate',
  'session-workbench': 'route.cloudSession',
  'workspace-versions': 'route.workspaceVersions',
  'coding-workbench': 'route.codingWorkbench',
  'delivery-workbench': 'route.deliveryWorkbench',
  'organization-departments': 'nav.organization.departments',
  'organization-users': 'nav.organization.users',
  'organization-roles': 'nav.organization.roles',
  'marketplace-skill': 'nav.marketplace.skill',
  'marketplace-mcp': 'nav.marketplace.mcp',
  'marketplace-model': 'nav.marketplace.model',
  'marketplace-prompt': 'nav.marketplace.prompt',
  'marketplace-scenario-template': 'nav.marketplace.scenarioTemplate',
  audit: 'nav.audit.logs',
  'audit-token-usage': 'nav.audit.tokenUsage',
  settings: 'nav.settings',
  'account-git-credentials': 'route.gitCredentials',
}

const breadcrumbTrail = computed(() => {
  const path = route.path
  const routeName = String(route.name ?? '')
  const pageTitle = ROUTE_TITLE_KEYS[routeName] ? t(ROUTE_TITLE_KEYS[routeName]) : String(route.meta.title || t('nav.dashboard'))
  let trail: string[]
  if (path.startsWith('/organization')) trail = [t('nav.section.governance'), t('nav.organization'), pageTitle]
  else if (path.startsWith('/marketplace')) trail = [t('nav.section.governance'), t('nav.marketplace'), pageTitle]
  else if (path.startsWith('/audit')) trail = [t('nav.section.governance'), t('nav.audit'), pageTitle]
  else if (path.startsWith('/projects') || path.startsWith('/workspaces')) trail = [t('nav.section.platform'), t('nav.projects'), pageTitle]
  else if (path.startsWith('/sessions')) trail = [t('nav.section.platform'), t('nav.sessions'), pageTitle]
  else if (path.startsWith('/settings')) trail = [t('nav.section.governance'), t('nav.settings')]
  else if (path.startsWith('/account')) trail = [t('nav.section.governance'), t('header.accountCapabilities'), pageTitle]
  else trail = [pageTitle]
  return trail.filter((crumb, index) => index === 0 || crumb !== trail[index - 1])
})

function openLogoutDialog(event: MouseEvent) {
  if (authStore.isLoggingOut) return
  isLogoutDialogOpen.value = true
  logoutReference.value = event.currentTarget as HTMLElement
}

function onUserMenuDocumentClick(event: MouseEvent) {
  if (!isUserMenuOpen.value) return
  const target = event.target as Element | null
  if (target?.closest('.header-user') || target?.closest('.header-user-popover')) return
  isUserMenuOpen.value = false
}

function onUserMenuKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') isUserMenuOpen.value = false
}

onMounted(() => {
  document.addEventListener('click', onUserMenuDocumentClick)
  document.addEventListener('keydown', onUserMenuKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', onUserMenuDocumentClick)
  document.removeEventListener('keydown', onUserMenuKeydown)
})

function closeLogoutDialog() {
  if (authStore.isLoggingOut) return
  isLogoutDialogOpen.value = false
  isUserMenuOpen.value = false
  logoutReference.value = null
}

async function confirmLogout() {
  if (authStore.isLoggingOut) return
  await authStore.logout()
  isLogoutDialogOpen.value = false
  isUserMenuOpen.value = false
  logoutReference.value = null
  await router.push({ name: 'login' })
}

function switchLocale(next: Locale) {
  setLocale(next)
}

function submitSearch() {
  const keyword = searchKeyword.value.trim()
  if (!keyword) return
  void router.push({ path: '/projects', query: { like: keyword } })
}
</script>

<template>
  <header class="app-header">
    <div class="app-header__leading">
      <ElButton class="menu-button" :aria-label="t('header.openMenu')" @click="emit('toggleSidebar')">
        <span aria-hidden="true">☰</span>
      </ElButton>
      <nav class="app-breadcrumb" aria-label="Breadcrumb">
        <span class="app-breadcrumb__root">CLOUDDESK</span>
        <template v-for="(crumb, index) in breadcrumbTrail" :key="crumb">
          <span class="app-breadcrumb__sep" aria-hidden="true">/</span>
          <span :class="index === breadcrumbTrail.length - 1 ? 'app-breadcrumb__current' : 'app-breadcrumb__item'">
            {{ crumb }}
          </span>
        </template>
      </nav>
    </div>

    <div class="app-header__tips">
      <HeaderTipsFlip />
    </div>

    <div class="app-header__actions">
      <ElInput
        v-model="searchKeyword"
        class="header-search"
        :prefix-icon="Search"
        clearable
        :placeholder="t('header.searchPlaceholder')"
        :aria-label="t('header.searchAria')"
        @keyup.enter="submitSearch"
      />
      <span class="env-badge">{{ t('header.envBadge') }}</span>
      <SystemNotifyToggle />
      <ElPopover
        :visible="isUserMenuOpen"
        :trigger="[]"
        :trigger-keys="[]"
        placement="bottom-end"
        :width="288"
        :offset="8"
        :teleported="false"
        popper-class="header-user-popover"
      >
        <template #reference>
          <button
            class="header-user"
            type="button"
            data-testid="user-menu-trigger"
            :aria-label="t('header.userMenu')"
            :aria-expanded="isUserMenuOpen"
            @click="isUserMenuOpen = !isUserMenuOpen"
          >
            <span class="header-user__avatar" aria-hidden="true">{{ authStore.currentUser?.name.slice(0, 1) || t('header.guest').slice(0, 1) }}</span>
            <span class="header-user__meta">
              <strong>{{ authStore.currentUser?.name || t('header.guest') }}</strong>
              <small>{{ authStore.currentUser?.roleName || t('header.notLoggedIn') }}</small>
            </span>
          </button>
        </template>

        <div class="user-menu">
          <div class="user-menu__profile">
            <span class="header-user__avatar header-user__avatar--lg" aria-hidden="true">{{ authStore.currentUser?.name.slice(0, 1) || t('header.guest').slice(0, 1) }}</span>
            <div>
              <strong>{{ authStore.currentUser?.name || t('header.guest') }}</strong>
              <span>{{ authStore.currentUser?.roleName || t('header.notLoggedIn') }}</span>
              <small>{{ t('header.department') }}：{{ authStore.currentUser?.departmentName || t('header.unassigned') }}</small>
            </div>
          </div>

          <div class="user-menu__section">
            <p class="user-menu__section-title">{{ t('header.accountCapabilities') }}</p>
            <RouterLink class="user-menu__capability" to="/account/git-credentials" data-testid="git-credentials-link" @click="isUserMenuOpen = false">
              <span class="user-menu__capability-icon" aria-hidden="true">
                <ElIcon :size="17"><Key /></ElIcon>
              </span>
              <span class="user-menu__capability-copy">
                <strong>{{ t('header.gitCredentials') }}</strong>
                <small>{{ t('header.gitCredentialsDesc') }}</small>
              </span>
              <ElIcon class="user-menu__arrow" :size="14" aria-hidden="true"><ArrowRight /></ElIcon>
            </RouterLink>
          </div>

          <div class="user-menu__row">
            <span class="user-menu__label">{{ t('header.language') }}</span>
            <div class="user-menu__langs" role="group" :aria-label="t('header.language')">
              <button
                type="button"
                :class="{ 'is-active': locale === 'zh' }"
                data-testid="lang-zh"
                @click="switchLocale('zh')"
              >{{ t('header.langZh') }}</button>
              <button
                type="button"
                :class="{ 'is-active': locale === 'en' }"
                data-testid="lang-en"
                @click="switchLocale('en')"
              >{{ t('header.langEn') }}</button>
            </div>
          </div>

          <div class="user-menu__footer">
            <ElButton
              class="logout-button"
              data-testid="logout-trigger"
              text
              :icon="SwitchButton"
              :loading="authStore.isLoggingOut"
              :disabled="authStore.isLoggingOut"
              @click="openLogoutDialog"
            >
              {{ authStore.isLoggingOut ? t('header.loggingOut') : t('header.logout') }}
            </ElButton>
          </div>
        </div>
      </ElPopover>
    </div>
  </header>

  <ActionConfirmPopover
    :open="isLogoutDialogOpen"
    :reference="logoutReference"
    :title="t('header.logoutTitle')"
    :description="t('header.logoutDesc')"
    :submitting="authStore.isLoggingOut"
    @close="closeLogoutDialog"
    @confirm="confirmLogout"
  />
</template>

<style lang="scss" scoped>
.app-header {
  position: sticky;
  top: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  min-height: 3.5rem;
  padding: 0.45rem clamp(0.85rem, 2vw, 1.5rem);
  border-bottom: 1px solid var(--color-border);
  background: var(--color-header);
}

.app-header__leading,
.app-header__actions {
  display: flex;
  align-items: center;
  min-width: 0;
}

.app-header__leading {
  gap: 0.75rem;
}

.app-breadcrumb {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  overflow: hidden;
  font-size: 0.8rem;
  white-space: nowrap;
}

.app-breadcrumb__root {
  color: var(--color-text-muted);
  font-size: 0.7rem;
  font-weight: 700;
  letter-spacing: 0.1em;
}

.app-breadcrumb__sep {
  color: var(--color-border-strong);
}

.app-breadcrumb__item {
  color: var(--color-text-muted);
}

.app-breadcrumb__current {
  overflow: hidden;
  color: var(--color-text-primary);
  font-weight: 600;
  text-overflow: ellipsis;
}

.menu-button {
  display: none;
  width: 2.2rem;
  height: 2.2rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
}

.app-header__tips {
  display: flex;
  flex: 1;
  justify-content: center;
  min-width: 0;
}

.app-header__actions {
  flex-shrink: 0;
  gap: 0.75rem;
}

.header-search {
  width: min(16rem, 26vw);
}

.header-search :deep(.el-input__wrapper) {
  min-height: 2rem;
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
  box-shadow: 0 0 0 1px var(--color-border) inset;
  font-size: 0.8rem;
}

.env-badge {
  padding: 0.25rem 0.6rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-pill);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.7rem;
  font-weight: 600;
  white-space: nowrap;
}

.header-user {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  padding: 0.15rem 0.25rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-primary);
  cursor: pointer;
  text-align: left;
}

.header-user:hover {
  background: var(--color-fill-subtle);
}

.header-user__avatar {
  display: grid;
  width: 2rem;
  height: 2rem;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.8rem;
  font-weight: 700;
}

.header-user__avatar--lg {
  width: 2.4rem;
  height: 2.4rem;
  font-size: 0.95rem;
}

.header-user__meta {
  display: grid;
  gap: 0.05rem;
}

.header-user__meta strong {
  font-size: 0.8rem;
  line-height: 1.3;
}

.header-user__meta small {
  color: var(--color-text-muted);
  font-size: 0.68rem;
  line-height: 1.3;
}

.user-menu {
  display: grid;
  gap: 0.75rem;
}

.user-menu__profile {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  padding-bottom: 0.75rem;
  border-bottom: 1px solid var(--color-border);
}

.user-menu__profile > div {
  display: grid;
  min-width: 0;
  gap: 0.1rem;
}

.user-menu__profile strong {
  color: var(--color-text-primary);
  font-size: 0.87rem;
}

.user-menu__profile span,
.user-menu__profile small {
  color: var(--color-text-muted);
  font-size: 0.73rem;
}

.user-menu__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.user-menu__section {
  display: grid;
  gap: 0.4rem;
}

.user-menu__section-title {
  margin: 0;
  padding: 0 0.15rem;
  color: var(--color-text-muted);
  font-size: 0.68rem;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.user-menu__capability {
  display: flex;
  align-items: center;
  gap: 0.7rem;
  padding: 0.65rem 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
  color: var(--color-text-primary);
  text-decoration: none;
  transition: background-color 160ms ease, border-color 160ms ease;
}

.user-menu__capability:hover,
.user-menu__capability.router-link-active {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
}

.user-menu__capability-icon {
  display: grid;
  width: 2.1rem;
  height: 2.1rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: var(--radius-sm);
  background: var(--color-accent-soft-strong);
  color: var(--color-accent);
  transition: background-color 160ms ease, color 160ms ease;
}

.user-menu__capability:hover .user-menu__capability-icon,
.user-menu__capability.router-link-active .user-menu__capability-icon {
  background: var(--color-accent);
  color: var(--color-on-accent);
}

.user-menu__capability-copy {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 0.2rem;
}

.user-menu__capability strong {
  font-size: 0.82rem;
  font-weight: 600;
  line-height: 1.3;
}

.user-menu__capability small {
  color: var(--color-text-muted);
  font-size: 0.69rem;
  line-height: 1.45;
  text-wrap: pretty;
}

.user-menu__arrow {
  flex: 0 0 auto;
  color: var(--color-text-muted);
  transition: transform 160ms ease, color 160ms ease;
}

.user-menu__capability:hover .user-menu__arrow,
.user-menu__capability.router-link-active .user-menu__arrow {
  color: var(--color-accent);
  transform: translateX(2px);
}

.user-menu__label {
  color: var(--color-text-secondary);
  font-size: 0.8rem;
}

.user-menu__langs {
  display: inline-flex;
  gap: 0.15rem;
  padding: 0.12rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
}

.user-menu__langs button {
  padding: 0.25rem 0.55rem;
  border: 0;
  border-radius: calc(var(--radius-sm) - 2px);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.73rem;
}

.user-menu__langs button.is-active {
  background: var(--color-surface);
  color: var(--color-accent);
  font-weight: 700;
  box-shadow: 0 0 0 1px var(--color-border);
}

.user-menu__footer {
  padding-top: 0.5rem;
  border-top: 1px solid var(--color-border);
}

.logout-button {
  width: 100%;
  justify-content: flex-start;
  margin-left: 0;
  padding: 0.45rem 0.55rem;
  border-radius: var(--radius-sm);
  color: var(--color-danger);
  font-size: 0.8rem;
  font-weight: 600;
}

.logout-button:hover:not(:disabled) {
  background: var(--color-danger-soft);
  color: var(--color-danger);
}

@media (max-width: 78rem) {
  .app-header__tips {
    display: none;
  }
}

@media (max-width: 64rem) {
  .header-search {
    display: none;
  }
}

@media (max-width: 56rem) {
  .menu-button {
    display: grid;
    place-items: center;
  }

  .env-badge {
    display: none;
  }
}

@media (max-width: 40rem) {
  .header-user__meta {
    display: none;
  }
}
</style>

<style lang="scss">
.header-user-popover.el-popover.el-popper {
  padding: 0.9rem 1rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel);
}
</style>
