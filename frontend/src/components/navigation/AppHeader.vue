<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { ElButton } from 'element-plus'

const emit = defineEmits<{ toggleSidebar: [] }>()
const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

async function logout() {
  await authStore.logout()
  await router.push({ name: 'login' })
}
</script>

<template>
  <header class="app-header">
    <div class="app-header__leading">
      <ElButton class="menu-button" aria-label="打开导航" @click="emit('toggleSidebar')">
        <span aria-hidden="true">☰</span>
      </ElButton>
      <div>
        <p class="app-header__eyebrow">NEXUM CRAFT / PRIVATE INSTANCE</p>
        <h1>{{ route.meta.title || '工作台' }}</h1>
      </div>
    </div>

    <div class="app-header__actions">
      <span class="env-badge">私有化实例 · 运行中</span>
      <div class="header-user">
        <span class="header-user__avatar" aria-hidden="true">{{ authStore.currentUser?.name.slice(0, 1) || '访' }}</span>
        <div class="header-user__meta">
          <strong>{{ authStore.currentUser?.name || '访客' }}</strong>
          <span>{{ authStore.currentUser?.roleName || '未登录' }}</span>
        </div>
      </div>
      <ElButton class="logout-button" :loading="authStore.isLoggingOut" :disabled="authStore.isLoggingOut" @click="logout">
        {{ authStore.isLoggingOut ? '正在退出…' : '退出' }}
      </ElButton>
    </div>
  </header>
</template>

<style lang="scss" scoped>
.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 5.75rem;
  padding: 0 clamp(1rem, 3vw, 2.2rem);
  border-bottom: 1px solid var(--color-border);
  background: var(--color-header);
  backdrop-filter: blur(1rem);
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
  margin: 0 0 0.35rem;
  color: var(--color-text-muted);
  font-size: 0.62rem;
  letter-spacing: 0.16em;
}

.app-header h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.3rem, 3vw, 1.55rem);
  letter-spacing: -0.03em;
}

.menu-button,
.logout-button {
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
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
  min-height: 2.3rem;
  padding: 0 0.9rem;
  font-size: 0.76rem;
}

.logout-button:hover,
.menu-button:hover {
  border-color: var(--color-accent-line);
  color: var(--color-accent);
}

.app-header__actions {
  gap: 1.1rem;
}

.env-badge {
  padding: 0.32rem 0.7rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-pill);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.66rem;
  font-weight: 800;
  letter-spacing: 0.08em;
  white-space: nowrap;
}

.header-user {
  gap: 0.7rem;
}

.header-user__avatar {
  display: grid;
  width: 2.4rem;
  height: 2.4rem;
  place-items: center;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  background: var(--color-surface-raised);
  color: var(--color-accent);
  font-weight: 800;
}

.header-user__meta {
  display: grid;
  gap: 0.15rem;
}

.header-user__meta strong {
  color: var(--color-text-primary);
  font-size: 0.82rem;
}

.header-user__meta span {
  color: var(--color-text-muted);
  font-size: 0.66rem;
}

@media (max-width: 56rem) {
  .menu-button {
    display: grid;
    place-items: center;
  }

  .env-badge {
    display: none;
  }
}

@media (max-width: 40rem) {
  .header-user__meta,
  .logout-button {
    display: none;
  }
}
</style>
