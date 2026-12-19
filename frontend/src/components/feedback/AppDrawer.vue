<script lang="ts">
// 模块级抽屉栈：ESC 只关闭最上层抽屉，嵌套场景不会一并关闭
const drawerStack: symbol[] = []
</script>

<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  title: string
  eyebrow?: string
  width?: string
  zIndex?: number
  ariaLabel?: string
}

const props = withDefaults(defineProps<Props>(), { width: '26rem', zIndex: 40 })
const emit = defineEmits<{ close: [] }>()

defineOptions({ inheritAttrs: false })

const stackId = Symbol('app-drawer')

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && drawerStack[drawerStack.length - 1] === stackId) {
    emit('close')
  }
}

onMounted(() => {
  drawerStack.push(stackId)
  window.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  const index = drawerStack.indexOf(stackId)
  if (index >= 0) drawerStack.splice(index, 1)
  window.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <div class="app-drawer-scrim" :style="{ zIndex: props.zIndex - 1 }" aria-hidden="true" @click="emit('close')" />
  <Transition name="app-drawer" appear>
    <aside
      class="app-drawer"
      role="dialog"
      aria-modal="true"
      :aria-label="ariaLabel ?? title"
      :style="{ zIndex: props.zIndex, width: `min(${width}, 94vw)` }"
      v-bind="$attrs"
    >
      <header class="app-drawer__header">
        <div class="app-drawer__heading">
          <p v-if="eyebrow" class="app-drawer__eyebrow">{{ eyebrow }}</p>
          <slot name="title"><h2>{{ title }}</h2></slot>
        </div>
        <button class="app-drawer__close" type="button" :aria-label="t('ws.closeDrawerAria')" @click="emit('close')">✕</button>
      </header>
      <div v-if="$slots.subheader" class="app-drawer__subheader">
        <slot name="subheader" />
      </div>
      <div class="app-drawer__body">
        <slot />
      </div>
    </aside>
  </Transition>
</template>

<style lang="scss" scoped>
.app-drawer-scrim {
  position: fixed;
  inset: 0;
  background: var(--color-overlay);
}

.app-drawer {
  position: fixed;
  top: 0;
  right: 0;
  bottom: 0;
  display: flex;
  flex-direction: column;
  border-left: 1px solid var(--color-border-strong);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl);
}

.app-drawer__header {
  display: flex;
  align-items: start;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 1.1rem 1.1rem 0.85rem;
}

.app-drawer__eyebrow {
  margin: 0 0 0.4rem;
  color: var(--color-accent);
  font-size: 0.62rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.app-drawer__heading h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.05rem;
}

.app-drawer__close {
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 1rem;
}

.app-drawer__close:hover { color: var(--color-accent); }

.app-drawer__subheader {
  padding: 0 1.1rem 0.85rem;
}

.app-drawer__body {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 0.85rem;
  overflow-y: auto;
  padding: 0 1.1rem 1.1rem;
}

.app-drawer-enter-active,
.app-drawer-leave-active {
  transition: transform 220ms ease, opacity 220ms ease;
}

.app-drawer-enter-from,
.app-drawer-leave-to {
  opacity: 0.4;
  transform: translateX(100%);
}
</style>
