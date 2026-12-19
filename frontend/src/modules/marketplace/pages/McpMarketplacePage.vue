<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElMessage } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import { beginGlobalLoading } from '@/components/feedback/global-loading'
import { useMarketplaceStore } from '../stores/marketplace.store'
import { notifyError } from '@/utils/notify'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const store = useMarketplaceStore()
const { mcpState } = storeToRefs(store)
const pendingId = shallowRef<string | null>(null)
const confirmMcpId = shallowRef<string | null>(null)
const confirmMcpReference = shallowRef<HTMLElement | null>(null)
const revokeError = shallowRef('')
const confirmMcp = computed(() => mcpState.value.find((mcp) => mcp.id === confirmMcpId.value))

function delay(milliseconds: number) { return new Promise((resolve) => window.setTimeout(resolve, milliseconds)) }

async function authorize(id: string) {
  pendingId.value = id
  const stopGlobalLoading = beginGlobalLoading()
  try {
    await delay(260)
    store.setMcpAuthorized(id, true)
    ElMessage.success(t('mk.mcpAuthorizedToast'))
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('mk.mcpAuthFailed'))
  } finally {
    pendingId.value = null
    stopGlobalLoading()
  }
}

function requestRevoke(id: string, event: MouseEvent) {
  revokeError.value = ''
  confirmMcpId.value = id
  confirmMcpReference.value = event.currentTarget as HTMLElement
}

function closeRevokeConfirm(): void {
  confirmMcpId.value = null
  confirmMcpReference.value = null
}

async function revoke() {
  if (!confirmMcp.value) return
  pendingId.value = confirmMcp.value.id
  const stopGlobalLoading = beginGlobalLoading()
  try {
    await delay(260)
    store.setMcpAuthorized(confirmMcp.value.id, false)
    closeRevokeConfirm()
    ElMessage.success(t('mk.mcpRevokedToast'))
  } catch (error) {
    revokeError.value = error instanceof Error ? error.message : t('mk.mcpRevokeFailed')
    notifyError(revokeError.value)
  } finally {
    pendingId.value = null
    stopGlobalLoading()
  }
}
</script>

<template>
  <section class="resource-view">
    <div class="resource-view__heading"><div><span class="resource-kicker">MCP MARKETPLACE</span><h2>{{ t('mk.mcpTitle') }}</h2><p>{{ t('mk.mcpDesc') }}</p></div><span class="resource-view__policy">{{ t('mk.mcpPolicy') }}</span></div>
    <ListEmpty v-if="!mcpState.length" :title="t('mk.mcpEmpty')" :description="t('mk.mcpEmptyDesc')" />
    <div v-else class="resource-grid">
      <article v-for="mcp in mcpState" :key="mcp.id" class="resource-card">
        <div class="resource-card__top"><span class="resource-icon">⌘</span><span class="scope-badge" :class="{ 'is-off': !mcp.authorized }">{{ mcp.authorized ? t('mk.authorized') : t('mk.unauthorized') }}</span></div>
        <h3>{{ mcp.name }}</h3><p>{{ mcp.description }}</p>
        <dl class="mcp-meta"><div><dt>Endpoint</dt><dd>{{ mcp.endpoint }}</dd></div><div><dt>{{ t('mk.scope') }}</dt><dd>{{ mcp.scope }}</dd></div><div><dt>{{ t('mk.toolCount') }}</dt><dd>{{ mcp.tools }}</dd></div></dl>
        <div class="resource-actions"><ElButton v-if="!mcp.authorized" type="primary" :loading="pendingId === mcp.id" :disabled="pendingId === mcp.id" @click="authorize(mcp.id)">{{ t('mk.authorize') }}</ElButton><ElButton v-else class="secondary-action danger-action" type="danger" plain :disabled="pendingId === mcp.id" @click="requestRevoke(mcp.id, $event)">{{ t('mk.revoke') }}</ElButton></div>
      </article>
    </div>
    <ActionConfirmPopover :open="Boolean(confirmMcp)" :reference="confirmMcpReference" :title="t('mk.revokeTitle')" :description="t('mk.revokeDesc')" :error="revokeError" :submitting="pendingId === confirmMcpId" danger @close="closeRevokeConfirm" @confirm="revoke" />
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.resource-kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.resource-view h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -0.04em; }
.resource-view__heading p { margin: 0.45rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; }
.resource-view__policy { color: var(--color-text-muted); font-size: 0.7rem; }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15rem, 18rem)); gap: 0.75rem; }
.resource-card { display: grid; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface);  transition: border-color 160ms ease, box-shadow 160ms ease, transform 160ms ease;}
.resource-card:hover { border-color: var(--color-accent-line); box-shadow: var(--shadow-panel); transform: translateY(-2px); }
.resource-card__top { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
.resource-icon { display: grid; place-items: center; width: 1.8rem; height: 1.8rem; border-radius: var(--radius-sm); background: var(--color-cool-soft); color: var(--color-cool); }
.scope-badge { padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.62rem; }
.scope-badge.is-off { background: var(--color-fill); color: var(--color-text-muted); }
.resource-card h3 { margin: 1.25rem 0 0; color: var(--color-text-primary); font-size: 1rem; }
.resource-card p { min-height: 3.2rem; margin: 0.5rem 0 0.8rem; color: var(--color-text-secondary); font-size: 0.76rem; line-height: 1.6; }
.mcp-meta { display: grid; gap: 0.45rem; margin: 0.4rem 0 0; }
.mcp-meta div { display: flex; justify-content: space-between; gap: 0.5rem; }
.mcp-meta dt { color: var(--color-text-muted); font-size: 0.65rem; }
.mcp-meta dd { overflow: hidden; margin: 0; color: var(--color-text-secondary); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.64rem; text-overflow: ellipsis; white-space: nowrap; }
.resource-actions { display: flex; gap: 0.45rem; margin-top: 1.1rem; padding-top: 0.85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button) { min-height: 2.2rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.resource-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.resource-actions :deep(.el-button:disabled) { cursor: wait; opacity: 0.55; }
.resource-actions :deep(.el-button.secondary-action) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
.resource-actions :deep(.el-button.danger-action) { border-color: var(--color-danger-line); color: var(--color-danger); }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .resource-grid { grid-template-columns: 1fr; } }
</style>
