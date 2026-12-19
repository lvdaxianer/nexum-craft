<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import en from 'element-plus/es/locale/lang/en'
import RouteProgress from '@/components/feedback/RouteProgress.vue'
import SplashOverlay from '@/components/feedback/SplashOverlay.vue'
import GlobalLoadingIndicator from '@/components/feedback/GlobalLoadingIndicator.vue'
import { useI18n } from '@/i18n'

const { locale } = useI18n()
const elementLocale = computed(() => (locale.value === 'en' ? en : zhCn))

function preventContextMenu(event: MouseEvent): void {
  event.preventDefault()
}

onMounted(() => window.addEventListener('contextmenu', preventContextMenu))
onBeforeUnmount(() => window.removeEventListener('contextmenu', preventContextMenu))
</script>

<template>
  <ElConfigProvider :locale="elementLocale">
    <RouteProgress />
    <GlobalLoadingIndicator />
    <RouterView />
    <SplashOverlay />
  </ElConfigProvider>
</template>
