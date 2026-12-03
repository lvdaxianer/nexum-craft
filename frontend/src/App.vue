<script setup lang="ts">
import RouteProgress from '@/components/feedback/RouteProgress.vue'
import SplashOverlay from '@/components/feedback/SplashOverlay.vue'
import GlobalLoadingIndicator from '@/components/feedback/GlobalLoadingIndicator.vue'
</script>

<template>
  <RouteProgress />
  <GlobalLoadingIndicator />
  <RouterView />
  <SplashOverlay />
</template>
