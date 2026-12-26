<script setup lang="ts">
import { ElInputNumber } from 'element-plus'
import { useI18n } from '@/i18n'
import { MAX_CHAT_CACHE_LIMIT, MIN_CHAT_CACHE_LIMIT } from '../constants'
import { useSessionCachePreference } from '../cache-preference'

const { t } = useI18n()
const pref = useSessionCachePreference()

/**
 * ElInputNumber 变更时写入本机缓存上限（即时作用于 KeepAlive 温缓存上限）。
 *
 * @param value 输入数字或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function onLimitChange(value: number | undefined): void {
  if (typeof value === 'number') pref.setChatCacheLimit(value)
}
</script>

<template>
  <div class="session-cache-pref" data-testid="session-cache-preference" @click.stop>
    <div class="session-cache-pref__row">
      <span class="session-cache-pref__label">{{ t('sessionFocus.cacheLimitLabel') }}</span>
      <ElInputNumber
        :model-value="pref.cacheLimit.value"
        :min="MIN_CHAT_CACHE_LIMIT"
        :max="MAX_CHAT_CACHE_LIMIT"
        size="small"
        controls-position="right"
        :aria-label="t('sessionFocus.cacheLimitLabel')"
        data-testid="chat-cache-limit-input"
        @change="onLimitChange"
      />
    </div>
    <p class="session-cache-pref__hint">{{ t('sessionFocus.cacheLimitHint') }}</p>
  </div>
</template>

<style lang="scss" scoped>
.session-cache-pref { padding: 0.6rem 1rem 0.7rem; border-top: 1px solid var(--color-border); }
.session-cache-pref__row { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
.session-cache-pref__label { color: var(--color-text-primary); font-size: 0.78rem; font-weight: 600; }
.session-cache-pref :deep(.el-input-number) { width: 7.2rem; }
.session-cache-pref__hint { margin: 0.35rem 0 0; color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.4; }
</style>
