<script setup lang="ts">
import { computed, KeepAlive } from 'vue'
import { useSessionMonitorStore } from '../monitor.store'
import { useSessionCachePreference } from '../cache-preference'
import { computeWarmKeepAliveMax, isHotSlotVisible, resolveActiveWarmKey } from '../chat-cache-manager'
import SessionFocusChatView from './SessionFocusChatView.vue'

const emit = defineEmits<{ loaded: [targetKey: string, title: string] }>()
const store = useSessionMonitorStore()
const pref = useSessionCachePreference()

const cacheState = computed(() => store.cacheState)
const hotKeys = computed(() => cacheState.value.hotTargetKeys)
const activeWarmKey = computed(() => resolveActiveWarmKey(cacheState.value))
const warmKeepAliveMax = computed(() => computeWarmKeepAliveMax(pref.cacheLimit.value, hotKeys.value.length))

/**
 * 热槽或温槽子视图加载成功后向上冒泡对应目标键与标题。
 *
 * @param targetKey 子视图目标键
 * @param title 解析出的会话标题
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function forwardLoaded(targetKey: string | null, title: string): void {
  if (targetKey) emit('loaded', targetKey, title)
}
</script>

<template>
  <div class="session-focus-chat-host" data-testid="chat-host">
    <div
      v-for="key in hotKeys"
      v-show="isHotSlotVisible(cacheState, key)"
      :key="key"
      class="session-focus-hot-slot"
      :data-hot-key="key"
    >
      <SessionFocusChatView :target-key="key" @loaded="(title: string) => forwardLoaded(key, title)" />
    </div>
    <KeepAlive :max="warmKeepAliveMax" :include="['SessionFocusChatView']">
      <SessionFocusChatView
        v-if="activeWarmKey"
        :key="activeWarmKey"
        :target-key="activeWarmKey"
        @loaded="(title: string) => forwardLoaded(activeWarmKey, title)"
      />
    </KeepAlive>
  </div>
</template>

<style lang="scss" scoped>
.session-focus-chat-host { position: relative; flex: 1; min-width: 0; min-height: 0; overflow: hidden; }
.session-focus-hot-slot { position: absolute; inset: 0; }
</style>
