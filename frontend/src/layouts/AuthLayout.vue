<script setup lang="ts">
import { useI18n } from '@/i18n'

const { t } = useI18n()

const features = [
  { icon: '☁', titleKey: 'auth.features.persistence.title', descKey: 'auth.features.persistence.desc' },
  { icon: '⚡', titleKey: 'auth.features.scenarios.title', descKey: 'auth.features.scenarios.desc' },
  { icon: '⌨', titleKey: 'auth.features.controlled.title', descKey: 'auth.features.controlled.desc' },
  { icon: '📊', titleKey: 'auth.features.token.title', descKey: 'auth.features.token.desc' },
  { icon: '🧠', titleKey: 'auth.features.rsi.title', descKey: 'auth.features.rsi.desc' },
  { icon: '⛨', titleKey: 'auth.features.governance.title', descKey: 'auth.features.governance.desc' },
]
</script>

<template>
  <div class="auth-layout">
    <aside class="auth-brand" :aria-label="t('auth.brandAria')">
      <div class="auth-brand__logo">
        <span class="auth-brand__mark" aria-hidden="true">云</span>
        <div>
          <strong>{{ t('brand.name') }}</strong>
          <span>{{ t('brand.tagline') }}</span>
        </div>
      </div>

      <div class="auth-brand__hero">
        <p class="auth-brand__eyebrow">{{ t('auth.eyebrow') }}</p>
        <h1>{{ t('auth.heroTitle1') }}<br />{{ t('auth.heroTitle2') }}</h1>
        <p>{{ t('auth.heroDesc') }}</p>
        <div class="auth-brand__features">
          <div v-for="feature in features" :key="feature.titleKey" class="auth-feature">
            <span class="auth-feature__icon" aria-hidden="true">{{ feature.icon }}</span>
            <div>
              <strong>{{ t(feature.titleKey) }}</strong>
              <span>{{ t(feature.descKey) }}</span>
            </div>
          </div>
        </div>
      </div>

      <div class="auth-brand__footer">
        <span>{{ t('auth.version') }}</span>
        <span>{{ t('auth.internalOnly') }}</span>
      </div>
    </aside>

    <main class="auth-main">
      <RouterView />
    </main>
  </div>
</template>

<style lang="scss" scoped>
.auth-layout {
  display: flex;
  min-height: 100vh;
}

.auth-brand {
  position: relative;
  display: flex;
  width: 46%;
  flex-direction: column;
  justify-content: space-between;
  gap: 2rem;
  padding: clamp(1.5rem, 3.5vw, 3.5rem) clamp(1.5rem, 3.5vw, 3.5rem) clamp(1.2rem, 2.5vw, 2.5rem);
  overflow: hidden;
  background-color: var(--color-sidebar);
  background-image:
    linear-gradient(var(--color-sidebar-border) 1px, transparent 1px),
    linear-gradient(90deg, var(--color-sidebar-border) 1px, transparent 1px);
  background-size: 3rem 3rem;
  color: var(--color-sidebar-text);
}

.auth-brand__logo {
  position: relative;
  display: flex;
  align-items: center;
  gap: 0.8rem;
}

.auth-brand__mark {
  display: grid;
  width: 2.9rem;
  height: 2.9rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: 0.6rem;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 1.3rem;
  font-weight: 900;
}

.auth-brand__logo strong {
  font-size: 1.1rem;
  letter-spacing: 0.02em;
}

.auth-brand__logo span {
  display: block;
  margin-top: 0.2rem;
  color: var(--color-sidebar-muted);
  font-size: 0.68rem;
  letter-spacing: 0.18em;
}

.auth-brand__hero {
  position: relative;
  max-width: 30rem;
}

.auth-brand__eyebrow {
  margin: 0 0 1.1rem;
  color: var(--color-sidebar-muted);
  font-size: 0.73rem;
  font-weight: 700;
  letter-spacing: 0.18em;
}

.auth-brand__hero h1 {
  margin: 0;
  font-size: clamp(1.9rem, 3.2vw, 2.7rem);
  letter-spacing: -0.04em;
  line-height: 1.18;
}

.auth-brand__hero > p {
  margin: 1.1rem 0 0;
  color: var(--color-sidebar-text);
  font-size: 0.87rem;
  line-height: 1.7;
}

.auth-brand__features {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.8rem;
  margin-top: 2.2rem;
}

.auth-feature {
  display: flex;
  align-items: flex-start;
  gap: 0.7rem;
  padding: 0.8rem 0.85rem;
  border: 1px solid var(--color-sidebar-border);
  border-radius: 0.7rem;
  background: var(--color-sidebar-hover);
}

.auth-feature__icon {
  display: grid;
  width: 2rem;
  height: 2rem;
  flex: 0 0 auto;
  place-items: center;
  border: 1px solid var(--color-sidebar-border);
  border-radius: 0.55rem;
  background: var(--color-sidebar-active);
  color: var(--color-sidebar-text);
  font-size: 0.8rem;
}

.auth-feature strong {
  display: block;
  font-size: 0.8rem;
}

.auth-feature span:not(.auth-feature__icon) {
  display: block;
  margin-top: 0.25rem;
  color: var(--color-sidebar-muted);
  font-size: 0.73rem;
  line-height: 1.55;
}

.auth-brand__footer {
  position: relative;
  display: flex;
  justify-content: space-between;
  color: var(--color-sidebar-muted);
  font-size: 0.73rem;
  letter-spacing: 0.08em;
}

.auth-main {
  display: grid;
  flex: 1;
  min-width: 0;
  place-items: center;
  padding: clamp(1.5rem, 4vw, 3rem);
  background: var(--color-canvas);
}

@media (max-width: 56rem) {
  .auth-layout {
    flex-direction: column;
  }

  .auth-brand {
    width: 100%;
    padding: 1.5rem 1.5rem 1.8rem;
  }

  .auth-brand__features,
  .auth-brand__footer,
  .auth-brand__hero > p {
    display: none;
  }

  .auth-brand__hero h1 {
    font-size: 1.5rem;
  }

  .auth-brand__eyebrow {
    margin-bottom: 0.6rem;
  }

  .auth-main {
    padding: 2rem 1.25rem 3rem;
  }
}
</style>
