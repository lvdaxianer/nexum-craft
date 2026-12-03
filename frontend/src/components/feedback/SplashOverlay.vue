<script setup lang="ts">
import { useSplash } from '@/composables/useSplash'

const { splashState } = useSplash()
</script>

<template>
  <Transition name="splash-fade">
    <div v-if="splashState.visible" class="splash-overlay" role="status" aria-live="polite">
      <span class="splash-overlay__mark" aria-hidden="true">N</span>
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
  background:
    radial-gradient(50rem 30rem at 15% -10%, rgba(34, 197, 94, 0.3), transparent 60%),
    linear-gradient(150deg, #0b3d24, #0f5132 60%, #0a3520);
}

.splash-overlay__mark {
  display: grid;
  width: 3.4rem;
  height: 3.4rem;
  place-items: center;
  border-radius: 0.8rem;
  background: linear-gradient(160deg, var(--color-accent-strong), var(--color-accent));
  color: #fff;
  font-size: 1.5rem;
  font-weight: 900;
  animation: splash-breathe 1.6s ease-in-out infinite;
}

.splash-overlay__bar {
  position: relative;
  width: 9rem;
  height: 3px;
  overflow: hidden;
  border-radius: 3px;
  background: rgba(234, 255, 242, 0.18);
}

.splash-overlay__bar::after {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 40%;
  border-radius: 3px;
  background: linear-gradient(90deg, transparent, #7ef0ac, transparent);
  content: '';
  animation: splash-slide 1.2s ease-in-out infinite;
}

.splash-overlay__text {
  color: rgba(234, 255, 242, 0.75);
  font-size: 0.72rem;
  letter-spacing: 0.25em;
}

.splash-fade-enter-active,
.splash-fade-leave-active {
  transition: opacity 320ms ease;
}

.splash-fade-enter-from,
.splash-fade-leave-to {
  opacity: 0;
}

@keyframes splash-breathe {
  0%, 100% { transform: scale(1); box-shadow: 0 0 0 0 rgba(34, 197, 94, 0.45); }
  50% { transform: scale(1.06); box-shadow: 0 0 0 1.1rem rgba(34, 197, 94, 0); }
}

@keyframes splash-slide {
  0% { left: -40%; }
  100% { left: 100%; }
}
</style>
