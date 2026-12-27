<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import { sessionRuntime } from './session-runtime'

const target = computed(() => sessionRuntime.activeTarget.value)
const slotAvailable = ref(false)
const teleportTarget = ref('body')
const STASH_SELECTOR = '#session-runtime-stash'
const activeKey = computed(() => target.value?.key ?? '')

const targetSelector = computed(() => target.value?.slotSelector || STASH_SELECTOR)

/**
 * 检查当前路由是否已经渲染出聊天挂载槽位。
 *
 * 槽位短暂不存在时先把当前聊天组件放入 stash，避免路由切换过程中丢失当前界面。
 * 会话切换会主动重建当前 ChatSurface；后端任务不依赖前端 SSE 存活，回来时由 state/messages/events 恢复。
 */
async function refreshSlotAvailability(): Promise<void> {
  await nextTick()
  const routeSlot = document.querySelector(targetSelector.value)
  const stash = document.querySelector(STASH_SELECTOR)
  slotAvailable.value = Boolean(routeSlot || stash)
  teleportTarget.value = routeSlot ? targetSelector.value : stash ? STASH_SELECTOR : ''
}

function slotTargetChanged(): boolean {
  const routeSlot = document.querySelector(targetSelector.value)
  const stash = document.querySelector(STASH_SELECTOR)
  const nextAvailable = Boolean(routeSlot || stash)
  const nextTarget = routeSlot ? targetSelector.value : stash ? STASH_SELECTOR : ''
  return nextAvailable !== slotAvailable.value || nextTarget !== teleportTarget.value
}

watch([targetSelector, target], refreshSlotAvailability, { immediate: true })

let domObserver: MutationObserver | null = null

onMounted(() => {
  domObserver = new MutationObserver(() => {
    if (slotTargetChanged()) void refreshSlotAvailability()
  })
  domObserver.observe(document.body, { childList: true, subtree: true })
  void refreshSlotAvailability()
})

onBeforeUnmount(() => {
  domObserver?.disconnect()
  sessionRuntime.deactivate()
})
</script>

<template>
  <Teleport :to="teleportTarget" :disabled="!slotAvailable">
    <div v-show="Boolean(activeKey)" class="session-runtime-host">
      <div v-if="target" :key="activeKey" class="session-runtime-host__entry">
        <AgentChatSurface
          :session-id="target.sessionId"
          :adapter="target.adapter"
          :title="target.title || ''"
          :composer-disabled-hint="target.composerDisabledHint"
        />
      </div>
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

.session-runtime-host__entry {
  display: flex;
  width: 100%;
  height: 100%;
  min-height: 0;
  flex-direction: column;
}
</style>
