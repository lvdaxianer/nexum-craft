<script setup lang="ts">
import { useI18n } from '@/i18n'

interface Props {
  open: boolean
  title: string
  statusLabel: string
  statusTone: string
  isHot: boolean
  workbenchPath: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; toggleHot: []; openWorkbench: [] }>()
const { t } = useI18n()
</script>

<template>
  <aside
    class="session-focus-drawer"
    :class="{ 'is-open': props.open }"
    role="dialog"
    aria-modal="false"
    :aria-label="props.title || t('sessionFocus.defaultTitle')"
    data-testid="session-focus-drawer"
  >
    <header class="session-focus-drawer__head">
      <h2 class="session-focus-drawer__title" :title="props.title">{{ props.title || t('sessionFocus.defaultTitle') }}</h2>
      <span v-if="props.statusLabel" class="session-focus-drawer__status" :class="`is-${props.statusTone}`">
        <i class="status-dot" aria-hidden="true"></i>{{ props.statusLabel }}
      </span>
      <span class="session-focus-drawer__spacer"></span>
      <button
        v-if="props.open"
        type="button"
        class="drawer-action-btn"
        :class="{ 'is-active': props.isHot }"
        :aria-pressed="props.isHot"
        :title="props.isHot ? t('sessionFocus.unpinHot') : t('sessionFocus.pinHot')"
        :aria-label="props.isHot ? t('sessionFocus.unpinHot') : t('sessionFocus.pinHot')"
        data-testid="toggle-hot-cache"
        @click="emit('toggleHot')"
      >{{ props.isHot ? '★' : '☆' }}</button>
      <button
        v-if="props.workbenchPath"
        type="button"
        class="drawer-action-btn is-workbench"
        @click="emit('openWorkbench')"
      >{{ t('sessionFocus.openWorkbench') }} <span aria-hidden="true">↗</span></button>
      <button
        type="button"
        class="drawer-close-btn"
        data-testid="close-focus-drawer"
        :aria-label="t('sessionFocus.closeDrawer')"
        :title="t('sessionFocus.closeDrawer')"
        @click="emit('close')"
      >✕</button>
    </header>
    <div class="session-focus-drawer__body">
      <slot />
    </div>
  </aside>
</template>

<style lang="scss" scoped>
.session-focus-drawer {
  position: relative;
  flex: 0 0 var(--drawer-w);
  width: var(--drawer-w);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  margin-left: 0;
  margin-right: calc(-1 * var(--drawer-w));
  border: 1px solid var(--color-border-strong);
  border-radius: 12px;
  background: var(--color-surface);
  box-shadow: var(--shadow-drawer, -12px 0 34px rgba(15, 23, 18, 0.14));
  transform: translateX(16px);
  visibility: hidden;
  pointer-events: none;
  transition: transform 220ms ease, margin-left 220ms ease, margin-right 220ms ease, visibility 0s linear 220ms;
}
.session-focus-drawer.is-open {
  margin-left: 12px;
  margin-right: 0;
  transform: translateX(0);
  visibility: visible;
  pointer-events: auto;
  transition: transform 220ms ease, margin-left 220ms ease, margin-right 220ms ease, visibility 0s linear 0s;
}
.session-focus-drawer__head {
  flex: none;
  display: flex;
  align-items: center;
  gap: 0.55rem;
  min-height: 3.25rem;
  padding: 0 0.75rem 0 1rem;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface);
}
.session-focus-drawer__title {
  max-width: 20rem;
  overflow: hidden;
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.9rem;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.session-focus-drawer__status { display: inline-flex; align-items: center; gap: 0.3rem; font-size: 0.76rem; font-weight: 600; white-space: nowrap; }
.status-dot { width: 0.42rem; height: 0.42rem; border-radius: 50%; background: currentcolor; }
.session-focus-drawer__status.is-running { color: var(--color-cool); }
.session-focus-drawer__status.is-waiting { color: var(--color-warning); }
.session-focus-drawer__status.is-done { color: var(--color-accent-strong); }
.session-focus-drawer__status.is-failed { color: var(--color-danger); }
.session-focus-drawer__status.is-idle { color: var(--color-text-muted); }
.session-focus-drawer__spacer { flex: 1; }
.drawer-action-btn {
  height: 1.85rem;
  padding: 0 0.5rem;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  white-space: nowrap;
  cursor: pointer;
}
.drawer-action-btn:hover { background: var(--color-surface-raised); }
.drawer-action-btn.is-active { color: var(--color-warning); }
.drawer-action-btn.is-workbench { border-color: var(--color-border); background: var(--color-surface-inset); color: var(--color-accent-strong); font-weight: 600; }
.drawer-close-btn {
  width: 1.85rem;
  height: 1.85rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  font-size: 0.9rem;
  cursor: pointer;
}
.drawer-close-btn:hover { background: var(--color-surface-raised); color: var(--color-text-primary); }
.session-focus-drawer__body { position: relative; display: flex; min-height: 0; flex: 1; flex-direction: column; background: var(--color-surface); }
@media (prefers-reduced-motion: reduce) {
  .session-focus-drawer, .session-focus-drawer.is-open { transition: none; }
}
</style>
