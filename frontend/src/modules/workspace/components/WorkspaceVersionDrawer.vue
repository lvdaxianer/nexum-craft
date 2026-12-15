<script setup lang="ts">
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import WorkspaceVersionTimeline from './WorkspaceVersionTimeline.vue'

/**
 * 工作区版本管理右侧抽屉。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
interface Props {
  workspaceId: string
  zIndex?: number
}

const props = withDefaults(defineProps<Props>(), { zIndex: 52 })
const emit = defineEmits<{ close: [] }>()
</script>

<template>
  <AppDrawer
    eyebrow="WORKSPACE / VERSION CONTROL"
    title="版本管理"
    width="48rem"
    :z-index="props.zIndex"
    :aria-label="`${props.workspaceId}版本管理`"
    data-testid="workspace-version-drawer"
    @close="emit('close')"
  >
    <WorkspaceVersionTimeline :workspace-id="props.workspaceId" :embedded="true" />
  </AppDrawer>
</template>
