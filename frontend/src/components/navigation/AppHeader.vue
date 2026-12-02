<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/modules/auth/stores/auth.store'

const emit = defineEmits<{ toggleSidebar: [] }>()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

async function logout() {
  authStore.logout()
  await router.push({ name: 'login' })
}
</script>

<template>
  <header class="app-header">
    <div class="app-header__leading">
      <button class="menu-button" type="button" aria-label="打开导航" @click="emit('toggleSidebar')">
        <span aria-hidden="true">☰</span>
      </button>
      <div>
        <p class="app-header__eyebrow">NEXUM CRAFT / PRIVATE INSTANCE</p>
        <h1>{{ route.meta.title || '工作台' }}</h1>
      </div>
    </div>

    <div class="app-header__actions">
      <div class="header-user">
        <span class="header-user__avatar" aria-hidden="true">{{ authStore.currentUser?.name.slice(0, 1) || '访' }}</span>
        <div class="header-user__meta">
          <strong>{{ authStore.currentUser?.name || '访客' }}</strong>
          <span>{{ authStore.currentUser?.roleName || '未登录' }}</span>
        </div>
      </div>
      <button class="logout-button" type="button" @click="logout">退出</button>
    </div>
  </header>
</template>

<style lang="scss" scoped>
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 5.15rem;
  padding: 1rem clamp(1rem, 3vw, 2rem);
  border-bottom: 1px solid var(--color-border);
  background: rgba(11, 17, 32, 0.72);
  backdrop-filter: blur(1.2rem);
}

.app-header__leading,
.app-header__actions,
.header-user {
  display: flex;
  align-items: center;
}

.app-header__leading {
  gap: 0.9rem;
}

.app-header__eyebrow {
  margin: 0 0 0.3rem;
  color: var(--color-text-muted);
  font-size: 0.62rem;
  letter-spacing: 0.1em;
}

.app-header h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.2rem, 3vw, 1.55rem);
  letter-spacing: -0.04em;
}

.menu-button,
.logout-button {
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
}

.menu-button {
  display: none;
  width: 2.5rem;
  height: 2.5rem;
}

.logout-button {
  min-height: 2.25rem;
  padding: 0 0.75rem;
  font-size: 0.78rem;
}

.logout-button:hover,
.menu-button:hover {
  border-color: rgba(110, 231, 183, 0.45);
  color: var(--color-accent);
}

.app-header__actions {
  gap: 1rem;
}

.header-user {
  gap: 0.65rem;
}

.header-user__avatar {
  display: grid;
  width: 2.25rem;
  height: 2.25rem;
  place-items: center;
  border: 1px solid rgba(110, 231, 183, 0.38);
  border-radius: 50%;
  background: rgba(110, 231, 183, 0.12);
  color: var(--color-accent);
  font-weight: 800;
}

.header-user__meta {
  display: grid;
  gap: 0.15rem;
}

.header-user__meta strong {
  color: var(--color-text-primary);
  font-size: 0.8rem;
}

.header-user__meta span {
  color: var(--color-text-muted);
  font-size: 0.68rem;
}

@media (max-width: 56rem) {
  .menu-button {
    display: grid;
    place-items: center;
  }
}

@media (max-width: 40rem) {
  .header-user__meta,
  .logout-button {
    display: none;
  }
}
</style>
