<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import { sessionRuntime, sessionRuntimeAdapter } from './session-runtime'

const target = computed(() => sessionRuntime.activeTarget.value)
const sessionId = computed(() => target.value?.sessionId ?? '')
const targetSelector = computed(() => target.value?.slotSelector || 'body')
const slotAvailable = ref(false)

/**
 * 检查当前路由是否已经渲染出聊天挂载槽位。
 *
 * 槽位短暂不存在时保留聊天组件本身，避免切换路由时销毁并重新建立 SSE。
 */
async function refreshSlotAvailability(): Promise<void> {
  await nextTick()
  slotAvailable.value = Boolean(document.querySelector(targetSelector.value))
}

watch([targetSelector, target], refreshSlotAvailability, { immediate: true })

onBeforeUnmount(() => {
  sessionRuntime.deactivate()
})
</script>

<template>
  <Teleport :to="targetSelector" :disabled="!slotAvailable">
    <div v-show="Boolean(target)" class="session-runtime-host">
      <AgentChatSurface
        :session-id="sessionId"
        :adapter="sessionRuntimeAdapter"
        :title="target?.title || ''"
        :composer-disabled-hint="target?.composerDisabledHint"
      />
    </div>
  </Teleport>
</template>

<style scoped>
.session-runtime-host {
  display: block;
  width: 100%;
  height: 100%;
  min-height: 0;
}
</style>
