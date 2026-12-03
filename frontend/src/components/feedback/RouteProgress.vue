<script setup lang="ts">
import { onBeforeUnmount, shallowRef } from 'vue'
import { useRouter } from 'vue-router'

type ProgressState = 'idle' | 'running' | 'done'

const MIN_VISIBLE_MS = 500
const DONE_DURATION_MS = 400

const router = useRouter()
const state = shallowRef<ProgressState>('idle')
let startedAt = 0
let doneTimer: ReturnType<typeof setTimeout> | undefined
let idleTimer: ReturnType<typeof setTimeout> | undefined

const removeBeforeGuard = router.beforeEach(() => {
  clearTimeout(doneTimer)
  clearTimeout(idleTimer)
  startedAt = Date.now()
  state.value = 'running'
})

const removeAfterHook = router.afterEach(() => {
  if (state.value !== 'running') return
  const remaining = Math.max(0, MIN_VISIBLE_MS - (Date.now() - startedAt))
  doneTimer = setTimeout(() => {
    state.value = 'done'
    idleTimer = setTimeout(() => { state.value = 'idle' }, DONE_DURATION_MS)
  }, remaining)
})

onBeforeUnmount(() => {
  removeBeforeGuard()
  removeAfterHook()
  clearTimeout(doneTimer)
  clearTimeout(idleTimer)
})
</script>

<template>
  <div v-if="state !== 'idle'" class="route-progress" :class="`is-${state}`" role="presentation"></div>
</template>

<style lang="scss" scoped>
.route-progress {
  position: fixed;
  z-index: 100;
  top: 0;
  left: 0;
  width: 0;
  height: 2px;
  background: linear-gradient(90deg, var(--color-accent), var(--color-accent-strong));
  box-shadow: 0 0 0.6rem var(--color-accent-line);
  pointer-events: none;
}

.route-progress.is-running {
  animation: route-progress-run 1.2s cubic-bezier(0.22, 0.61, 0.36, 1) forwards;
}

.route-progress.is-done {
  width: 100%;
  opacity: 0;
  transition: width 200ms ease, opacity 300ms ease 120ms;
}

@keyframes route-progress-run {
  0% { width: 0; }
  100% { width: 82%; }
}
</style>
