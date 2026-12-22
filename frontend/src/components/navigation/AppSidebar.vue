<script setup lang="ts">
import { ElPopover, ElTooltip } from 'element-plus'
import {
  ChatDotRound,
  DataAnalysis,
  Folder,
  Grid,
  Monitor,
  OfficeBuilding,
  Setting,
} from '@element-plus/icons-vue'
import { computed, onBeforeUnmount, reactive, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from '@/i18n'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { MENU_PERMISSION, type MenuPermissionCode } from '@/modules/auth/menu-permissions'

interface NavChild {
  labelKey: string
  path: string
  permissionCode: MenuPermissionCode
  group?: 'public' | 'personal'
}

interface NavItem {
  key: string
  labelKey: string
  icon: typeof Monitor
  path?: string
  permissionCode?: MenuPermissionCode
  children?: NavChild[]
}

interface NavSection {
  id: 'platform' | 'governance'
  labelKey: string
  items: NavItem[]
}

interface Props {
  open: boolean
}

defineProps<Props>()
const emit = defineEmits<{ close: [] }>()

const route = useRoute()
const authStore = useAuthStore()
const { t } = useI18n()

const navSections: NavSection[] = [
  {
    id: 'platform',
    labelKey: 'nav.section.platform',
    items: [
      { key: 'dashboard', labelKey: 'nav.dashboard', path: '/', icon: Monitor, permissionCode: MENU_PERMISSION.DASHBOARD },
      { key: 'projects', labelKey: 'nav.projects', path: '/projects', icon: Folder, permissionCode: MENU_PERMISSION.PROJECTS },
      { key: 'sessions', labelKey: 'nav.sessions', path: '/sessions', icon: ChatDotRound, permissionCode: MENU_PERMISSION.SESSIONS },
    ],
  },
  {
    id: 'governance',
    labelKey: 'nav.section.governance',
    items: [
      {
        key: 'organization',
        labelKey: 'nav.organization',
        icon: OfficeBuilding,
        children: [
          { labelKey: 'nav.organization.departments', path: '/organization/departments', permissionCode: MENU_PERMISSION.DEPARTMENTS },
          { labelKey: 'nav.organization.users', path: '/organization/users', permissionCode: MENU_PERMISSION.USERS },
          { labelKey: 'nav.organization.roles', path: '/organization/roles', permissionCode: MENU_PERMISSION.ROLES },
        ],
      },
      {
        key: 'marketplace',
        labelKey: 'nav.marketplace',
        icon: Grid,
        children: [
          { labelKey: 'nav.marketplace.skill', path: '/marketplace/skill', permissionCode: MENU_PERMISSION.SKILLS, group: 'public' },
          { labelKey: 'nav.marketplace.mcp', path: '/marketplace/mcp', permissionCode: MENU_PERMISSION.MCP, group: 'public' },
          { labelKey: 'nav.marketplace.model', path: '/marketplace/model', permissionCode: MENU_PERMISSION.MODELS, group: 'public' },
          { labelKey: 'nav.marketplace.prompt', path: '/marketplace/prompt', permissionCode: MENU_PERMISSION.PROMPTS, group: 'public' },
          { labelKey: 'nav.marketplace.scenarioTemplate', path: '/marketplace/scenario-template', permissionCode: MENU_PERMISSION.SCENARIO_TEMPLATES, group: 'public' },
          { labelKey: 'nav.marketplace.mySkills', path: '/marketplace/my-skills', permissionCode: MENU_PERMISSION.SKILLS, group: 'personal' },
        ],
      },
      {
        key: 'audit',
        labelKey: 'nav.audit',
        icon: DataAnalysis,
        children: [
          { labelKey: 'nav.audit.logs', path: '/audit', permissionCode: MENU_PERMISSION.AUDIT_LOGS },
          { labelKey: 'nav.audit.tokenUsage', path: '/audit/token-usage', permissionCode: MENU_PERMISSION.TOKEN_USAGE },
        ],
      },
    ],
  },
]

const visibleNavSections = computed(() => navSections
  .map((section) => ({
    ...section,
    items: section.items
      .map((item) => {
        if (!item.children) return authStore.hasMenuPermission(item.permissionCode ?? '') ? item : null
        const children = item.children.filter((child) => authStore.hasMenuPermission(child.permissionCode))
        return children.length > 0 ? { ...item, children } : null
      })
      .filter((item): item is NavItem => item !== null),
  }))
  .filter((section) => section.items.length > 0))

const activeFlyout = shallowRef<string | null>(null)
const expandedSections = reactive<Record<NavSection['id'], boolean>>({ platform: true, governance: true })
let hoverTimer: ReturnType<typeof setTimeout> | undefined
let closeTimer: ReturnType<typeof setTimeout> | undefined

function clearFlyoutTimers(): void {
  if (hoverTimer) clearTimeout(hoverTimer)
  if (closeTimer) clearTimeout(closeTimer)
  hoverTimer = undefined
  closeTimer = undefined
}

function isPathActive(path: string) {
  const current = route?.path ?? ''
  return path === '/' ? current === '/' : current.startsWith(path)
}

function isMenuActive(item: NavItem) {
  return Boolean(item.children?.some((child) => isPathActive(child.path)))
}

function openFlyout(key: string): void {
  clearFlyoutTimers()
  activeFlyout.value = key
}

function scheduleFlyout(key: string): void {
  if (closeTimer) clearTimeout(closeTimer)
  hoverTimer = setTimeout(() => { activeFlyout.value = key }, 120)
}

function scheduleCloseFlyout(): void {
  if (hoverTimer) clearTimeout(hoverTimer)
  closeTimer = setTimeout(() => { activeFlyout.value = null }, 120)
}

function toggleFlyout(key: string): void {
  if (activeFlyout.value === key) {
    closeFlyout()
    return
  }
  openFlyout(key)
}

function closeFlyout() {
  clearFlyoutTimers()
  activeFlyout.value = null
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') closeFlyout()
}

function closeOnMobile() {
  closeFlyout()
  emit('close')
}

watch(() => route?.fullPath, closeFlyout)
onBeforeUnmount(clearFlyoutTimers)
</script>

<template>
  <aside class="app-sidebar" :class="{ 'app-sidebar--open': open }" :aria-label="t('nav.ariaLabel')" @keydown="handleKeydown">
    <div class="app-sidebar__brand">
      <span class="app-sidebar__mark" aria-hidden="true">云</span>
      <span class="app-sidebar__brand-name">{{ t('brand.name') }}</span>
    </div>

    <nav class="app-sidebar__nav">
      <template v-for="section in visibleNavSections" :key="section.id">
        <button
          class="nav-section"
          type="button"
          :aria-label="t(section.labelKey)"
          :aria-expanded="expandedSections[section.id]"
          @click="expandedSections[section.id] = !expandedSections[section.id]"
        >
          <span class="nav-section__line" aria-hidden="true"></span>
          <span class="nav-section__text">{{ t(section.labelKey) }}</span>
        </button>

        <div v-show="expandedSections[section.id]" class="nav-section__items">
          <template v-for="item in section.items" :key="item.key">
            <ElTooltip v-if="!item.children" :content="t(item.labelKey)" placement="right" :show-after="200">
              <RouterLink
                class="nav-item"
                :class="{ 'nav-item--exact': item.path === '/' }"
                :to="item.path || '/'"
                :aria-label="t(item.labelKey)"
                @click="closeOnMobile"
              >
                <component :is="item.icon" class="nav-item__icon" aria-hidden="true" />
                <span class="nav-item__label">{{ t(item.labelKey) }}</span>
              </RouterLink>
            </ElTooltip>

            <div
              v-else
              class="nav-group"
              @mouseenter="scheduleFlyout(item.key)"
              @mouseleave="scheduleCloseFlyout"
            >
              <ElPopover
                :visible="activeFlyout === item.key"
                placement="right-start"
                :width="208"
                :offset="4"
                :show-arrow="false"
                :persistent="false"
                popper-class="sidebar-flyout-popover"
                role="menu"
                @update:visible="(visible: boolean) => { if (!visible) closeFlyout() }"
              >
                <template #reference>
                  <button
                    class="nav-item nav-group__toggle"
                    :class="{ 'is-active': isMenuActive(item) }"
                    type="button"
                    :aria-label="`${t(item.labelKey)}${t('nav.submenuSuffix')}`"
                    :aria-expanded="activeFlyout === item.key"
                    aria-haspopup="menu"
                    @click="toggleFlyout(item.key)"
                    @focus="scheduleFlyout(item.key)"
                  >
                    <component :is="item.icon" class="nav-item__icon" aria-hidden="true" />
                    <span class="nav-item__label">{{ t(item.labelKey) }}</span>
                  </button>
                </template>
                <div class="nav-flyout" @mouseenter="scheduleFlyout(item.key)" @mouseleave="scheduleCloseFlyout">
                  <div class="nav-flyout__title">{{ t(item.labelKey) }}</div>
                  <template v-for="(child, childIndex) in item.children" :key="child.path">
                    <div v-if="child.group !== item.children[childIndex - 1]?.group" class="nav-flyout__divider" role="separator">
                      <span>{{ t(child.group === 'personal' ? 'nav.resourceGroup.personal' : 'nav.resourceGroup.public') }}</span>
                    </div>
                    <RouterLink
                      class="nav-flyout__link"
                      role="menuitem"
                      :to="child.path"
                      @click="closeFlyout"
                    >
                      <span class="nav-child__dot" aria-hidden="true"></span>
                      <span>{{ t(child.labelKey) }}</span>
                    </RouterLink>
                  </template>
                </div>
              </ElPopover>
            </div>
          </template>
        </div>
      </template>
    </nav>

    <div class="app-sidebar__footer">
      <ElTooltip :content="t('nav.statusOk')" placement="right" :show-after="180">
        <div class="workspace-status" role="status" :aria-label="t('nav.statusOk')">
          <span class="workspace-status__dot" aria-hidden="true"></span>
        </div>
      </ElTooltip>
      <ElTooltip v-if="authStore.hasMenuPermission(MENU_PERMISSION.SETTINGS)" :content="t('nav.settings')" placement="right" :show-after="180">
        <RouterLink class="sidebar-settings" to="/settings" :aria-label="t('nav.settings')" @click="closeOnMobile">
          <Setting class="nav-item__icon" aria-hidden="true" />
          <span class="nav-item__label">{{ t('nav.settings') }}</span>
        </RouterLink>
      </ElTooltip>
    </div>
  </aside>
</template>

<style lang="scss" scoped>
.app-sidebar {
  position: sticky;
  top: 0;
  z-index: 12;
  display: flex;
  width: 4.8rem;
  height: 100vh;
  flex: 0 0 4.8rem;
  flex-direction: column;
  padding: 0.85rem 0 0.75rem;
  border-right: 1px solid var(--color-sidebar-border);
  background: var(--color-sidebar);
  color: var(--color-sidebar-text);
}

.app-sidebar__brand {
  display: grid;
  justify-items: center;
  gap: 0.3rem;
  padding-bottom: 0.85rem;
}

.app-sidebar__mark {
  display: grid;
  width: 2.2rem;
  height: 2.2rem;
  place-items: center;
  border-radius: var(--radius-md);
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 1rem;
  font-weight: 900;
}

.app-sidebar__brand-name {
  max-width: 100%;
  overflow: hidden;
  color: var(--color-sidebar-muted);
  font-size: 0.62rem;
  font-weight: 600;
  letter-spacing: 0.04em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-sidebar__nav {
  display: grid;
  gap: 0.2rem;
  min-height: 0;
  overflow-y: auto;
  scrollbar-width: none;
}

.app-sidebar__nav::-webkit-scrollbar {
  display: none;
}

.nav-section {
  display: grid;
  justify-items: center;
  gap: 0.25rem;
  width: 100%;
  padding: 0.45rem 0.25rem 0.25rem;
  border: 0;
  background: transparent;
  color: var(--color-sidebar-muted);
  cursor: pointer;
}

.nav-section__line {
  width: 1.5rem;
  height: 1px;
  background: var(--color-sidebar-border);
}

.nav-section__text {
  max-width: 100%;
  overflow: hidden;
  font-size: 0.56rem;
  letter-spacing: 0.02em;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nav-section__items {
  display: grid;
  gap: 0.2rem;
}

.nav-item,
.sidebar-settings {
  position: relative;
  display: flex;
  align-items: center;
  flex-direction: column;
  justify-content: center;
  gap: 0.22rem;
  width: calc(100% - 0.5rem);
  min-height: 3.1rem;
  margin: 0 0.25rem;
  padding: 0.38rem 0.1rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-sidebar-muted);
  cursor: pointer;
  text-decoration: none;
  transition: color 160ms ease, background 160ms ease;
}

.nav-item:hover,
.sidebar-settings:hover {
  background: var(--color-sidebar-hover);
  color: var(--color-sidebar-text);
}

.nav-item.router-link-active:not(.nav-item--exact),
.nav-item.router-link-exact-active,
.sidebar-settings.router-link-active,
.nav-group__toggle.is-active {
  background: var(--color-sidebar-active);
  color: var(--color-sidebar-text);
  font-weight: 700;
}

.nav-item.router-link-active:not(.nav-item--exact)::before,
.nav-item.router-link-exact-active::before,
.sidebar-settings.router-link-active::before {
  position: absolute;
  top: 0.45rem;
  bottom: 0.45rem;
  left: -0.25rem;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: #4ade80;
  content: '';
}

.nav-item__icon {
  width: 1.05rem;
  height: 1.05rem;
  flex: 0 0 auto;
}

.nav-item__label {
  max-width: 100%;
  overflow: hidden;
  font-size: 0.62rem;
  line-height: 1.2;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-sidebar__footer {
  display: grid;
  justify-items: center;
  gap: 0.25rem;
  margin-top: auto;
  padding-top: 0.6rem;
  border-top: 1px solid var(--color-sidebar-border);
}

.workspace-status {
  display: grid;
  width: 100%;
  min-height: 1.5rem;
  place-items: center;
}

.workspace-status__dot {
  width: 0.5rem;
  height: 0.5rem;
  border-radius: 50%;
  background: #4ade80;
}

@media (max-width: 56rem) {
  .app-sidebar {
    position: fixed;
    z-index: 20;
    top: 0;
    bottom: 0;
    left: 0;
    transform: translateX(-102%);
    transition: transform 180ms ease;
  }

  .app-sidebar--open {
    transform: translateX(0);
    box-shadow: 1.5rem 0 4rem rgba(0, 0, 0, 0.35);
  }
}
</style>

<style lang="scss">
.sidebar-flyout-popover.el-popover.el-popper {
  min-width: 12.5rem;
  padding: 0.4rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl);
}

.nav-flyout {
  display: grid;
  gap: 0.15rem;
}

.nav-flyout__title {
  padding: 0.45rem 0.6rem 0.4rem;
  border-bottom: 1px solid var(--color-border);
  margin-bottom: 0.2rem;
  color: var(--color-text-muted);
  font-size: 0.7rem;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.nav-flyout__divider {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  margin-top: 0.35rem;
  padding: 0.3rem 0.6rem 0;
  color: var(--color-text-muted);
  font-size: 0.62rem;
  font-weight: 700;
  letter-spacing: 0.06em;
}

.nav-flyout__divider::after {
  flex: 1;
  height: 1px;
  background: var(--color-border);
  content: '';
}

.nav-flyout__link {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  min-height: 2.2rem;
  padding: 0.45rem 0.6rem;
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  text-decoration: none;
  transition: background 140ms ease, color 140ms ease;
}

.nav-flyout__link:hover,
.nav-flyout__link:focus-visible {
  outline: 0;
  background: var(--color-fill-subtle);
  color: var(--color-text-primary);
}

.nav-flyout__link.router-link-active {
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-weight: 700;
}

.nav-flyout__link.router-link-active .nav-child__dot {
  background: var(--color-accent);
}

.nav-child__dot {
  width: 0.32rem;
  height: 0.32rem;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-border-strong);
}
</style>
