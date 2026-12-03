<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElTag } from 'element-plus'
import { MODEL_CAPABILITY_LABELS, MODEL_SERVICE_SOURCE_LABELS, MODEL_TYPE_LABELS, useMarketplaceStore } from '../stores/marketplace.store'

interface Props {
  modelId: string
  pending: boolean
  probePending: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{
  edit: [id: string]
  setDefault: [id: string]
  toggleEnabled: [id: string]
  remove: [id: string]
  probe: [id: string]
}>()
const store = useMarketplaceStore()
const model = computed(() => store.findModel(props.modelId))
const CONTEXT_UNIT = 1024
const probeStatusLabels: Record<string, string> = {
  success: '连接正常',
  'auth-failed': '认证失败',
  'model-not-found': '模型不存在',
  unreachable: '服务不可达',
  timeout: '探测超时',
  unsupported: '协议不支持',
  failed: '探测失败',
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
    <div class="model-card__top">
      <span class="model-icon" aria-hidden="true">◎</span>
      <div class="model-card__badges">
        <ElTag size="small" effect="plain">{{ MODEL_TYPE_LABELS[model.type] }}</ElTag>
        <span class="scope-badge" :class="{ 'is-off': !model.enabled }">{{ model.enabled ? '可用' : '已停用' }}</span>
      </div>
    </div>
    <div class="model-card__title-row">
      <h3>{{ model.name }}</h3>
      <span v-if="model.isDefault" class="default-mark">默认</span>
    </div>
    <p class="model-card__provider">{{ MODEL_SERVICE_SOURCE_LABELS[model.provider] }}</p>
    <p class="model-card__description">{{ model.description }}</p>
    <dl class="model-meta">
      <div><dt>模型标识</dt><dd>{{ model.model }}</dd></div>
      <div><dt>上下文</dt><dd>{{ formatContext(model.contextWindow) }}</dd></div>
    </dl>
    <div class="capability-list" aria-label="模型能力">
      <ElTag v-for="capability in model.capabilities" :key="capability" size="small" effect="plain">{{ MODEL_CAPABILITY_LABELS[capability] }}</ElTag>
    </div>
    <div class="probe-panel" :class="{ 'is-success': model.probeStatus === 'success', 'is-failed': model.probeStatus && model.probeStatus !== 'success' }">
      <div>
        <strong>{{ model.probeStatus ? probeStatusLabels[model.probeStatus] : '尚未探测' }}</strong>
        <span v-if="model.probeLatencyMs !== null && model.probeLatencyMs !== undefined">耗时 {{ model.probeLatencyMs }} ms</span>
        <span v-if="model.probeMessage">{{ model.probeMessage }}</span>
      </div>
      <ElButton data-testid="model-probe-button" type="primary" plain :loading="probePending" :disabled="probePending || pending" @click="emit('probe', model.id)">{{ probePending ? '探测中…' : '探测能力' }}</ElButton>
    </div>
    <div class="model-card__actions">
      <ElButton data-testid="model-edit-button" text :disabled="pending" @click="emit('edit', model.id)">编辑</ElButton>
      <ElButton
        data-testid="model-default-button"
        type="primary"
        :loading="pending"
        :disabled="pending || model.isDefault || !model.enabled"
        @click="emit('setDefault', model.id)"
      >{{ model.isDefault ? '当前默认' : model.enabled ? '设为默认' : '请先启用' }}</ElButton>
      <ElButton class="secondary-action" :disabled="pending || model.isDefault" @click="emit('toggleEnabled', model.id)">{{ model.enabled ? '停用' : '启用' }}</ElButton>
      <ElButton data-testid="model-delete-button" class="danger-action" text :disabled="pending || model.isDefault" @click="emit('remove', model.id)">删除</ElButton>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.model-card { display: grid; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.model-card__top, .model-card__title-row, .model-card__badges, .model-card__actions { display: flex; align-items: center; }
.model-card__top, .model-card__title-row { justify-content: space-between; gap: 0.6rem; }
.model-card__badges { justify-content: flex-end; flex-wrap: wrap; gap: 0.35rem; }
.model-icon { display: grid; place-items: center; width: 1.8rem; height: 1.8rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent-strong); }
.scope-badge { padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.62rem; }
.scope-badge.is-off { background: var(--color-fill); color: var(--color-text-muted); }
.model-card__title-row { align-items: baseline; justify-content: flex-start; margin-top: 1.1rem; }
.model-card h3 { margin: 0; color: var(--color-text-primary); font-size: 1rem; }
.default-mark { color: var(--color-accent); font-size: 0.62rem; }
.model-card__provider, .model-card__description { color: var(--color-text-secondary); font-size: 0.76rem; line-height: 1.6; }
.model-card__provider { margin: 0.45rem 0 0; }
.model-card__description { min-height: 2.4rem; margin: 0.25rem 0 0.8rem; }
.model-meta { display: grid; gap: 0.45rem; margin: 0.4rem 0 0; }
.model-meta div { display: flex; justify-content: space-between; gap: 0.5rem; }
.model-meta dt { color: var(--color-text-muted); font-size: 0.65rem; }
.model-meta dd { margin: 0; color: var(--color-text-secondary); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.64rem; }
.capability-list { display: flex; flex-wrap: wrap; gap: 0.3rem; margin-top: 0.8rem; }
.probe-panel { display: flex; align-items: center; justify-content: space-between; gap: 0.6rem; margin-top: 0.9rem; padding: 0.65rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface-inset); }
.probe-panel > div { display: grid; gap: 0.15rem; min-width: 0; }
.probe-panel strong { color: var(--color-text-secondary); font-size: 0.7rem; }
.probe-panel span { color: var(--color-text-muted); font-size: 0.62rem; }
.probe-panel.is-success { border-color: color-mix(in srgb, var(--color-accent) 45%, var(--color-border)); }
.probe-panel.is-success strong { color: var(--color-accent-strong); }
.probe-panel.is-failed { border-color: color-mix(in srgb, var(--color-danger) 45%, var(--color-border)); }
.probe-panel.is-failed strong { color: var(--color-danger); }
.probe-panel :deep(.el-button) { flex: 0 0 auto; min-height: 2rem; border-radius: var(--radius-sm); font-size: 0.65rem; font-weight: 800; }
.model-card__actions { flex-wrap: wrap; gap: 0.35rem; margin-top: 1.1rem; padding-top: 0.85rem; border-top: 1px solid var(--color-border); }
.model-card__actions :deep(.el-button) { min-height: 2.1rem; border-radius: var(--radius-sm); font-size: 0.67rem; font-weight: 800; }
.model-card__actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.model-card__actions :deep(.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
.model-card__actions :deep(.danger-action) { margin-left: auto; color: var(--color-danger); }
.model-card__actions :deep(.el-button:disabled) { cursor: wait; opacity: 0.55; }
</style>
