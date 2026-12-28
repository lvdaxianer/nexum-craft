<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import { sessionRuntime } from './session-runtime'

const target = computed(() => sessionRuntime.activeTarget.value)
const teleportTarget = shallowRef<HTMLElement>()
const STASH_SELECTOR = '#session-runtime-stash'
const activeKey = computed(() => target.value?.key ?? '')

const targetSelector = computed(() => target.value?.slotSelector || STASH_SELECTOR)

/**
 * 查找当前应承载聊天宿主的真实 DOM 元素，优先路由槽位，缺失时回退持久 stash。
 *
 * @returns 当前可用的挂载目标元素，均不存在时为 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function findMountTarget(): HTMLElement | undefined {
  const routeSlot = document.querySelector<HTMLElement>(targetSelector.value)
  // 路由槽位存在时直接使用真实元素引用，避免同 ID 字符串选择器无法感知槽位替换
  if (routeSlot) return routeSlot
  // 路由切换间隙回退到常驻 stash，保持宿主与聊天实例挂在文档内
  return document.querySelector<HTMLElement>(STASH_SELECTOR) ?? undefined
}

/**
 * 检查当前路由是否已渲染出新的聊天挂载槽位，并同步 Teleport 目标引用。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
async function refreshSlotAvailability(): Promise<void> {
  await nextTick()
  teleportTarget.value = findMountTarget()
}

/**
 * 按真实 DOM 节点引用判断挂载目标是否变化，覆盖旧槽被移除并新建同 ID 槽位的场景。
 *
 * @returns 当前解析出的挂载元素与 Teleport 目标引用不一致时为 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function slotTargetChanged(): boolean {
  return findMountTarget() !== teleportTarget.value
}

watch([targetSelector, target], refreshSlotAvailability, { immediate: true })

let domObserver: MutationObserver | null = null

onMounted(() => {
  domObserver = new MutationObserver(() => {
    // 只有挂载目标 DOM 引用变化时才重新同步，避免宿主自身插入触发无意义更新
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
  <Teleport v-if="teleportTarget" :to="teleportTarget">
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
  display: flex;
  width: 100%;
  height: 100%;
  min-height: 0;
  flex: 1;
  flex-direction: column;
}

.session-runtime-host__entry {
  display: flex;
  width: 100%;
  height: 100%;
  min-height: 0;
  flex: 1;
  flex-direction: column;
}
</style>
