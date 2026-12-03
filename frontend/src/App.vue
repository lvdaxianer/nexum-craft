<script setup lang="ts">
import RouteProgress from '@/components/feedback/RouteProgress.vue'
import SplashOverlay from '@/components/feedback/SplashOverlay.vue'
</script>

<template>
  <RouteProgress />
  <RouterView />
  <SplashOverlay />
</template>
