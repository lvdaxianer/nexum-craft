<script setup lang="ts">
import type { DiffInput } from 'dinghai-diff-viewer'
import DiffViewer from './DiffViewer.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  open: boolean
  title: string
  subtitle?: string
  input: DiffInput | null
  view?: 'unified' | 'split'
}

const props = withDefaults(defineProps<Props>(), { subtitle: '', view: 'unified' })
const emit = defineEmits<{ close: [] }>()
</script>

<template>
  <Teleport to="body">
    <Transition name="diff-drawer">
      <div v-if="props.open" class="diff-drawer" role="presentation">
        <button class="diff-drawer__mask" type="button" :aria-label="t('cp.closeDiff')" @click="emit('close')"></button>
        <aside class="diff-drawer__panel" role="dialog" aria-modal="true" :aria-label="props.title">
          <header class="diff-drawer__head">
            <div class="diff-drawer__heading">
              <strong>{{ props.title }}</strong>
              <small v-if="props.subtitle">{{ props.subtitle }}</small>
            </div>
            <slot name="header-extra" />
            <button class="diff-drawer__close" type="button" :aria-label="t('common.close')" @click="emit('close')">×</button>
          </header>
          <div class="diff-drawer__body">
            <DiffViewer v-if="props.input" :input="props.input" theme="light" :view="props.view" />
          </div>
        </aside>
      </div>
    </Transition>
  </Teleport>
</template>

<style lang="scss" scoped>
.diff-drawer {
  position: fixed;
  z-index: 60;
  inset: 0;
}

.diff-drawer__mask {
  position: absolute;
  inset: 0;
  border: 0;
  background: var(--color-overlay);
  cursor: pointer;
}

.diff-drawer__panel {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  display: grid;
  width: min(48rem, 94vw);
  grid-template-rows: auto minmax(0, 1fr);
  border-left: 1px solid var(--color-border);
  background: var(--color-surface);
  box-shadow: -1.5rem 0 4rem rgba(15, 23, 18, 0.18);
}

.diff-drawer__head {
  display: flex;
  align-items: center;
  gap: 0.8rem;
  padding: 0.85rem 1.1rem;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface-inset);
}

.diff-drawer__heading {
  min-width: 0;
  flex: 1;
}

.diff-drawer__heading strong {
  display: block;
  color: var(--color-text-primary);
  font-size: 0.9rem;
}

.diff-drawer__heading small {
  display: block;
  margin-top: 0.2rem;
  color: var(--color-text-muted);
  font-size: 0.66rem;
}

.diff-drawer__close {
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 1.3rem;
  line-height: 1;
}

.diff-drawer__close:hover {
  color: var(--color-text-primary);
}

.diff-drawer__body {
  display: flex;
  min-height: 0;
  overflow: auto;
}

.diff-drawer-enter-active,
.diff-drawer-leave-active {
  transition: opacity 200ms ease;

  .diff-drawer__panel {
    transition: transform 220ms ease;
  }
}

.diff-drawer-enter-from,
.diff-drawer-leave-to {
  opacity: 0;

  .diff-drawer__panel {
    transform: translateX(2rem);
  }
}
</style>
