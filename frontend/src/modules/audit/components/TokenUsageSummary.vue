<script setup lang="ts">
import type { TokenUsageSummary as UsageSummary } from '../api'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  summary: UsageSummary
}

const props = defineProps<Props>()

function format(value: number) {
  return new Intl.NumberFormat('zh-CN').format(value)
}
</script>

<template>
  <section class="usage-summary" :aria-label="t('au.summaryAria')">
    <div class="usage-summary__intro">
      <div>
        <p class="usage-summary__eyebrow">CURRENT USER / TOKEN CONSUMPTION</p>
        <h2>{{ t('au.summaryTitle') }}</h2>
        <p>{{ t('au.summaryDesc') }}</p>
      </div>
      <div class="usage-summary__ratio" :aria-label="t('au.ratioAria')">
        <span class="usage-summary__ratio-label">{{ t('au.ratioLabel') }}</span>
        <span class="usage-summary__ratio-bar" aria-hidden="true">
          <i :style="{ width: `${props.summary.totalTokens ? Math.round((props.summary.promptTokens / props.summary.totalTokens) * 100) : 0}%` }" />
        </span>
        <span class="usage-summary__ratio-values">{{ t('au.ratioValues', { in: format(props.summary.promptTokens), out: format(props.summary.completionTokens) }) }}</span>
      </div>
    </div>
    <div class="usage-summary__cards">
      <article class="usage-card usage-card--accent">
        <span class="usage-card__top"><i class="usage-card__icon" aria-hidden="true">⚡</i>{{ t('au.totalTokens') }}</span>
        <strong>{{ format(props.summary.totalTokens) }}</strong>
        <small>{{ t('au.inputPlusOutput') }}</small>
      </article>
      <article class="usage-card">
        <span class="usage-card__top"><i class="usage-card__icon" aria-hidden="true">⤓</i>{{ t('au.inputTokens') }}</span>
        <strong>{{ format(props.summary.promptTokens) }}</strong>
        <small>Prompt</small>
      </article>
      <article class="usage-card">
        <span class="usage-card__top"><i class="usage-card__icon" aria-hidden="true">⤒</i>{{ t('au.outputTokens') }}</span>
        <strong>{{ format(props.summary.completionTokens) }}</strong>
        <small>Completion</small>
      </article>
      <article class="usage-card">
        <span class="usage-card__top"><i class="usage-card__icon" aria-hidden="true">⚙</i>{{ t('au.modelCalls') }}</span>
        <strong>{{ format(props.summary.modelCalls) }}</strong>
        <small>{{ t('au.eventCount', { count: format(props.summary.eventCount) }) }}</small>
      </article>
    </div>
  </section>
</template>

<style scoped lang="scss">
.usage-summary { display: grid; gap: 1.1rem; padding: 1.25rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.usage-summary__intro { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.usage-summary__eyebrow { margin: 0 0 0.35rem; color: var(--color-accent); font-size: 0.64rem; font-weight: 800; letter-spacing: 0.12em; }
.usage-summary h2 { margin: 0; color: var(--color-text-primary); font-size: 1.08rem; }
.usage-summary__intro p:last-child { margin: 0.35rem 0 0; color: var(--color-text-secondary); font-size: 0.72rem; }
.usage-summary__ratio { display: grid; min-width: 13rem; gap: 0.35rem; justify-items: end; }
.usage-summary__ratio-label { color: var(--color-text-muted); font-size: 0.62rem; }
.usage-summary__ratio-bar { display: block; width: 100%; height: 0.4rem; overflow: hidden; border-radius: var(--radius-pill); background: color-mix(in srgb, var(--color-cool) 45%, transparent); }
.usage-summary__ratio-bar i { display: block; height: 100%; border-radius: inherit; background: var(--color-accent); }
.usage-summary__ratio-values { color: var(--color-text-muted); font-size: 0.62rem; }
.usage-summary__cards { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 0.7rem; }
.usage-card { display: grid; gap: 0.4rem; min-width: 0; padding: 0.95rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); transition: transform 160ms ease, box-shadow 160ms ease; }
.usage-card:hover { transform: translateY(-2px); box-shadow: var(--shadow-panel); }
.usage-card__top { display: flex; align-items: center; gap: 0.45rem; color: var(--color-text-muted); font-size: 0.67rem; font-weight: 700; }
.usage-card__icon { display: grid; width: 1.5rem; height: 1.5rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-fill); font-size: 0.7rem; font-style: normal; }
.usage-card small { color: var(--color-text-muted); font-size: 0.64rem; }
.usage-card strong { overflow: hidden; color: var(--color-text-primary); font-size: clamp(1.3rem, 2.2vw, 1.7rem); font-weight: 800; letter-spacing: -0.05em; text-overflow: ellipsis; }
.usage-card--accent { border-color: var(--color-accent-line); background: linear-gradient(135deg, var(--color-accent-soft), var(--color-surface) 80%); }
.usage-card--accent .usage-card__icon { background: var(--color-accent); color: var(--color-on-accent); }
.usage-card--accent strong { color: var(--color-accent); }
@media (max-width: 48rem) { .usage-summary__intro { align-items: stretch; flex-direction: column; } .usage-summary__ratio { justify-items: start; } .usage-summary__cards { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 25rem) { .usage-summary__cards { grid-template-columns: 1fr; } }
</style>
