<script setup lang="ts">
import { reactive } from 'vue'

interface Props {
  open: boolean
}

defineProps<Props>()
const emit = defineEmits<{ close: [] }>()

const navItems = [
  { label: '工作台', path: '/', symbol: '01' },
  { label: '项目', path: '/projects', symbol: '02' },
  { label: '工作区', path: '/workspaces', symbol: '03' },
  { label: '组织管理', path: '/organization', symbol: '04' },
  { label: '资源广场', path: '/marketplace', symbol: '05' },
  { label: '审计记录', path: '/audit', symbol: '06' },
]

const expandedSections = reactive({ platform: true, governance: true })

function closeOnMobile() {
  emit('close')
}
</script>

<template>
  <aside class="app-sidebar" :class="{ 'app-sidebar--open': open }" aria-label="平台导航">
    <div class="app-sidebar__brand">
      <span class="app-sidebar__mark" aria-hidden="true">N</span>
      <div>
        <strong>Nexum Craft</strong>
        <span>Private Workbench</span>
      </div>
    </div>

    <nav class="app-sidebar__nav">
      <button
        class="nav-section"
        type="button"
        :aria-expanded="expandedSections.platform"
        @click="expandedSections.platform = !expandedSections.platform"
      >
        <span>工作空间</span>
        <span aria-hidden="true">{{ expandedSections.platform ? '−' : '+' }}</span>
      </button>

      <div v-show="expandedSections.platform" class="nav-section__items">
        <RouterLink
          v-for="item in navItems.slice(0, 3)"
          :key="item.path"
          class="nav-item"
          :to="item.path"
          @click="closeOnMobile"
        >
          <span class="nav-item__symbol" aria-hidden="true">{{ item.symbol }}</span>
          <span>{{ item.label }}</span>
        </RouterLink>
      </div>

      <button
        class="nav-section"
        type="button"
        :aria-expanded="expandedSections.governance"
        @click="expandedSections.governance = !expandedSections.governance"
      >
        <span>治理与资源</span>
        <span aria-hidden="true">{{ expandedSections.governance ? '−' : '+' }}</span>
      </button>

      <div v-show="expandedSections.governance" class="nav-section__items">
        <RouterLink
          v-for="item in navItems.slice(3)"
          :key="item.path"
          class="nav-item"
          :to="item.path"
          @click="closeOnMobile"
        >
          <span class="nav-item__symbol" aria-hidden="true">{{ item.symbol }}</span>
          <span>{{ item.label }}</span>
        </RouterLink>
      </div>
    </nav>

    <div class="app-sidebar__footer">
      <div class="workspace-status">
        <span class="workspace-status__dot" aria-hidden="true"></span>
        <span>平台运行正常</span>
      </div>
      <RouterLink class="sidebar-settings" to="/settings" @click="closeOnMobile">
        <span class="nav-item__symbol" aria-hidden="true">07</span>
        <span>平台设置</span>
      </RouterLink>
    </div>
  </aside>
</template>

<style lang="scss" scoped>
.app-sidebar {
  display: flex;
  width: 15.5rem;
  flex: 0 0 15.5rem;
  flex-direction: column;
  min-height: 100vh;
  padding: 1.25rem 0.9rem 1rem;
  border-right: 1px solid var(--color-border);
  background: rgba(11, 17, 32, 0.92);
}

.app-sidebar__brand {
  display: flex;
  align-items: center;
  gap: 0.7rem;
  padding: 0.25rem 0.65rem 1.6rem;
}

.app-sidebar__mark {
  display: grid;
  width: 2.2rem;
  height: 2.2rem;
  place-items: center;
  border-radius: 0.7rem;
  background: var(--color-accent);
  color: #0b1120;
  font-weight: 900;
}

.app-sidebar__brand div {
  display: grid;
  gap: 0.18rem;
}

.app-sidebar__brand strong {
  color: var(--color-text-primary);
  font-size: 0.92rem;
  letter-spacing: -0.02em;
}

.app-sidebar__brand span:not(.app-sidebar__mark) {
  color: var(--color-text-muted);
  font-size: 0.66rem;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.app-sidebar__nav {
  display: grid;
  gap: 0.55rem;
}

.nav-section {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  padding: 0.65rem 0.7rem 0.35rem;
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 0.68rem;
  font-weight: 800;
  letter-spacing: 0.08em;
  text-align: left;
  text-transform: uppercase;
}

.nav-section__items {
  display: grid;
  gap: 0.2rem;
}

.nav-item,
.sidebar-settings {
  display: flex;
  align-items: center;
  gap: 0.7rem;
  min-height: 2.55rem;
  padding: 0.55rem 0.7rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  color: var(--color-text-secondary);
  font-size: 0.86rem;
  text-decoration: none;
  transition: color 160ms ease, background 160ms ease, border-color 160ms ease;
}

.nav-item:hover,
.sidebar-settings:hover,
.nav-item.router-link-active {
  border-color: rgba(110, 231, 183, 0.14);
  background: rgba(110, 231, 183, 0.08);
  color: var(--color-text-primary);
}

.nav-item.router-link-active {
  color: var(--color-accent);
}

.nav-item__symbol {
  display: grid;
  width: 1.55rem;
  height: 1.55rem;
  place-items: center;
  border: 1px solid var(--color-border-strong);
  border-radius: 0.4rem;
  color: var(--color-text-muted);
  font-size: 0.6rem;
  font-weight: 800;
}

.router-link-active .nav-item__symbol {
  border-color: rgba(110, 231, 183, 0.48);
  color: var(--color-accent);
}

.app-sidebar__footer {
  display: grid;
  gap: 0.65rem;
  margin-top: auto;
  padding: 1rem 0.25rem 0;
  border-top: 1px solid var(--color-border);
}

.workspace-status {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  padding: 0.25rem 0.45rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.workspace-status__dot {
  width: 0.45rem;
  height: 0.45rem;
  border-radius: 50%;
  background: var(--color-accent-strong);
  box-shadow: 0 0 0 0.25rem rgba(52, 211, 153, 0.11);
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
    box-shadow: 1.5rem 0 4rem rgba(2, 6, 23, 0.35);
  }
}
</style>
