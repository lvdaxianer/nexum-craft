<template>
  <div class="auth-layout">
    <div class="auth-layout__glow auth-layout__glow--top" aria-hidden="true"></div>
    <div class="auth-layout__glow auth-layout__glow--bottom" aria-hidden="true"></div>
    <RouterView />
  </div>
</template>

<style lang="scss" scoped>
.auth-layout {
  position: relative;
  display: grid;
  min-height: 100vh;
  overflow: hidden;
  place-items: center;
  padding: clamp(1rem, 4vw, 3rem);
  background: var(--color-canvas);
}

.auth-layout__glow {
  position: absolute;
  width: min(36rem, 80vw);
  aspect-ratio: 1;
  border-radius: 50%;
  filter: blur(1px);
  pointer-events: none;
}

.auth-layout__glow--top {
  top: -30%;
  left: -14%;
  background: radial-gradient(circle, var(--color-accent-soft-strong), transparent 68%);
}

.auth-layout__glow--bottom {
  right: -14%;
  bottom: -30%;
  background: radial-gradient(circle, var(--color-cool-soft), transparent 68%);
}
</style>
