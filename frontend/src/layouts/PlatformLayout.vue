<script setup lang="ts">
import { shallowRef } from 'vue'
import AppHeader from '@/components/navigation/AppHeader.vue'
import AppSidebar from '@/components/navigation/AppSidebar.vue'
import SessionFocusDock from '@/modules/session-focus/components/SessionFocusDock.vue'
import SessionRuntimeHost from '@/modules/session/session-runtime/SessionRuntimeHost.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const sidebarOpen = shallowRef(false)

function closeSidebar() {
  sidebarOpen.value = false
}
</script>

<template>
  <div class="platform-layout">
    <AppSidebar :open="sidebarOpen" @close="closeSidebar" />
    <button
      v-if="sidebarOpen"
      class="platform-layout__scrim"
      type="button"
      :aria-label="t('cp.closeNav')"
      @click="closeSidebar"
    ></button>
    <div class="platform-layout__body">
      <AppHeader @toggle-sidebar="sidebarOpen = true" />
      <main class="platform-layout__main">
        <RouterView v-slot="{ Component }">
          <Transition name="page-shift" mode="out-in">
            <component :is="Component" />
          </Transition>
        </RouterView>
      </main>
    </div>
    <div id="session-runtime-stash" class="session-runtime-stash" aria-hidden="true"></div>
    <SessionRuntimeHost />
    <SessionFocusDock />
  </div>
</template>

<style lang="scss" scoped>
.platform-layout {
  display: flex;
  min-height: 100vh;
  background: var(--color-canvas);
}

.platform-layout__body {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex: 1;
  flex-direction: column;
}

.platform-layout__main {
  width: min(100%, 106.67rem);
  min-height: 0;
  flex: 1;
  margin: 0 auto;
  padding: clamp(0.75rem, 1.5vw, 1rem) clamp(0.75rem, 2vw, 1.25rem);
}

.platform-layout__scrim {
  position: fixed;
  z-index: 10;
  inset: 0;
  border: 0;
  background: var(--color-overlay);
}

.session-runtime-stash {
  position: fixed;
  z-index: -1;
  width: 1px;
  height: 1px;
  overflow: hidden;
  pointer-events: none;
  opacity: 0;
}

/* 路由页面切换过渡 */
.page-shift-enter-active {
  transition: opacity 180ms ease, transform 180ms ease;
}

.page-shift-leave-active {
  transition: opacity 120ms ease, transform 120ms ease;
}

.page-shift-enter-from {
  transform: translateY(0.5rem);
  opacity: 0;
}

.page-shift-leave-to {
  transform: translateY(-0.3rem);
  opacity: 0;
}

@media (prefers-reduced-motion: reduce) {
  .page-shift-enter-active,
  .page-shift-leave-active {
    transition: none;
  }
}
</style>
