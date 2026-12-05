<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { useRoute } from 'vue-router'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { isHttpApiMode } from '@/api'
import AgentPanel from '@/modules/coding/components/AgentPanel.vue'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import { archiveSessionRequest, createSessionNexumAdapter, getSessionBindingRequest, type SessionBindingRecord } from '../api'

const route = useRoute()
const workspaceId = computed(() => String(route.params.id ?? ''))
const sessionBinding = shallowRef<SessionBindingRecord | null>(null)
const sessionLoading = shallowRef(false)
const sessionError = shallowRef('')
const archiveLoading = shallowRef(false)
const sessionAdapter = shallowRef<ChatProtocolAdapter | null>(null)
const useApiSession = isHttpApiMode && import.meta.env.VITE_SESSION_MODE !== 'mock'

const resourceSlots = [
  { key: 'references', label: 'references', detail: '需求原文、资料和上下文', state: '已就绪' },
  { key: 'artifacts', label: 'artifacts', detail: '阶段产物和交付结果', state: '按阶段生成' },
  { key: 'git', label: 'git', detail: '可选的代码工作树', state: '由项目来源决定' },
]

async function loadSession(): Promise<void> {
  if (!workspaceId.value || sessionLoading.value) return
  sessionLoading.value = true
  sessionError.value = ''
  try {
    sessionBinding.value = await getSessionBindingRequest(workspaceId.value)
    sessionAdapter.value = useApiSession ? createSessionNexumAdapter(workspaceId.value) : null
  } catch (error) {
    sessionError.value = error instanceof Error ? error.message : '会话恢复失败，请重试。'
  } finally {
    sessionLoading.value = false
  }
}

onMounted(() => { void loadSession() })

async function archiveSession(): Promise<void> {
  if (!sessionBinding.value || sessionBinding.value.status === 'ARCHIVED' || archiveLoading.value) return
  archiveLoading.value = true
  sessionError.value = ''
  try {
    sessionBinding.value = await archiveSessionRequest(workspaceId.value)
  } catch (error) {
    sessionError.value = error instanceof Error ? error.message : '会话归档失败，请重试。'
  } finally {
    archiveLoading.value = false
  }
}
</script>

<template>
  <div v-if="workspaceId" class="session-workbench">
    <section class="session-heading">
      <div>
        <p class="session-heading__eyebrow">CLOUD WORKING / NEXUM SESSION</p>
        <h1>云端会话</h1>
        <p>需求、PRD、OpenSpec、开发、测试和交付都在同一个可恢复会话里推进。</p>
      </div>
      <div class="session-heading__meta" aria-label="会话状态">
        <span class="status-mark" aria-hidden="true"></span>
        <span>服务端持久化</span>
        <span class="session-heading__separator">·</span>
        <span>工作区 {{ workspaceId }}</span>
        <span v-if="sessionBinding">· {{ sessionBinding.sessionId }}</span>
        <button
          v-if="sessionBinding"
          class="session-heading__archive"
          type="button"
          :disabled="archiveLoading || sessionBinding.status === 'ARCHIVED'"
          @click="archiveSession"
        >
          {{ sessionBinding.status === 'ARCHIVED' ? '已归档' : (archiveLoading ? '归档中…' : '归档会话') }}
        </button>
      </div>
    </section>

    <p v-if="sessionLoading" class="session-feedback" role="status">正在从服务端恢复会话…</p>
    <p v-else-if="sessionError" class="session-feedback session-feedback--error" role="alert">{{ sessionError }} <button type="button" @click="loadSession">重试恢复</button></p>
    <p v-else-if="sessionBinding?.status === 'ARCHIVED'" class="session-feedback" role="status">该会话已归档，只读保留历史消息。</p>

    <section class="session-layout" aria-label="云端工作台">
      <aside class="resource-panel" aria-labelledby="resource-title">
        <div class="panel-heading">
          <div>
            <p class="panel-kicker">WORKSPACE RESOURCES</p>
            <h2 id="resource-title">工作区资源</h2>
          </div>
          <RouterLink class="resource-link" :to="`/workspaces/${workspaceId}`">查看详情</RouterLink>
        </div>
        <p class="resource-summary">资源由平台服务端统一管理，Agent 只能在当前工作区边界内操作。</p>
        <ul class="resource-list">
          <li v-for="resource in resourceSlots" :key="resource.key" class="resource-item">
            <div>
              <strong>{{ resource.label }}/</strong>
              <span>{{ resource.detail }}</span>
            </div>
            <span class="resource-state">{{ resource.state }}</span>
          </li>
        </ul>
        <div class="recovery-note" role="status">
          <span class="recovery-note__dot" aria-hidden="true"></span>
          <div>
            <strong>会话可恢复</strong>
            <p>刷新、断线或 Runtime 重启后，从服务端继续读取消息和事件。</p>
          </div>
        </div>
      </aside>

      <AgentChatSurface
        v-if="useApiSession && sessionBinding && sessionBinding.status !== 'ARCHIVED'"
        :key="sessionBinding.sessionId"
        :session-id="sessionBinding.sessionId"
        :adapter="sessionAdapter || undefined"
        title="云端主会话"
      />
      <AgentPanel v-else :workspace-id="workspaceId" />
    </section>
  </div>
  <section v-else class="session-empty" role="alert">
    <h1>找不到工作区会话</h1>
    <p>请从项目或工作区入口重新打开。</p>
    <RouterLink to="/projects">返回项目列表</RouterLink>
  </section>
</template>

<style lang="scss" scoped>
.session-workbench { display: grid; min-width: 0; min-height: calc(100vh - 7.5rem); gap: 1rem; }
.session-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.session-heading__eyebrow, .panel-kicker { margin: 0 0 0.55rem; color: var(--color-accent); font-size: 0.64rem; font-weight: 800; letter-spacing: 0.12em; }
.session-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.8rem, 4vw, 2.7rem); letter-spacing: -0.07em; }
.session-heading p:last-child { margin: 0.55rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }
.session-heading__meta { display: flex; align-items: center; gap: 0.35rem; color: var(--color-text-muted); font-size: 0.68rem; white-space: nowrap; }
.session-heading__separator { color: var(--color-border-strong); }
.session-heading__archive { padding: 0.35rem 0.55rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font: inherit; }
.session-heading__archive:disabled { cursor: default; opacity: 0.6; }
.status-mark, .recovery-note__dot { width: 0.45rem; height: 0.45rem; border-radius: 50%; background: var(--color-accent); box-shadow: 0 0 0 0.22rem var(--color-accent-soft); }
.session-feedback { margin: 0; padding: 0.6rem 0.8rem; border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.72rem; }
.session-feedback--error { border-color: var(--color-danger-line); background: var(--color-danger-soft); color: var(--color-danger); }
.session-feedback button { margin-left: 0.45rem; border: 0; background: transparent; color: inherit; cursor: pointer; font: inherit; font-weight: 800; text-decoration: underline; }
.session-layout { display: grid; min-height: 0; grid-template-columns: minmax(15rem, 0.7fr) minmax(24rem, 1.6fr); gap: 0.75rem; }
.resource-panel, .session-layout :deep(.agent-panel) { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.resource-panel { display: flex; min-height: 32rem; flex-direction: column; padding: 1rem; }
.panel-heading { display: flex; align-items: start; justify-content: space-between; gap: 0.5rem; padding-bottom: 0.9rem; border-bottom: 1px solid var(--color-border); }
.panel-heading h2 { margin: 0; color: var(--color-text-primary); font-size: 0.95rem; }
.resource-link { color: var(--color-text-muted); font-size: 0.67rem; text-decoration: none; }
.resource-link:hover { color: var(--color-accent); text-decoration: underline; }
.resource-summary { margin: 0.9rem 0; color: var(--color-text-secondary); font-size: 0.72rem; line-height: 1.55; }
.resource-list { display: grid; gap: 0.5rem; margin: 0; padding: 0; list-style: none; }
.resource-item { display: grid; gap: 0.45rem; padding: 0.7rem; border: 1px solid var(--color-fill); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.resource-item div { display: grid; gap: 0.25rem; }
.resource-item strong { color: var(--color-text-primary); font: 700 0.76rem ui-monospace, SFMono-Regular, Menlo, monospace; }
.resource-item span { color: var(--color-text-muted); font-size: 0.67rem; line-height: 1.4; }
.resource-state { justify-self: start; color: var(--color-accent); font-size: 0.62rem; font-weight: 700; }
.recovery-note { display: flex; align-items: flex-start; gap: 0.65rem; margin-top: auto; padding: 0.75rem; border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-md); background: var(--color-accent-soft); }
.recovery-note__dot { flex: 0 0 auto; margin-top: 0.25rem; }
.recovery-note strong { color: var(--color-text-primary); font-size: 0.72rem; }
.recovery-note p { margin: 0.3rem 0 0; color: var(--color-text-secondary); font-size: 0.65rem; line-height: 1.5; }
.session-empty { display: grid; gap: 0.75rem; align-content: center; min-height: 50vh; padding: 2rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.session-empty h1, .session-empty p { margin: 0; }
.session-empty h1 { color: var(--color-text-primary); font-size: 1.35rem; }
.session-empty p { color: var(--color-text-secondary); font-size: 0.78rem; }
.session-empty a { color: var(--color-accent); font-size: 0.75rem; }
@media (max-width: 58rem) { .session-layout { grid-template-columns: minmax(0, 1fr); } .resource-panel { min-height: auto; } .recovery-note { margin-top: 1rem; } }
@media (max-width: 40rem) { .session-heading { align-items: stretch; flex-direction: column; } .session-heading__meta { white-space: normal; } .session-layout { display: block; } .session-layout :deep(.agent-panel) { min-height: 30rem; margin-top: 0.75rem; } }
</style>
