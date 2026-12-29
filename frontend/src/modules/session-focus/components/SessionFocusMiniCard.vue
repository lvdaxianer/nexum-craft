<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from '@/i18n'
import { useCardPreference } from '../card-preference'
import { selectMiniCardGroups } from '../mini-card-groups'
import { monitorStatusLabel, monitorStatusTone } from '../labels'
import { useSessionMonitorStore } from '../monitor.store'
import type { SessionMonitorItem } from '../types'

const props = withDefaults(defineProps<{ currentTargetKey?: string }>(), { currentTargetKey: '' })
const emit = defineEmits<{ select: [itemKey: string]; resetPosition: [] }>()

const { t } = useI18n()
const store = useSessionMonitorStore()
const pref = useCardPreference()

const isCollapsed = computed(() => pref.cardCollapsed.value)
const groups = computed(() => selectMiniCardGroups(store.items, store.recentItems))
const activeGroup = computed(() => groups.value.active)
const recentGroup = computed(() => groups.value.recent)
const totalVisible = computed(() => activeGroup.value.length + recentGroup.value.length)

/**
 * 点击标题栏切换小卡片收起/展开并记忆本机偏好。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function toggleCollapsed(): void {
  pref.setCardCollapsed(!pref.cardCollapsed.value)
}

/**
 * 行内进展文本：过期快照附加本地化提示前缀保证不仅靠颜色表达降级。
 *
 * @param text 原始进展文本
 * @param stale 是否过期快照
 * @returns 展示进展文本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function progressLine(text: string, stale: boolean): string {
  return stale ? `${t('sessionFocus.stalePrefix')} · ${text}` : text
}

/**
 * 判断指定行是否正是当前完整会话页正在展示的会话。
 *
 * @param item 监控行
 * @returns 当前路由目标键等于该行 key 时返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function isActiveRow(item: SessionMonitorItem): boolean {
  return props.currentTargetKey === item.key
}
</script>

<template>
  <section
    v-if="totalVisible"
    class="session-mini-card"
    :class="{ 'is-collapsed': isCollapsed }"
    :aria-label="t('sessionFocus.title')"
    data-testid="session-mini-card"
  >
    <div
      class="session-mini-card__head"
      :title="t('sessionFocus.dragHint')"
      data-testid="mini-card-drag-head"
      @dblclick="emit('resetPosition')"
    >
      <span class="session-mini-card__grip" aria-hidden="true">
        <svg width="10" height="14" viewBox="0 0 10 14" fill="currentColor">
          <circle cx="2.5" cy="2.5" r="1.2" />
          <circle cx="7.5" cy="2.5" r="1.2" />
          <circle cx="2.5" cy="7" r="1.2" />
          <circle cx="7.5" cy="7" r="1.2" />
          <circle cx="2.5" cy="11.5" r="1.2" />
          <circle cx="7.5" cy="11.5" r="1.2" />
        </svg>
      </span>
      <span class="session-mini-card__title">{{ t('sessionFocus.title') }}</span>
      <span class="session-mini-card__count">{{ totalVisible }}</span>
      <span class="session-mini-card__spacer"></span>
      <button
        type="button"
        class="session-mini-card__toggle"
        :aria-expanded="!isCollapsed"
        aria-controls="session-mini-card-list"
        data-testid="mini-card-toggle"
        :aria-label="isCollapsed ? t('sessionFocus.expandCard') : t('sessionFocus.collapseCard')"
        :title="isCollapsed ? t('sessionFocus.expandCard') : t('sessionFocus.collapseCard')"
        @pointerdown.stop
        @click="toggleCollapsed"
      >
        <span class="session-mini-card__icon" aria-hidden="true">{{ isCollapsed ? '+' : '−' }}</span>
      </button>
    </div>
    <div v-if="!isCollapsed" id="session-mini-card-list" class="session-mini-card__list">
      <div
        v-if="activeGroup.length"
        class="mini-group"
        role="group"
        data-testid="mini-card-group-active"
        :aria-label="t('sessionFocus.groupActive')"
      >
        <div class="mini-group__head">
          <span>{{ t('sessionFocus.groupActive') }}</span>
          <span class="mini-group__count">{{ activeGroup.length }}</span>
        </div>
        <button
          v-for="item in activeGroup"
          :key="item.key"
          type="button"
          class="mini-session"
          :class="[`is-${monitorStatusTone(item.status)}`, { 'is-active': isActiveRow(item) }]"
          :data-session-key="item.key"
          :aria-current="isActiveRow(item) ? 'true' : undefined"
          :title="item.title"
          @click="emit('select', item.key)"
        >
          <span class="mini-session__top">
            <i class="mini-session__dot" aria-hidden="true"></i>
            <span class="mini-session__name">{{ item.title }}</span>
            <span class="mini-session__status">{{ monitorStatusLabel(item.status) }}</span>
          </span>
          <span class="mini-session__progress">{{ progressLine(item.progressText, item.stale) }}</span>
        </button>
      </div>
      <div
        v-if="recentGroup.length"
        class="mini-group"
        role="group"
        data-testid="mini-card-group-recent"
        :aria-label="t('sessionFocus.groupRecent')"
      >
        <div class="mini-group__head">
          <span>{{ t('sessionFocus.groupRecent') }}</span>
          <span class="mini-group__count">{{ recentGroup.length }}</span>
        </div>
        <button
          v-for="item in recentGroup"
          :key="item.key"
          type="button"
          class="mini-session"
          :class="[`is-${monitorStatusTone(item.status)}`, { 'is-active': isActiveRow(item) }]"
          :data-session-key="item.key"
          :aria-current="isActiveRow(item) ? 'true' : undefined"
          :title="item.title"
          @click="emit('select', item.key)"
        >
          <span class="mini-session__top">
            <i class="mini-session__dot" aria-hidden="true"></i>
            <span class="mini-session__name">{{ item.title }}</span>
            <span class="mini-session__status">{{ monitorStatusLabel(item.status) }}</span>
          </span>
          <span class="mini-session__progress">{{ progressLine(item.progressText, item.stale) }}</span>
        </button>
      </div>
    </div>
  </section>
</template>

<style lang="scss" scoped>
.session-mini-card {
  width: 300px;
  overflow: hidden;
  border: 1px solid var(--color-border-strong);
  border-radius: 10px;
  background: var(--color-surface);
  box-shadow: var(--shadow-panel, 0 0.9rem 2.2rem rgba(20, 32, 24, 0.12));
}
.session-mini-card__head {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  width: 100%;
  height: 2.4rem;
  padding: 0 0.4rem 0 0.7rem;
  background: var(--color-surface);
  color: var(--color-text-primary);
  text-align: left;
  cursor: grab;
  user-select: none;
  touch-action: none;
}
.session-mini-card:not(.is-collapsed) .session-mini-card__head { border-bottom: 1px solid var(--color-border); }
.session-mini-card__head:hover { background: var(--color-surface-inset); }
.session-mini-card__grip { display: inline-flex; flex: none; color: var(--color-text-muted); opacity: 0.75; }
.session-mini-card__toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
  width: 1.8rem;
  height: 1.8rem;
  padding: 0;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
}
.session-mini-card__toggle:hover { background: var(--color-accent-soft); color: var(--color-accent-strong); }
.session-mini-card__toggle:focus-visible { outline: 2px solid var(--color-accent); outline-offset: -2px; }
.session-mini-card__title { font-size: 0.82rem; font-weight: 700; }
.session-mini-card__count { padding: 0.05rem 0.38rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent-strong); font-size: 0.7rem; font-weight: 700; }
.session-mini-card__spacer { flex: 1; }
.session-mini-card__icon { color: var(--color-text-muted); font-size: 0.95rem; }
.session-mini-card__list {
  max-height: 21.5rem;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--color-border-strong) transparent;
}
.session-mini-card__list::-webkit-scrollbar { width: 6px; }
.session-mini-card__list::-webkit-scrollbar-thumb { background: var(--color-border-strong); border-radius: 3px; }

.mini-group + .mini-group .mini-group__head { border-top: 1px solid var(--color-border); }
.mini-group__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 1.65rem;
  padding: 0 0.7rem;
  background: var(--color-surface-inset);
  color: var(--color-text-muted);
  font-size: 0.7rem;
  font-weight: 700;
}
.mini-group__count { font-variant-numeric: tabular-nums; }

.mini-session {
  display: block;
  width: 100%;
  padding: 0.5rem 0.7rem 0.5rem 0.68rem;
  border: 0;
  border-top: 1px solid var(--color-border);
  background: var(--color-surface);
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.mini-session:hover { background: var(--color-surface-inset); }
.mini-session.is-active { position: relative; background: var(--color-accent-soft); }
.mini-session.is-active::before { content: ''; position: absolute; inset: 0 auto 0 0; width: 3px; background: var(--color-accent); }
.mini-session__top { display: flex; align-items: center; gap: 0.4rem; min-width: 0; }
.mini-session__dot { width: 0.42rem; height: 0.42rem; flex: 0 0 0.42rem; border-radius: 50%; }
.mini-session__name { flex: 1; min-width: 0; overflow: hidden; color: var(--color-text-primary); font-size: 0.82rem; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.mini-session__status { flex: none; font-size: 0.72rem; font-weight: 600; }
.mini-session__progress { display: block; margin-top: 0.2rem; padding-left: 0.82rem; overflow: hidden; color: var(--color-text-muted); font-size: 0.74rem; text-overflow: ellipsis; white-space: nowrap; }

.is-running .mini-session__dot { background: var(--color-cool); }
.is-running .mini-session__status { color: var(--color-cool); }
.is-waiting .mini-session__dot { background: var(--color-warning); }
.is-waiting .mini-session__status { color: var(--color-warning); }
.is-done .mini-session__dot { background: var(--color-accent); }
.is-done .mini-session__status { color: var(--color-accent-strong); }
.is-failed .mini-session__dot { background: var(--color-danger); }
.is-failed .mini-session__status { color: var(--color-danger); }
.is-idle .mini-session__dot { background: var(--color-text-muted); }
.is-idle .mini-session__status { color: var(--color-text-muted); }
</style>
