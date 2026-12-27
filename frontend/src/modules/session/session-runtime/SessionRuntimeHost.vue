<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, shallowRef, watch } from 'vue'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import { sessionRuntime, type SessionRuntimeTarget } from './session-runtime'

const target = computed(() => sessionRuntime.activeTarget.value)
const slotAvailable = ref(false)
const teleportTarget = ref('body')
const STASH_SELECTOR = '#session-runtime-stash'
const cachedTargets = shallowRef<SessionRuntimeTarget[]>([])
const activeKey = computed(() => target.value?.key ?? '')

/**
 * 为每个聊天目标保留一个独立的 ChatSurface 实例，切换时只改变可见性。
 *
 * @param nextTarget 当前激活目标
 * @return 无返回值
 */
function rememberTarget(nextTarget: SessionRuntimeTarget | null): void {
  if (!nextTarget) return
  const existingIndex = cachedTargets.value.findIndex((item) => item.key === nextTarget.key)
  if (existingIndex === -1) {
    cachedTargets.value = [...cachedTargets.value, nextTarget]
    return
  }
  if (cachedTargets.value[existingIndex] === nextTarget) return
  const nextTargets = [...cachedTargets.value]
  nextTargets[existingIndex] = nextTarget
  cachedTargets.value = nextTargets
}

const targetSelector = computed(() => target.value?.slotSelector || STASH_SELECTOR)

/**
 * 检查当前路由是否已经渲染出聊天挂载槽位。
 *
 * 槽位短暂不存在时保留聊天组件本身，避免切换路由时销毁并重新建立 SSE。
 */
async function refreshSlotAvailability(): Promise<void> {
  await nextTick()
  const routeSlot = document.querySelector(targetSelector.value)
  const stash = document.querySelector(STASH_SELECTOR)
  slotAvailable.value = Boolean(routeSlot || stash)
  teleportTarget.value = routeSlot ? targetSelector.value : stash ? STASH_SELECTOR : ''
}

watch([targetSelector, target], refreshSlotAvailability, { immediate: true })
watch(target, rememberTarget, { immediate: true })

let domObserver: MutationObserver | null = null

onMounted(() => {
  domObserver = new MutationObserver(() => void refreshSlotAvailability())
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
      <div
        v-for="entry in cachedTargets"
        :key="entry.key"
        v-show="entry.key === activeKey"
        class="session-runtime-host__entry"
      >
        <AgentChatSurface
          :session-id="entry.sessionId"
          :adapter="entry.adapter"
          :title="entry.title || ''"
          :composer-disabled-hint="entry.composerDisabledHint"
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
