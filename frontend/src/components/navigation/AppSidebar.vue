<script setup lang="ts">
import { reactive, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'

interface NavChild {
  label: string
  path: string
}

interface NavItem {
  label: string
  symbol: string
  path?: string
  children?: NavChild[]
}

interface NavSection {
  id: 'platform' | 'governance'
  label: string
  items: NavItem[]
}

interface Props {
  open: boolean
}

defineProps<Props>()
const emit = defineEmits<{ close: [] }>()

const route = useRoute()
const router = useRouter()

const navSections: NavSection[] = [
  {
    id: 'platform',
    label: '工作空间',
    items: [
      { label: '工作台', path: '/', symbol: '01' },
      { label: '项目', path: '/projects', symbol: '02' },
      { label: '会话', path: '/sessions', symbol: '03' },
    ],
  },
  {
    id: 'governance',
    label: '治理与资源',
    items: [
      {
        label: '组织管理',
        symbol: '04',
        children: [
          { label: '部门架构', path: '/organization/departments' },
          { label: '人员管理', path: '/organization/users' },
          { label: '角色管理', path: '/organization/roles' },
        ],
      },
      {
        label: '资源广场',
        symbol: '05',
        children: [
          { label: 'Skill 广场', path: '/marketplace/skill' },
          { label: 'MCP 广场', path: '/marketplace/mcp' },
          { label: '模型广场', path: '/marketplace/model' },
          { label: 'Prompt 广场', path: '/marketplace/prompt' },
          { label: '场景模板', path: '/marketplace/scenario-template' },
        ],
      },
      {
        label: '审计记录',
        symbol: '06',
        children: [
          { label: '操作记录', path: '/audit' },
          { label: 'Token 排行榜', path: '/audit/token-usage' },
        ],
      },
    ],
  },
]

const collapsed = shallowRef(false)
const expandedSections = reactive<Record<NavSection['id'], boolean>>({ platform: true, governance: true })
const expandedMenus = reactive<Record<string, boolean>>({ 组织管理: true, 资源广场: true, 审计记录: true })

function isPathActive(path: string) {
  const current = route?.path ?? ''
  return path === '/' ? current === '/' : current.startsWith(path)
}

function isMenuActive(item: NavItem) {
  return Boolean(item.children?.some((child) => isPathActive(child.path)))
}

function onParentClick(item: NavItem) {
  if (collapsed.value) {
    const first = item.children?.[0]
    if (first) void router?.push(first.path)
    return
  }
  expandedMenus[item.label] = !expandedMenus[item.label]
}

function toggleCollapsed() {
  collapsed.value = !collapsed.value
}

function closeOnMobile() {
  emit('close')
}
</script>

<template>
  <aside class="app-sidebar" :class="{ 'app-sidebar--open': open, 'app-sidebar--collapsed': collapsed }" aria-label="平台导航">
    <div class="app-sidebar__brand">
      <span class="app-sidebar__mark" aria-hidden="true">云</span>
      <div class="app-sidebar__brand-text">
        <strong>云工位</strong>
        <span>CloudDesk</span>
      </div>
    </div>

    <nav class="app-sidebar__nav">
      <template v-for="section in navSections" :key="section.id">
        <button
          class="nav-section"
          type="button"
          :aria-expanded="expandedSections[section.id]"
          @click="expandedSections[section.id] = !expandedSections[section.id]"
        >
          <span>{{ section.label }}</span>
          <span aria-hidden="true">{{ expandedSections[section.id] ? '−' : '+' }}</span>
        </button>

        <div v-show="expandedSections[section.id]" class="nav-section__items">
          <template v-for="item in section.items" :key="item.label">
            <RouterLink
              v-if="!item.children"
              class="nav-item"
              :class="{ 'nav-item--exact': item.path === '/' }"
              :to="item.path || '/'"
              :title="collapsed ? item.label : undefined"
              @click="closeOnMobile"
            >
              <span class="nav-item__symbol" aria-hidden="true">{{ item.symbol }}</span>
              <span class="nav-item__label">{{ item.label }}</span>
            </RouterLink>

            <div v-else class="nav-group">
              <button
                class="nav-item nav-group__toggle"
                :class="{ 'is-active': isMenuActive(item) }"
                type="button"
                :aria-expanded="!collapsed && expandedMenus[item.label]"
                :title="collapsed ? item.label : undefined"
                @click="onParentClick(item)"
              >
                <span class="nav-item__symbol" aria-hidden="true">{{ item.symbol }}</span>
                <span class="nav-item__label">{{ item.label }}</span>
                <span class="nav-group__chevron" aria-hidden="true">{{ expandedMenus[item.label] ? '−' : '+' }}</span>
              </button>
              <div v-show="!collapsed && expandedMenus[item.label]" class="nav-group__children">
                <RouterLink
                  v-for="child in item.children"
                  :key="child.path"
                  class="nav-child"
                  :to="child.path"
                  @click="closeOnMobile"
                >
                  <span class="nav-child__dot" aria-hidden="true"></span>
                  <span class="nav-item__label">{{ child.label }}</span>
                </RouterLink>
              </div>
            </div>
          </template>
        </div>
      </template>
    </nav>

    <div class="app-sidebar__footer">
      <button class="sidebar-collapse" type="button" :aria-label="collapsed ? '展开导航' : '收起导航'" @click="toggleCollapsed">
        <span aria-hidden="true">{{ collapsed ? '»' : '«' }}</span>
        <span class="nav-item__label">收起导航</span>
      </button>
      <div class="workspace-status" :title="collapsed ? '平台运行正常' : undefined">
        <span class="workspace-status__dot" aria-hidden="true"></span>
        <span class="nav-item__label">平台运行正常</span>
      </div>
      <RouterLink class="sidebar-settings" to="/settings" :title="collapsed ? '平台设置' : undefined" @click="closeOnMobile">
        <span class="nav-item__symbol" aria-hidden="true">07</span>
        <span class="nav-item__label">平台设置</span>
      </RouterLink>
    </div>
  </aside>
</template>

<style lang="scss" scoped>
.app-sidebar {
  position: sticky;
  top: 0;
  display: flex;
  width: 13.5rem;
  height: 100vh;
  flex: 0 0 13.5rem;
  flex-direction: column;
  padding: 1.1rem 0 0.9rem;
  border-right: 1px solid var(--color-border);
  background: var(--color-sidebar);
  transition: width 180ms ease, flex-basis 180ms ease;
}

.app-sidebar__brand {
  display: flex;
  align-items: center;
  gap: 0.8rem;
  padding: 0 1rem 1.2rem;
}

.app-sidebar__mark {
  display: grid;
  width: 2.2rem;
  height: 2.2rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: var(--radius-md);
  background: linear-gradient(160deg, var(--color-accent-strong), var(--color-accent));
  box-shadow:
    0 0.4rem 1.2rem var(--color-accent-soft),
    var(--highlight-panel);
  color: var(--color-on-accent);
  font-size: 1rem;
  font-weight: 900;
}

.app-sidebar__brand-text {
  display: grid;
  gap: 0.2rem;
  min-width: 0;
}

.app-sidebar__brand-text strong {
  color: var(--color-text-primary);
  font-size: 1rem;
  letter-spacing: -0.01em;
  white-space: nowrap;
}

.app-sidebar__brand-text span {
  color: var(--color-text-muted);
  font-size: 0.62rem;
  letter-spacing: 0.14em;
  text-transform: uppercase;
  white-space: nowrap;
}

.app-sidebar__nav {
  display: grid;
  gap: 0.35rem;
  min-height: 0;
  overflow-y: auto;
  scrollbar-width: thin;
}

.nav-section {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 0.8rem 1rem 0.4rem;
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 0.64rem;
  font-weight: 800;
  letter-spacing: 0.14em;
  text-align: left;
  text-transform: uppercase;
}

.nav-section__items {
  display: grid;
  gap: 0.12rem;
}

.nav-group {
  display: grid;
  gap: 0.12rem;
}

.nav-item,
.sidebar-settings,
.sidebar-collapse {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.75rem;
  min-height: 2.3rem;
  margin: 0 0.5rem;
  padding: 0.5rem 0.65rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.85rem;
  text-decoration: none;
  transition: color 160ms ease, background 160ms ease;
}

.nav-item:hover,
.sidebar-settings:hover,
.sidebar-collapse:hover {
  background: var(--color-fill-subtle);
  color: var(--color-text-primary);
}

.nav-item.router-link-active:not(.nav-item--exact),
.nav-item.router-link-exact-active,
.sidebar-settings.router-link-active {
  background: var(--color-accent-soft);
  color: var(--color-text-primary);
  font-weight: 700;
}

.nav-item.router-link-active:not(.nav-item--exact)::before,
.nav-item.router-link-exact-active::before,
.sidebar-settings.router-link-active::before {
  position: absolute;
  top: 0.35rem;
  bottom: 0.35rem;
  left: -0.5rem;
  width: 3px;
  border-radius: 0 3px 3px 0;
  background: var(--color-accent);
  box-shadow: 0 0 0.8rem var(--color-accent-line);
  content: '';
}

.nav-group__toggle {
  width: calc(100% - 1.2rem);
  text-align: left;
}

.nav-group__toggle.is-active {
  color: var(--color-text-primary);
  font-weight: 700;
}

.nav-group__toggle.is-active .nav-item__symbol {
  border-color: var(--color-accent-line);
  color: var(--color-accent);
}

.nav-group__chevron {
  margin-left: auto;
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.nav-group__children {
  display: grid;
  gap: 0.1rem;
  padding: 0.1rem 0 0.2rem;
}

.nav-child {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.6rem;
  min-height: 2.2rem;
  margin: 0 0.5rem 0 1.15rem;
  padding: 0.4rem 0.65rem;
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  text-decoration: none;
  transition: color 160ms ease, background 160ms ease;
}

.nav-child:hover {
  background: var(--color-fill-subtle);
  color: var(--color-text-primary);
}

.nav-child.router-link-active {
  background: var(--color-accent-soft);
  color: var(--color-text-primary);
  font-weight: 700;
}

.nav-child__dot {
  width: 0.32rem;
  height: 0.32rem;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-border-strong);
}

.nav-child.router-link-active .nav-child__dot {
  background: var(--color-accent);
  box-shadow: 0 0 0.5rem var(--color-accent-line);
}

.nav-item__symbol {
  display: grid;
  width: 1.6rem;
  height: 1.6rem;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
  color: var(--color-text-muted);
  font-size: 0.58rem;
  font-weight: 800;
}

.router-link-active:not(.nav-item--exact) .nav-item__symbol,
.router-link-exact-active .nav-item__symbol {
  border-color: var(--color-accent-line);
  color: var(--color-accent);
}

.app-sidebar__footer {
  display: grid;
  gap: 0.3rem;
  margin-top: auto;
  padding-top: 0.8rem;
  border-top: 1px solid var(--color-border);
}

.sidebar-collapse {
  font-size: 0.78rem;
}

.workspace-status {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  min-height: 2rem;
  padding: 0.3rem 1.15rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.workspace-status__dot {
  width: 0.5rem;
  height: 0.5rem;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-accent-strong);
  box-shadow: 0 0 0 0.28rem var(--color-accent-soft);
}

/* 桌面端收起态：仅显示图标 */
@media (min-width: 56.01rem) {
  .app-sidebar--collapsed {
    width: 4.6rem;
    flex-basis: 4.6rem;
  }

  .app-sidebar--collapsed .app-sidebar__brand {
    justify-content: center;
    padding: 0 0 1.4rem;
  }

  .app-sidebar--collapsed .app-sidebar__brand-text,
  .app-sidebar--collapsed .nav-section,
  .app-sidebar--collapsed .nav-item__label,
  .app-sidebar--collapsed .nav-group__chevron,
  .app-sidebar--collapsed .nav-group__children {
    display: none;
  }

  .app-sidebar--collapsed .nav-item,
  .app-sidebar--collapsed .sidebar-settings,
  .app-sidebar--collapsed .sidebar-collapse {
    justify-content: center;
    margin: 0.12rem 0.55rem;
    padding: 0.62rem 0;
  }

  .app-sidebar--collapsed .workspace-status {
    justify-content: center;
    padding: 0.3rem 0;
  }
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
    box-shadow: 1.5rem 0 4rem rgba(0, 0, 0, 0.45);
  }
}
</style>
