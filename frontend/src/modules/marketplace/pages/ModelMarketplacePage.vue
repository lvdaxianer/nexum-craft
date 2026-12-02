<script setup lang="ts">
import { shallowRef } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton } from 'element-plus'
import { useMarketplaceStore } from '../stores/marketplace.store'

const store = useMarketplaceStore()
const { modelState } = storeToRefs(store)
const pendingId = shallowRef<string | null>(null)
const notice = shallowRef('')

function delay(milliseconds: number) { return new Promise((resolve) => window.setTimeout(resolve, milliseconds)) }

async function setDefault(id: string) {
  pendingId.value = id
  await delay(240)
  store.setModelDefault(id)
  pendingId.value = null
  notice.value = '默认模型已更新，后续 Agent 会话将优先使用该模型'
}

async function toggleEnabled(id: string, enabled: boolean) {
  pendingId.value = id
  await delay(240)
  store.setModelEnabled(id, enabled)
  pendingId.value = null
  notice.value = enabled ? '模型已启用' : '模型已停用'
}
</script>

<template>
  <section class="resource-view">
    <div class="resource-view__heading"><div><span class="resource-kicker">MODEL MARKETPLACE</span><h2>模型广场</h2><p>统一管理公司 Key 下可用模型、默认模型和上下文能力。</p></div><span class="resource-view__policy">Key 由平台统一托管</span></div>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p>
    <div class="resource-grid">
      <article v-for="model in modelState" :key="model.id" class="resource-card">
        <div class="resource-card__top"><span class="resource-icon">◎</span><span class="scope-badge" :class="{ 'is-off': !model.enabled }">{{ model.enabled ? '可用' : '已停用' }}</span></div>
        <h3>{{ model.name }} <span v-if="model.isDefault" class="default-mark">默认</span></h3><p>{{ model.provider }}</p>
        <dl class="model-meta"><div><dt>模型标识</dt><dd>{{ model.model }}</dd></div><div><dt>上下文</dt><dd>{{ model.context }}</dd></div></dl>
        <div class="resource-actions"><ElButton type="primary" :loading="pendingId === model.id" :disabled="pendingId === model.id || model.isDefault" @click="setDefault(model.id)">{{ model.isDefault ? '当前默认' : '设为默认' }}</ElButton><ElButton class="secondary-action" :disabled="pendingId === model.id" @click="toggleEnabled(model.id, !model.enabled)">{{ model.enabled ? '停用' : '启用' }}</ElButton></div>
      </article>
    </div>
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.resource-kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.resource-view h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -0.04em; }
.resource-view__heading p { margin: 0.45rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; }
.resource-view__policy { color: var(--color-text-muted); font-size: 0.7rem; }
.notice { margin: 0; padding: 0.65rem 0.8rem; border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.72rem; }
.resource-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0.85rem; }
.resource-card { display: grid; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.resource-card__top { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
.resource-icon { display: grid; place-items: center; width: 1.8rem; height: 1.8rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent-strong); }
.scope-badge { padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.62rem; }
.scope-badge.is-off { background: var(--color-fill); color: var(--color-text-muted); }
.resource-card h3 { margin: 1.25rem 0 0; color: var(--color-text-primary); font-size: 1rem; }
.default-mark { margin-left: 0.35rem; color: var(--color-accent); font-size: 0.62rem; font-weight: 400; }
.resource-card p { min-height: 3.2rem; margin: 0.5rem 0 0.8rem; color: var(--color-text-secondary); font-size: 0.76rem; line-height: 1.6; }
.model-meta { display: grid; gap: 0.45rem; margin: 0.4rem 0 0; }
.model-meta div { display: flex; justify-content: space-between; gap: 0.5rem; }
.model-meta dt { color: var(--color-text-muted); font-size: 0.65rem; }
.model-meta dd { margin: 0; color: var(--color-text-secondary); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.64rem; }
.resource-actions { display: flex; gap: 0.45rem; margin-top: 1.1rem; padding-top: 0.85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button) { min-height: 2.2rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.resource-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.resource-actions :deep(.el-button:disabled) { cursor: wait; opacity: 0.55; }
.resource-actions :deep(.el-button.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
@media (max-width: 72rem) { .resource-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .resource-grid { grid-template-columns: 1fr; } }
</style>
