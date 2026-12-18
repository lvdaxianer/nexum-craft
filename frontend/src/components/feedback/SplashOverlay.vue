<script setup lang="ts">
import { useSplash } from '@/composables/useSplash'

const { splashState } = useSplash()
</script>

<template>
  <Transition name="splash-fade">
    <div v-if="splashState.visible" class="splash-overlay" role="status" aria-live="polite">
      <span class="splash-overlay__mark" aria-hidden="true">云</span>
      <span class="splash-overlay__bar" aria-hidden="true"></span>
      <span class="splash-overlay__text">{{ splashState.message }}</span>
    </div>
  </Transition>
</template>

<style lang="scss" scoped>
.splash-overlay {
  position: fixed;
  z-index: 200;
  inset: 0;
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 1.1rem;
  background: var(--color-sidebar);
}

.splash-overlay__mark {
  display: grid;
  width: 3.4rem;
  height: 3.4rem;
  place-items: center;
  border-radius: 0.8rem;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 1.5rem;
  font-weight: 900;
}

.splash-overlay__bar {
  position: relative;
  width: 9rem;
  height: 3px;
  overflow: hidden;
  border-radius: 3px;
  background: var(--color-sidebar-active);
}

.splash-overlay__bar::after {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 40%;
  border-radius: 3px;
  background: #4ade80;
  content: '';
  animation: splash-slide 1.2s ease-in-out infinite;
}

.splash-overlay__text {
  color: var(--color-sidebar-text);
  font-size: 0.8rem;
  letter-spacing: 0.18em;
}

.splash-fade-enter-active,
.splash-fade-leave-active {
  transition: opacity 320ms ease;
}

.splash-fade-enter-from,
.splash-fade-leave-to {
  opacity: 0;
}

@keyframes splash-slide {
  0% { left: -40%; }
  100% { left: 100%; }
}
</style>
