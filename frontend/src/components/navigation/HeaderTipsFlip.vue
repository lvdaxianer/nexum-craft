<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, shallowRef } from 'vue'
import { useI18n } from '@/i18n'

const TIP_ROTATE_INTERVAL_MS = 2000

const TIP_MESSAGE_KEYS = [
  'header.tipSkill',
  'header.tipPlanBuild',
  'header.tipGoalMode',
  'header.tipFullAccess',
  'header.tipSteer',
  'header.tipDockDrag',
  'header.tipSessionManage',
  'header.tipAttachment',
  'header.tipNotify',
] as const

const { t } = useI18n()
const activeIndex = shallowRef(0)
const isPaused = shallowRef(false)
let rotateTimer: ReturnType<typeof setInterval> | undefined

const currentTip = computed(() => t(TIP_MESSAGE_KEYS[activeIndex.value % TIP_MESSAGE_KEYS.length] ?? TIP_MESSAGE_KEYS[0]))

/**
 * 切换到下一条小技巧，当前条目向上滚出、下一条从下方滚入。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function goNextTip(): void {
  activeIndex.value = (activeIndex.value + 1) % TIP_MESSAGE_KEYS.length
}

/**
 * 定时轮询时仅在非悬停且页面可见时推进，避免打扰正在阅读的用户。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function tickAutoRotate(): void {
  if (isPaused.value || document.hidden) return
  goNextTip()
}

onMounted(() => {
  rotateTimer = setInterval(tickAutoRotate, TIP_ROTATE_INTERVAL_MS)
})

onBeforeUnmount(() => {
  if (rotateTimer !== undefined) clearInterval(rotateTimer)
  rotateTimer = undefined
})
</script>

<template>
  <div
    class="header-tips-flip"
    role="region"
    :aria-label="t('header.tipsRegionLabel')"
    data-testid="header-tips-flip"
    @mouseenter="isPaused = true"
    @mouseleave="isPaused = false"
  >
    <span class="header-tips-flip__badge">{{ t('header.tipsBadge') }}</span>
    <div class="header-tips-flip__stage" :title="currentTip">
      <Transition name="tip-roll" mode="out-in">
        <span :key="activeIndex" class="header-tips-flip__item" data-testid="header-tip-text">
          {{ currentTip }}
        </span>
      </Transition>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.header-tips-flip {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  width: 100%;
  max-width: 36rem;
  height: 2.05rem;
  padding: 0 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-pill);
  background: var(--color-surface-inset);
  color: var(--color-text-secondary);
}

.header-tips-flip__badge {
  flex: none;
  padding: 0.08rem 0.42rem;
  border-radius: var(--radius-pill);
  background: var(--color-accent-soft);
  color: var(--color-accent-strong);
  font-size: 0.68rem;
  font-weight: 700;
  line-height: 1.5;
  white-space: nowrap;
}

.header-tips-flip__stage {
  position: relative;
  flex: 1;
  min-width: 0;
  height: 100%;
  overflow: hidden;
}

.header-tips-flip__item {
  display: block;
  overflow: hidden;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  line-height: 2rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.tip-roll-enter-active,
.tip-roll-leave-active {
  transition: transform 320ms cubic-bezier(0.22, 1, 0.36, 1), opacity 240ms ease;
}

.tip-roll-enter-from {
  opacity: 0;
  transform: translateY(100%);
}

.tip-roll-leave-to {
  opacity: 0;
  transform: translateY(-100%);
}

@media (prefers-reduced-motion: reduce) {
  .tip-roll-enter-active,
  .tip-roll-leave-active {
    transition: opacity 120ms ease;
  }

  .tip-roll-enter-from,
  .tip-roll-leave-to {
    transform: none;
  }
}
</style>
