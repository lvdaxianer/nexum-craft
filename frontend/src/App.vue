<template>
  <main class="app-shell">
    <section class="app-shell__card" aria-labelledby="app-title">
      <p class="app-shell__eyebrow">PRIVATE AI CODING PLATFORM</p>
      <h1 id="app-title">Nexum Craft</h1>
      <p class="app-shell__description">
        企业私有化 AI Coding 工作台
      </p>
    </section>
  </main>
</template>

<style lang="scss">
.app-shell {
  display: grid;
  min-height: 100vh;
  place-items: center;
  padding: var(--space-6);
  background:
    radial-gradient(circle at 15% 20%, rgba(110, 231, 183, 0.14), transparent 34%),
    radial-gradient(circle at 85% 80%, rgba(96, 165, 250, 0.16), transparent 38%),
    var(--color-canvas);
}

.app-shell__card {
  width: min(100%, 34rem);
  padding: clamp(var(--space-6), 8vw, var(--space-10));
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-xl);
  background: rgba(17, 24, 39, 0.86);
  box-shadow: var(--shadow-xl);
  color: var(--color-text-primary);
  text-align: center;
  backdrop-filter: blur(18px);
}

.app-shell__eyebrow {
  margin: 0 0 var(--space-3);
  color: var(--color-accent);
  font-size: 0.72rem;
  font-weight: 700;
  letter-spacing: 0.16em;
}

.app-shell h1 {
  margin: 0;
  font-size: clamp(2.2rem, 8vw, 4rem);
  letter-spacing: -0.06em;
}

.app-shell__description {
  margin: var(--space-4) 0 0;
  color: var(--color-text-secondary);
  font-size: clamp(1rem, 2.5vw, 1.2rem);
}
</style>
