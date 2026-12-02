<script setup lang="ts">
import { shallowRef } from 'vue'
import AppHeader from '@/components/navigation/AppHeader.vue'
import AppSidebar from '@/components/navigation/AppSidebar.vue'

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
      aria-label="关闭导航"
      @click="closeSidebar"
    ></button>
    <div class="platform-layout__body">
      <AppHeader @toggle-sidebar="sidebarOpen = true" />
      <main class="platform-layout__main">
        <RouterView />
      </main>
    </div>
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
  flex: 1;
  flex-direction: column;
}

.platform-layout__main {
  width: min(100%, 96rem);
  flex: 1;
  margin: 0 auto;
  padding: clamp(1.25rem, 3vw, 2.2rem);
}

.platform-layout__scrim {
  position: fixed;
  z-index: 10;
  inset: 0;
  border: 0;
  background: var(--color-overlay);
}
</style>
