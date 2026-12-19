<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElTag } from 'element-plus'
import { MODEL_CAPABILITY_LABELS, MODEL_SERVICE_SOURCE_LABELS, MODEL_TYPE_LABELS, useMarketplaceStore } from '../stores/marketplace.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  modelId: string
  pending: boolean
  probePending: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{
  edit: [id: string]
  toggleEnabled: [id: string, event: MouseEvent]
  remove: [id: string, event: MouseEvent]
  probe: [id: string]
}>()
const store = useMarketplaceStore()
const model = computed(() => store.findModel(props.modelId))
const CONTEXT_UNIT = 1024
const probeStatusLabels: Record<string, string> = {
  get success() { return t('mk.probeOk') },
  get 'auth-failed'() { return t('mk.probeAuthFailed') },
  get 'model-not-found'() { return t('mk.probeNotFound') },
  get unreachable() { return t('mk.probeUnreachable') },
  get timeout() { return t('mk.probeTimeout') },
  get unsupported() { return t('mk.probeUnsupported') },
  get failed() { return t('mk.probeFailed') },
}

/**
 * 将上下文长度转换为页面展示值。
 *
 * @param contextWindow - 上下文 token 数量
 * @returns 带单位的上下文长度
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function formatContext(contextWindow: number): string {
  return contextWindow >= CONTEXT_UNIT ? `${Math.round(contextWindow / CONTEXT_UNIT)}K` : `${contextWindow}`
}
</script>

<template>
  <article v-if="model" class="model-card">
    <header class="model-card__head">
      <span class="model-icon" aria-hidden="true">◎</span>
      <div class="model-card__heading">
        <div class="model-card__title-row">
          <h3>{{ model.name }}</h3>
        </div>
        <p class="model-card__provider">{{ MODEL_SERVICE_SOURCE_LABELS[model.provider] }} · {{ MODEL_TYPE_LABELS[model.type] }}</p>
      </div>
      <span class="scope-badge" :class="{ 'is-off': !model.enabled }">{{ model.enabled ? t('mk.modelEnabled') : t('mk.disabledLabel') }}</span>
    </header>
    <p class="model-card__description">{{ model.description }}</p>
    <dl class="model-meta">
      <div><dt>{{ t('mk.modelId') }}</dt><dd>{{ model.model }}</dd></div>
      <div><dt>{{ t('mk.context') }}</dt><dd>{{ formatContext(model.contextWindow) }}</dd></div>
      <div><dt>{{ t('mk.maxOutput') }}</dt><dd>{{ formatContext(model.maxOutputTokens) }}</dd></div>
    </dl>
    <div class="capability-list" :aria-label="t('mk.capabilitiesAria')">
      <ElTag v-for="capability in model.capabilities" :key="capability" size="small" effect="plain">{{ MODEL_CAPABILITY_LABELS[capability] }}</ElTag>
    </div>
    <div class="probe-row" :class="{ 'is-success': model.probeStatus === 'success', 'is-failed': model.probeStatus && model.probeStatus !== 'success' }">
      <span class="probe-row__dot" aria-hidden="true"></span>
      <span class="probe-row__text">
        <strong>{{ model.probeStatus ? probeStatusLabels[model.probeStatus] : t('mk.notProbed') }}</strong>
        <template v-if="model.probeLatencyMs !== null && model.probeLatencyMs !== undefined"> · {{ model.probeLatencyMs }} ms</template>
        <template v-if="model.probeMessage"> · {{ model.probeMessage }}</template>
      </span>
      <ElButton data-testid="model-probe-button" text type="primary" :loading="probePending" :disabled="probePending || pending" @click="emit('probe', model.id)">{{ probePending ? t('mk.probeProbing') : t('mk.probe') }}</ElButton>
    </div>
    <footer class="model-card__actions">
      <ElButton data-testid="model-edit-button" text :disabled="pending" @click="emit('edit', model.id)">{{ t('mk.editModel') }}</ElButton>
      <ElButton data-testid="model-toggle-enabled-button" class="secondary-action" text :disabled="pending" @click="emit('toggleEnabled', model.id, $event)">{{ model.enabled ? t('mk.disable') : t('mk.enable') }}</ElButton>
      <ElButton data-testid="model-delete-button" class="danger-action" text :disabled="pending" @click="emit('remove', model.id, $event)">{{ t('common.delete') }}</ElButton>
    </footer>
  </article>
</template>

<style lang="scss" scoped>
.model-card { display: grid; min-width: 0; align-content: start; padding: 1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); transition: border-color 160ms ease, box-shadow 160ms ease, transform 160ms ease; }
.model-card:hover { border-color: var(--color-accent-line); box-shadow: var(--shadow-panel); transform: translateY(-2px); }
.model-card__head { display: flex; align-items: flex-start; gap: 0.6rem; }
.model-icon { display: grid; width: 2rem; height: 2rem; flex: 0 0 auto; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent-strong); }
.model-card__heading { min-width: 0; flex: 1; }
.model-card__title-row { display: flex; align-items: baseline; gap: 0.45rem; }
.model-card h3 { margin: 0; overflow: hidden; color: var(--color-text-primary); font-size: 0.92rem; text-overflow: ellipsis; white-space: nowrap; }
.model-card__provider { margin: 0.25rem 0 0; color: var(--color-text-muted); font-size: 0.68rem; }
.scope-badge { flex: 0 0 auto; padding: 0.2rem 0.5rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.62rem; font-weight: 700; }
.scope-badge.is-off { background: var(--color-fill); color: var(--color-text-muted); }
.model-card__description { min-height: 2.2rem; margin: 0.7rem 0 0; color: var(--color-text-secondary); font-size: 0.74rem; line-height: 1.55; }
.model-meta { display: grid; gap: 0.35rem; margin: 0.7rem 0 0; padding: 0.55rem 0; border-top: 1px solid var(--color-border); border-bottom: 1px solid var(--color-border); }
.model-meta div { display: flex; justify-content: space-between; gap: 0.5rem; }
.model-meta dt { color: var(--color-text-muted); font-size: 0.65rem; }
.model-meta dd { margin: 0; overflow: hidden; color: var(--color-text-secondary); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.64rem; text-overflow: ellipsis; white-space: nowrap; }
.capability-list { display: flex; flex-wrap: wrap; gap: 0.3rem; margin-top: 0.7rem; }
.probe-row { display: flex; align-items: center; gap: 0.45rem; margin-top: 0.7rem; }
.probe-row__dot { width: 0.45rem; height: 0.45rem; flex: 0 0 auto; border-radius: 50%; background: var(--color-text-muted); }
.probe-row.is-success .probe-row__dot { background: var(--color-accent); box-shadow: 0 0 0 0.2rem var(--color-accent-soft); }
.probe-row.is-failed .probe-row__dot { background: var(--color-danger); box-shadow: 0 0 0 0.2rem var(--color-danger-soft); }
.probe-row__text { min-width: 0; flex: 1; overflow: hidden; color: var(--color-text-muted); font-size: 0.66rem; text-overflow: ellipsis; white-space: nowrap; }
.probe-row__text strong { color: var(--color-text-secondary); font-weight: 700; }
.probe-row.is-success .probe-row__text strong { color: var(--color-accent); }
.probe-row.is-failed .probe-row__text strong { color: var(--color-danger); }
.probe-row :deep(.el-button) { flex: 0 0 auto; min-height: 1.6rem; padding: 0; font-size: 0.68rem; font-weight: 800; }
.model-card__actions { display: flex; align-items: center; gap: 0.4rem; margin-top: 0.8rem; padding-top: 0.75rem; border-top: 1px solid var(--color-border); }
.model-card__actions :deep(.el-button) { min-height: 2rem; margin: 0; padding: 0 0.6rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.model-card__actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.model-card__actions :deep(.el-button.is-text) { padding: 0 0.35rem; color: var(--color-text-secondary); }
.model-card__actions :deep(.el-button.is-text:hover) { color: var(--color-accent); }
.model-card__actions :deep(.danger-action) { margin-left: auto; color: var(--color-danger); }
.model-card__actions :deep(.el-button:disabled) { cursor: not-allowed; opacity: 0.55; }
</style>
