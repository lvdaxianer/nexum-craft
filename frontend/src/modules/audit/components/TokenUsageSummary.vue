<script setup lang="ts">
import type { TokenUsageSummary as UsageSummary } from '../api'

interface Props {
  summary: UsageSummary
}

const props = defineProps<Props>()

function format(value: number) {
  return new Intl.NumberFormat('zh-CN').format(value)
}
</script>

<template>
  <section class="usage-summary" aria-label="当前用户 Token 汇总">
    <div class="usage-summary__intro">
      <p class="usage-summary__eyebrow">CURRENT USER / TOKEN CONSUMPTION</p>
      <h2>当前用户消耗</h2>
      <p>按当前统计周期汇总，不做额度限制，只记录真实消耗。</p>
    </div>
    <div class="usage-summary__cards">
      <article class="usage-card usage-card--accent">
        <span>总 Token</span>
        <strong>{{ format(props.summary.totalTokens) }}</strong>
        <small>输入 + 输出</small>
      </article>
      <article class="usage-card">
        <span>输入 Token</span>
        <strong>{{ format(props.summary.promptTokens) }}</strong>
        <small>Prompt</small>
      </article>
      <article class="usage-card">
        <span>输出 Token</span>
        <strong>{{ format(props.summary.completionTokens) }}</strong>
        <small>Completion</small>
      </article>
      <article class="usage-card">
        <span>模型调用</span>
        <strong>{{ format(props.summary.modelCalls) }}</strong>
        <small>{{ format(props.summary.eventCount) }} 个运行事件</small>
      </article>
    </div>
  </section>
</template>

<style scoped lang="scss">
.usage-summary { display: grid; gap: 1rem; padding: 1.25rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.usage-summary__intro { display: grid; gap: 0.35rem; }
.usage-summary__eyebrow { margin: 0; color: var(--color-accent); font-size: 0.64rem; font-weight: 800; letter-spacing: 0.12em; }
.usage-summary h2 { margin: 0; color: var(--color-text-primary); font-size: 1.08rem; }
.usage-summary__intro p:last-child { margin: 0; color: var(--color-text-secondary); font-size: 0.72rem; }
.usage-summary__cards { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 0.7rem; }
.usage-card { display: grid; gap: 0.35rem; min-width: 0; padding: 0.9rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.usage-card span, .usage-card small { color: var(--color-text-muted); font-size: 0.67rem; }
.usage-card strong { overflow: hidden; color: var(--color-text-primary); font-size: clamp(1.15rem, 2vw, 1.55rem); letter-spacing: -0.05em; text-overflow: ellipsis; }
.usage-card--accent { border-color: var(--color-accent-line); background: var(--color-accent-soft); }
.usage-card--accent strong { color: var(--color-accent); }
@media (max-width: 48rem) { .usage-summary__cards { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 25rem) { .usage-summary__cards { grid-template-columns: 1fr; } }
</style>
