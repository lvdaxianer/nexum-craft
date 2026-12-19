<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  open: boolean
  x: number
  y: number
  workspaceName: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ clone: []; rename: []; close: [] }>()
const renameButton = ref<HTMLButtonElement | null>(null)
const cloneButton = ref<HTMLButtonElement | null>(null)

const MENU_WIDTH = 200
const MENU_HEIGHT = 96
const VIEWPORT_GAP = 8

const menuStyle = computed(() => {
  const viewportWidth = typeof window === 'undefined' ? 1280 : window.innerWidth
  const viewportHeight = typeof window === 'undefined' ? 720 : window.innerHeight
  const maxLeft = Math.max(VIEWPORT_GAP, viewportWidth - MENU_WIDTH - VIEWPORT_GAP)
  const maxTop = Math.max(VIEWPORT_GAP, viewportHeight - MENU_HEIGHT - VIEWPORT_GAP)
  const left = Math.min(Math.max(props.x, VIEWPORT_GAP), maxLeft)
  const top = Math.min(Math.max(props.y, VIEWPORT_GAP), maxTop)
  return { left: `${left}px`, top: `${top}px` }
})

watch(() => props.open, (open) => {
  if (open) void nextTick(() => renameButton.value?.focus())
})
</script>

<template>
  <div
    v-if="open"
    class="workspace-context-menu"
    role="menu"
    :style="menuStyle"
    data-testid="workspace-context-menu"
    @pointerdown.stop
  >
    <button
      ref="renameButton"
      class="workspace-context-menu__item"
      type="button"
      role="menuitem"
      :aria-label="t('ws.renameAria', { name: workspaceName })"
      data-testid="workspace-context-rename"
      @click="emit('rename')"
    >{{ t('ws.rename') }}</button>
    <button
      ref="cloneButton"
      class="workspace-context-menu__item"
      type="button"
      role="menuitem"
      :aria-label="t('ws.cloneSessionAria', { name: workspaceName })"
      @click="emit('clone')"
    >{{ t('ws.cloneSession') }}</button>
  </div>
</template>

<style lang="scss" scoped>
.workspace-context-menu {
  position: fixed;
  z-index: 60;
  width: 11rem;
  padding: 0.3rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  box-shadow: var(--shadow-lg);
}

.workspace-context-menu__item {
  width: 100%;
  padding: 0.55rem 0.7rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-primary);
  cursor: pointer;
  font-size: 0.78rem;
  font-weight: 700;
  text-align: left;

  &:hover,
  &:focus-visible {
    outline: none;
    background: var(--color-accent-soft);
    color: var(--color-accent);
  }
}
</style>
