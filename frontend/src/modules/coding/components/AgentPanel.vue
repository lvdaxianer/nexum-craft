<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { ElButton, ElInput, ElTag } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import { useAgentSession, type AgentTaskStatus } from '../composables/useAgentSession'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props { workspaceId: string }
const props = defineProps<Props>()
const session = useAgentSession()
const { connectionStatus, messages, statusMessage, taskStatus } = session
const prompt = shallowRef('')
const cancelConfirmOpen = shallowRef(false)
const cancelReference = shallowRef<HTMLElement | null>(null)
const disconnectConfirmOpen = shallowRef(false)
const disconnectReference = shallowRef<HTMLElement | null>(null)
const statusLabels: Record<AgentTaskStatus, string> = { get idle() { return t('cd.agentStatusIdle') }, get queued() { return t('cd.agentStatusQueued') }, get processing() { return t('cd.agentStatusProcessing') }, get completed() { return t('cd.agentStatusCompleted') }, get failed() { return t('cd.agentStatusFailed') }, get cancelled() { return t('cd.agentStatusCancelled') } }
const statusTypes: Record<AgentTaskStatus, 'success' | 'info' | 'warning' | 'danger'> = { idle: 'info', queued: 'warning', processing: 'warning', completed: 'success', failed: 'danger', cancelled: 'info' }
const statusType = computed(() => statusTypes[taskStatus.value])
const connectionLabel = computed(() => ({ get connected() { return t('cd.connConnected') }, get reconnecting() { return t('cd.connReconnecting') }, get disconnected() { return t('cd.connDisconnected') } }[session.connectionStatus.value]))

/**
 * 提交 Agent 输入并保留任务状态反馈。
 * @return 提交 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
async function submitPrompt() {
  const value = prompt.value.trim()
  if (!value) return
  prompt.value = ''
  await session.sendMessage(value)
}

function requestCancelTask(event: MouseEvent): void {
  cancelConfirmOpen.value = true
  cancelReference.value = event.currentTarget as HTMLElement
}

function closeCancelConfirm(): void {
  cancelConfirmOpen.value = false
  cancelReference.value = null
}

function confirmCancelTask(): void {
  session.cancelTask()
  closeCancelConfirm()
}

function requestDisconnect(event: MouseEvent): void {
  disconnectConfirmOpen.value = true
  disconnectReference.value = event.currentTarget as HTMLElement
}

function closeDisconnectConfirm(): void {
  disconnectConfirmOpen.value = false
  disconnectReference.value = null
}

function confirmDisconnect(): void {
  session.disconnect()
  closeDisconnectConfirm()
}
</script>

<template>
  <section class="agent-panel panel-surface" aria-labelledby="agent-title">
    <div class="panel-heading"><div><span class="panel-kicker">NEXUM SESSION / {{ props.workspaceId }}</span><h2 id="agent-title">Agent</h2></div><div class="agent-heading__status"><span class="connection-dot" :class="`is-${connectionStatus}`" aria-hidden="true"></span><span>{{ connectionLabel }}</span><ElButton v-if="connectionStatus === 'connected'" class="connection-action" link :aria-label="t('cd.disconnectAria')" @click="requestDisconnect">{{ t('cd.disconnect') }}</ElButton><ElButton v-else link :loading="connectionStatus === 'reconnecting'" @click="session.reconnect">{{ t('cd.reconnect') }}</ElButton></div></div>
    <div class="agent-status" role="status" aria-live="polite"><ElTag :type="statusType" effect="plain">{{ statusLabels[taskStatus] }}</ElTag><span>{{ statusMessage }}</span></div>
    <div class="message-list" aria-live="polite"><article v-for="message in messages" :key="message.id" class="message" :class="`is-${message.role}`"><span class="message__role">{{ message.role === 'assistant' ? 'Agent' : message.role === 'tool' ? 'Tool' : t('cd.roleYou') }}</span><p>{{ message.content }}</p><time>{{ message.timestamp }}</time></article></div>
    <div v-if="taskStatus === 'failed'" class="agent-error" role="alert"><span>{{ t('cd.taskFailedHint') }}</span><ElButton link type="danger" @click="session.retryTask">{{ t('cd.retryLastTask') }}</ElButton></div>
    <div class="agent-composer"><form @submit.prevent="submitPrompt"><ElInput v-model="prompt" type="textarea" :rows="3" :disabled="connectionStatus !== 'connected' || session.isBusy()" :aria-label="t('cd.agentInputAria')" :placeholder="t('cd.agentInputPlaceholder')" /><div class="composer-footer"><span>{{ t('cd.composerHint') }}</span><div><ElButton v-if="session.isBusy()" type="danger" plain @click="requestCancelTask">{{ t('cd.cancelTask') }}</ElButton><ElButton class="send-button" native-type="submit" type="primary" :loading="session.isBusy()" :disabled="connectionStatus !== 'connected'">{{ t('cd.send') }}</ElButton></div></div></form></div>
    <ActionConfirmPopover :open="cancelConfirmOpen" :reference="cancelReference" :title="t('ws.taskCancelTitle')" :description="t('ws.taskCancelDesc')" :submitting="false" danger @close="closeCancelConfirm" @confirm="confirmCancelTask" />
    <ActionConfirmPopover :open="disconnectConfirmOpen" :reference="disconnectReference" :title="t('cd.disconnectTitle')" :description="t('cd.disconnectDesc')" :submitting="false" danger @close="closeDisconnectConfirm" @confirm="confirmDisconnect" />
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.agent-panel { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.5rem; padding: 0.8rem 1rem; border-bottom: 1px solid var(--color-border); }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.1em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.9rem; }
.agent-heading__status { display: flex; align-items: center; gap: 0.35rem; color: var(--color-text-muted); font-size: 0.65rem; }
.connection-dot { width: 0.45rem; height: 0.45rem; border-radius: 50%; background: var(--color-text-muted); }
.connection-dot.is-connected { background: var(--color-accent); }
.connection-dot.is-reconnecting { background: var(--color-warning); }
.connection-dot.is-disconnected { background: var(--color-danger); }
.connection-action { padding: 0; border: 0; background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.65rem; }
.connection-action:hover { color: var(--color-danger); }
.agent-heading__status :deep(.el-button) { padding: 0; font-size: 0.65rem; }
.agent-status { display: flex; align-items: center; gap: 0.55rem; padding: 0.65rem 1rem; border-bottom: 1px solid var(--color-fill); color: var(--color-text-muted); font-size: 0.68rem; }
.agent-status :deep(.el-tag) { font-size: 0.62rem; }
.message-list { min-height: 0; flex: 1; overflow: auto; padding: 0.75rem 1rem; }
.message { margin-bottom: 0.75rem; padding: 0.65rem 0.7rem; border: 1px solid var(--color-fill); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.message.is-user { margin-left: 1.2rem; border-color: var(--color-cool-soft); background: var(--color-cool-soft); }
.message.is-tool { border-style: dashed; background: transparent; }
.message__role { color: var(--color-accent); font-size: 0.62rem; font-weight: 800; }
.message p { margin: 0.35rem 0; color: var(--color-text-secondary); font-size: 0.75rem; line-height: 1.55; }
.message time { color: var(--color-text-muted); font-size: 0.6rem; }
.agent-error { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; padding: 0.6rem 1rem; background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.68rem; }
.agent-error :deep(.el-button) { font-size: 0.68rem; }
.agent-composer { padding: 0.7rem; border-top: 1px solid var(--color-border); }
.agent-composer :deep(.el-textarea__inner) { min-height: 4rem; padding: 0.65rem; border-radius: var(--radius-md); background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border-strong) inset; color: var(--color-text-primary); font-size: 0.74rem; resize: vertical; }
.agent-composer textarea:focus { border-color: var(--color-accent); outline: none; }
.composer-footer { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; margin-top: 0.5rem; color: var(--color-text-muted); font-size: 0.6rem; }
.composer-footer > div { display: flex; gap: 0.35rem; }
.composer-footer :deep(.el-button) { min-height: 1.9rem; border-radius: var(--radius-sm); font-size: 0.68rem; }
.composer-footer :deep(.send-button) { background: var(--color-accent); color: var(--color-on-accent); }
@media (max-width: 40rem) { .composer-footer { align-items: stretch; flex-direction: column; } .composer-footer > div { justify-content: flex-end; } }
</style>
