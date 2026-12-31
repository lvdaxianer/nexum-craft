<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElButton, ElMessage } from 'element-plus'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { NexumEvent } from 'nexum-ai/client'
import { isHttpApiMode } from '@/api'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import DiffDrawer from '@/components/diff/DiffDrawer.vue'
import { createAndBindDeliverySession, createDeliveryNexumAdapter } from '../api/delivery.api'
import { createMockChatAdapter, type MockChatAdapter } from '../mocks/mock-chat-adapter'
import { useDeliveryStore, DELIVERY_STAGES, type DeliveryArtifactGenerator } from '../stores/delivery.store'
import { notifyError } from '@/utils/notify'
import { withChatCompletionNotification } from '@/utils/chat-completion-notify'
import { createNexumRunRecoveryTracker } from '@/utils/nexum-recovery-events'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const route = useRoute()
const store = useDeliveryStore()
const useApiDelivery = isHttpApiMode

const adapters = new Map<string, ChatProtocolAdapter | MockChatAdapter>()

function adapterFor(roundId: string): ChatProtocolAdapter | MockChatAdapter {
  const existing = adapters.get(roundId)
  if (existing) return existing
  if (useApiDelivery) {
    const adapter = withChatCompletionNotification(createDeliveryNexumAdapter(roundId), {
      title: () => store.rounds.find((round) => round.id === roundId)?.title ?? t('route.deliveryWorkbench'),
    })
    adapters.set(roundId, adapter)
    return adapter
  }
  const adapter = createMockChatAdapter({
    sessionId: `delivery-${roundId}`,
    initialMessages: [
      { role: 'assistant', content: t('dl.introAssistant') },
      { role: 'system', content: t('dl.introSystem') },
    ],
  })
  adapter.setReplyProvider(() => [
    t('dl.supplementRecorded', { stage: store.currentStage.label, artifact: store.currentStage.artifactLabel }),
  ])
  adapters.set(roundId, adapter)
  return adapter
}

const activeAdapter = computed(() => adapterFor(store.activeRoundId))

const terminalEventTypes = new Set<NexumEvent['type']>([
  'run.completed',
  'run.failed',
  'run.cancelled',
  'run.timeout',
  'session.failed',
  'session.cancelled',
])

async function generateArtifactWithNexum(
  adapter: ChatProtocolAdapter,
  input: Parameters<DeliveryArtifactGenerator>[0],
): Promise<string> {
  const sessionID = store.activeRound.nexumSessionId
  if (!sessionID) throw new Error('DELIVERY_NEXUM_SESSION_REQUIRED')

  const abortController = new AbortController()
  const recoveryTracker = createNexumRunRecoveryTracker()
  let content = ''
  const eventStream = adapter.subscribeEvents({
    sessionID,
    afterSequence: store.activeRound.nexumLastSequence,
    signal: abortController.signal,
  })
  const eventConsumer = (async () => {
    for await (const event of eventStream) {
      if (event.type === 'assistant.text') {
        const text = (event.data as { content?: unknown } | undefined)?.content
        if (typeof text === 'string') content += text
      }
      if (!recoveryTracker.observe(event) && terminalEventTypes.has(event.type)) break
    }
  })()

  try {
    await adapter.sendMessage({
      sessionID,
      text: [
        t('dl.generateRequest', { stage: input.stageLabel, version: input.version }),
        t('dl.generateRules'),
        t('dl.stageKeyLabel', { key: input.stageKey }),
        t('dl.rawMaterial'),
        input.sourceContent,
      ].join('\n\n'),
    })
    await eventConsumer
  } catch (error) {
    abortController.abort()
    throw error
  }
  const artifact = content.trim()
  if (!artifact) throw new Error('DELIVERY_NEXUM_EMPTY_ARTIFACT')
  return artifact
}

onMounted(async () => {
  if (!useApiDelivery) return
  try {
    const workspaceId = String(route.params.id)
    await store.initializeFromApi(workspaceId, t('dl.material'))
    if (!store.activeRound.nexumSessionId) {
      const bound = await createAndBindDeliverySession(
        store.activeRound.id,
        workspaceId,
      )
      await store.bindNexumSession(bound.sessionId)
      adapters.set(store.activeRound.id, bound.adapter)
    }
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('dl.connectFailed'))
  }
})

watch(
  activeAdapter,
  (adapter) => {
    store.attachAgentNotifier(
      'pushAssistantMessage' in adapter
        ? (content) => adapter.pushAssistantMessage(content)
        : null,
    )
    store.attachArtifactGenerator(
      useApiDelivery ? (input) => generateArtifactWithNexum(adapter, input) : null,
    )
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  adapters.forEach((adapter) => {
    if ('destroy' in adapter) adapter.destroy()
  })
  store.attachAgentNotifier(null)
  store.attachArtifactGenerator(null)
})

const reviewPending = computed(() => store.artifactStatus === '待人工审核')
const currentStageArtifactLabel = computed(() => store.currentStage.artifactLabel)
const archiveTab = shallowRef(0)
const archiveTabs = computed(() => [t('dl.tabMaterial'), `${t('dl.tabEvidence')} · ${store.evidenceItems.length}`, `${t('dl.tabArtifact')} · ${store.artifactLibrary.length}`])

function stageState(index: number): 'done' | 'active' | 'review' | 'pending' {
  const round = store.activeRound
  if (round.status === '已完成') return 'done'
  if (index < round.activeStage) return 'done'
  if (index === round.activeStage) return reviewPending.value ? 'review' : 'active'
  return 'pending'
}

async function generate(): Promise<void> {
  await store.generateCurrentArtifact()
  if (store.notice) ElMessage.success(store.notice)
}

function approve(): void {
  store.approveCurrentArtifact()
  if (store.notice) ElMessage.success(store.notice)
}

function reject(): void {
  store.rejectCurrentArtifact()
  if (store.notice) ElMessage.info(store.notice)
}

function newRound(): void {
  store.createRound()
  ElMessage.success(store.notice)
}
</script>

<template>
  <div class="delivery-page">
    <!-- 页头 -->
    <header class="delivery-topbar">
      <div class="delivery-topbar__left">
        <span class="ws-crumb">{{ t('dl.crumb') }}</span>
        <RouterLink class="ws-current" to="/workspaces">🗂 {{ store.activeRound.title }} ▾</RouterLink>
        <h1>{{ t('dl.title') }}</h1>
        <span class="round-badge">{{ t('dl.roundBadge', { index: store.activeRound.index, total: store.rounds.length }) }}</span>
      </div>
      <div class="delivery-topbar__meta">
        <span>{{ store.materialName }}</span>
        <span>{{ t('dl.progress', { n: store.roundProgress }) }}</span>
      </div>
    </header>

    <!-- 阶段流水线 -->
    <nav class="pipeline" :aria-label="t('dl.pipelineAria')">
      <template v-for="(stage, index) in DELIVERY_STAGES" :key="stage.key">
        <div
          class="pl-stage"
          :class="[`is-${stageState(index)}`]"
          :data-stage="stage.key"
          :title="stage.caption"
        >
          <span class="pl-stage__dot" aria-hidden="true">
            {{ stageState(index) === 'done' ? '✓' : stageState(index) === 'review' ? '!' : String(index + 1) }}
          </span>
          <strong>{{ stage.label }}</strong>
        </div>
        <span v-if="index < DELIVERY_STAGES.length - 1" class="pl-line" :class="{ 'is-done': stageState(index) === 'done' }"></span>
      </template>
    </nav>

    <div class="delivery-layout">
      <!-- 轮次栏 -->
      <aside class="rounds-rail" :aria-label="t('dl.roundsAria')">
        <span class="rail-title">{{ t('dl.roundsTitle') }}</span>
        <button
          v-for="round in store.rounds"
          :key="round.id"
          class="round-card"
          :class="{ 'is-active': round.id === store.activeRoundId }"
          :data-round-id="round.id"
          type="button"
          @click="store.setActiveRound(round.id)"
        >
          <span class="round-card__top">
            <strong>{{ t('dl.roundIndex', { n: round.index }) }}</strong>
            <span class="round-state" :class="round.status === '已完成' ? 'is-done' : 'is-running'">
              {{ round.status === '已完成' ? t('dl.roundDone') : DELIVERY_STAGES[round.activeStage].label }}
            </span>
          </span>
          <p>{{ round.title }}</p>
          <span class="round-dots" aria-hidden="true">
            <i
              v-for="(stage, index) in DELIVERY_STAGES"
              :key="stage.key"
              :class="{ done: round.status === '已完成' || index < round.activeStage, now: round.status === '进行中' && index === round.activeStage }"
            ></i>
          </span>
        </button>
        <button class="new-round" data-testid="new-round" type="button" @click="newRound">{{ t('dl.newRound') }}</button>
      </aside>

      <!-- 中央：阶段动作 + 产物 + 会话 -->
      <main class="stage-column">
        <div v-if="reviewPending" class="review-banner" role="status">
          <span class="review-banner__text">
            {{ t('dl.reviewBanner', { label: currentStageArtifactLabel, version: store.artifactVersion }) }}
            <small>{{ t('dl.reviewBannerHint') }}</small>
          </span>
          <div class="review-banner__actions">
            <ElButton data-testid="reject-artifact" @click="reject">{{ t('dl.reject') }}</ElButton>
            <ElButton data-testid="approve-artifact" type="warning" @click="approve">{{ t('dl.approve') }}</ElButton>
          </div>
        </div>

        <div class="action-bar">
          <div class="action-bar__stage">
            <span class="action-bar__num">{{ String(store.activeRound.activeStage + 1).padStart(2, '0') }}</span>
            <div>
              <h2>{{ store.currentStage.label }} · {{ store.currentStage.artifactLabel }}</h2>
              <p>{{ t('dl.stageCaption', { caption: store.currentStage.caption }) }}</p>
            </div>
          </div>
          <div class="action-bar__actions">
            <ElButton
              v-if="store.activeRound.status === '进行中' && !reviewPending"
              data-testid="generate-artifact"
              type="primary"
              :loading="store.isGenerating"
              @click="generate"
            >
              {{ store.isGenerating ? t('dl.generating') : t('dl.generate', { label: store.currentStage.artifactLabel }) }}
            </ElButton>
            <span v-if="store.activeRound.status === '已完成'" class="round-done-tag">{{ t('dl.roundDoneTag') }}</span>
          </div>
        </div>

        <!-- 产物卡 -->
        <section class="artifact-card" :aria-label="t('dl.artifactAria')">
          <template v-if="store.currentArtifact && store.artifactStatus !== '未生成'">
            <header class="artifact-card__head">
              <div>
                <strong>{{ currentStageArtifactLabel }} v{{ store.artifactVersion }}</strong>
                <small>{{ t('dl.roundRuntime', { n: store.activeRound.index }) }}</small>
              </div>
              <span class="artifact-tag" :class="reviewPending ? 'is-pending' : store.artifactStatus === '生成中' ? 'is-running' : 'is-approved'">
                {{ store.artifactStatus }}
              </span>
            </header>
            <div v-if="store.artifactStatus === '生成中'" :class="'artifact-skeleton'" :aria-label="t('dl.stGenerating')">
              <span></span><span></span><span></span>
            </div>
            <ul v-else class="artifact-summary">
              <li v-for="line in store.currentArtifact.summary" :key="line">{{ line }}</li>
            </ul>
            <footer v-if="store.artifactStatus !== '生成中'" class="artifact-card__actions">
              <ElButton
                v-if="store.currentArtifact.previousContent"
                data-testid="open-version-compare"
                link
                type="primary"
                @click="store.openDiff('artifact')"
              >
                {{ t('dl.comparePrev') }}
              </ElButton>
              <ElButton
                v-if="store.currentStage.key === 'development'"
                data-testid="open-changeset-diff"
                link
                type="primary"
                @click="store.openDiff('changeset')"
              >
                {{ t('dl.viewDiff') }}
              </ElButton>
            </footer>
          </template>
          <div v-else class="artifact-empty">
            <span class="artifact-empty__icon" aria-hidden="true">✦</span>
            <strong>{{ t('dl.noArtifact', { label: store.currentStage.artifactLabel }) }}</strong>
            <p>{{ t('dl.noArtifactDesc', { label: store.currentStage.label }) }}</p>
          </div>
        </section>

        <!-- Agent 会话 -->
        <section class="chat-panel" :aria-label="t('dl.chatAria')">
          <AgentChatSurface
            :key="store.activeRound.nexumSessionId || store.activeRoundId"
            :session-id="store.activeRound.nexumSessionId || `delivery-${store.activeRoundId}`"
            :adapter="activeAdapter"
            :title="t('dl.alignTitle')"
          />
        </section>
      </main>

      <!-- 档案栏 -->
      <aside class="archive-card" :aria-label="t('dl.archiveAria')">
        <div class="archive-tabs" role="tablist">
          <button
            v-for="(tab, tabIndex) in archiveTabs"
            :key="tab"
            class="archive-tab"
            :class="{ 'is-active': archiveTab === tabIndex }"
            type="button"
            role="tab"
            @click="archiveTab = tabIndex"
          >
            {{ tab }}
          </button>
        </div>
        <div v-if="archiveTab === 0" class="archive-body">
          <div class="file-row">
            <span class="file-row__icon" aria-hidden="true">MD</span>
            <div>
              <strong>{{ store.materialName }}</strong>
              <small>{{ store.materialMeta }}</small>
            </div>
          </div>
          <p class="archive-note">{{ t('dl.materialOnce') }}</p>
        </div>
        <div v-else-if="archiveTab === 1" class="archive-body">
          <ul class="evidence-list">
            <li v-for="item in store.evidenceItems" :key="`${item.kind}-${item.title}`">
              <span class="evidence-dot" :class="`is-${item.kind}`" aria-hidden="true"></span>
              <div><strong>{{ item.title }}</strong><small>{{ item.detail }}</small></div>
            </li>
          </ul>
        </div>
        <div v-else class="archive-body">
          <p v-if="!store.artifactLibrary.length" class="archive-note">{{ t('dl.noArtifacts') }}</p>
          <button
            v-for="item in store.artifactLibrary"
            :key="`${item.roundId}-${item.stageKey}`"
            class="library-row"
            type="button"
            @click="store.setActiveRound(item.roundId)"
          >
            <strong>{{ item.label }}</strong>
            <small>{{ t('dl.roundIndex', { n: item.roundIndex }) }} · {{ store.artifactStatusLabel(item.status) }}</small>
          </button>
        </div>
      </aside>
    </div>

    <DiffDrawer
      :open="store.drawer.open"
      :title="store.drawer.title"
      :subtitle="store.drawer.subtitle"
      :input="store.drawer.input"
      @close="store.closeDiff()"
    />
  </div>
</template>

<style lang="scss" scoped>
.delivery-page { display: grid; gap: 0.8rem; min-width: 0; }

/* 页头 */
.delivery-topbar { display: flex; align-items: center; justify-content: space-between; gap: 1rem; }
.delivery-topbar__left { display: flex; align-items: center; gap: 0.7rem; min-width: 0; }
.ws-crumb { color: var(--color-text-muted); font-size: 0.74rem; white-space: nowrap; }
.ws-current { padding: 0.32rem 0.6rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-text-primary); font-size: 0.76rem; font-weight: 700; text-decoration: none; white-space: nowrap; }
.ws-current:hover { border-color: var(--color-accent-line); color: var(--color-accent); }
.delivery-topbar h1 { margin: 0; color: var(--color-text-primary); font-size: 1.2rem; letter-spacing: -0.03em; white-space: nowrap; }
.round-badge { padding: 0.22rem 0.6rem; border: 1px solid var(--color-border); border-radius: var(--radius-pill); background: var(--color-surface); color: var(--color-text-secondary); font-size: 0.66rem; font-weight: 700; white-space: nowrap; }
.delivery-topbar__meta { display: flex; gap: 0.7rem; color: var(--color-text-muted); font-size: 0.7rem; white-space: nowrap; }

/* 流水线 */
.pipeline { display: flex; align-items: center; padding: 0.5rem 0.65rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: var(--shadow-panel); overflow-x: auto; }
.pl-stage { display: flex; align-items: center; gap: 0.45rem; padding: 0.4rem 0.65rem; border-radius: var(--radius-sm); color: var(--color-text-muted); white-space: nowrap; }
.pl-stage__dot { display: grid; width: 1.45rem; height: 1.45rem; place-items: center; border: 1.5px solid currentcolor; border-radius: 50%; font-size: 0.58rem; font-weight: 800; }
.pl-stage strong { font-size: 0.76rem; }
.pl-stage.is-done { color: var(--color-text-secondary); }
.pl-stage.is-done .pl-stage__dot { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.pl-stage.is-active { background: var(--color-accent-soft); color: var(--color-accent); }
.pl-stage.is-active strong { font-weight: 800; }
.pl-stage.is-review { background: var(--color-warning-soft); color: var(--color-warning); }
.pl-line { flex: 1; min-width: 0.8rem; height: 1.5px; margin: 0 0.1rem; background: var(--color-border); }
.pl-line.is-done { background: var(--color-accent); }

/* 布局 */
.delivery-layout { display: grid; grid-template-columns: 12.5rem minmax(0, 1fr) 16.5rem; gap: 0.9rem; align-items: start; }

/* 轮次栏 */
.rounds-rail { position: sticky; top: 0.6rem; display: grid; gap: 0.5rem; }
.rail-title { padding: 0 0.2rem; color: var(--color-text-muted); font-size: 0.62rem; font-weight: 800; letter-spacing: 0.12em; }
.round-card { display: grid; gap: 0.3rem; padding: 0.7rem 0.8rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); cursor: pointer; text-align: left; }
.round-card.is-active { border-color: var(--color-accent-line); background: var(--color-accent-soft); }
.round-card__top { display: flex; align-items: center; justify-content: space-between; gap: 0.4rem; }
.round-card__top strong { font-size: 0.76rem; }
.round-state { padding: 0.15rem 0.45rem; border-radius: var(--radius-pill); font-size: 0.58rem; font-weight: 800; white-space: nowrap; }
.round-state.is-done { background: var(--color-fill); color: var(--color-text-muted); }
.round-state.is-running { background: var(--color-warning-soft); color: var(--color-warning); }
.round-card p { margin: 0; overflow: hidden; color: var(--color-text-secondary); font-size: 0.68rem; text-overflow: ellipsis; white-space: nowrap; }
.round-dots { display: flex; gap: 0.18rem; margin-top: 0.15rem; }
.round-dots i { width: 0.34rem; height: 0.34rem; border-radius: 50%; background: var(--color-border-strong); }
.round-dots i.done { background: var(--color-accent); }
.round-dots i.now { background: var(--color-warning); }
.new-round { padding: 0.65rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-md); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.72rem; font-weight: 700; }
.new-round:hover { border-color: var(--color-accent-line); color: var(--color-accent); }

/* 中央列 */
.stage-column { display: grid; gap: 0.8rem; min-width: 0; }
.review-banner { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.75rem 1rem; border: 1px solid color-mix(in srgb, var(--color-warning) 40%, transparent); border-radius: var(--radius-lg); background: linear-gradient(100deg, var(--color-warning-soft), transparent); }
.review-banner__text { color: var(--color-warning); font-size: 0.8rem; font-weight: 800; }
.review-banner__text small { margin-left: 0.5rem; color: var(--color-text-secondary); font-weight: 400; }
.review-banner__actions { display: flex; gap: 0.5rem; }

.action-bar { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.8rem 1.05rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: var(--shadow-panel); }
.action-bar__stage { display: flex; align-items: center; gap: 0.7rem; min-width: 0; }
.action-bar__num { display: grid; width: 2rem; height: 2rem; flex: 0 0 auto; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.8rem; font-weight: 900; }
.action-bar h2 { margin: 0; color: var(--color-text-primary); font-size: 0.95rem; }
.action-bar p { margin: 0.2rem 0 0; color: var(--color-text-muted); font-size: 0.66rem; }
.round-done-tag { color: var(--color-accent); font-size: 0.78rem; font-weight: 800; white-space: nowrap; }

/* 产物卡 */
.artifact-card { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: var(--shadow-panel); overflow: hidden; }
.artifact-card__head { display: flex; align-items: center; justify-content: space-between; gap: 0.8rem; padding: 0.75rem 1.05rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); }
.artifact-card__head strong { font-size: 0.85rem; }
.artifact-card__head small { display: block; margin-top: 0.15rem; color: var(--color-text-muted); font-size: 0.62rem; }
.artifact-tag { padding: 0.22rem 0.55rem; border-radius: var(--radius-pill); font-size: 0.62rem; font-weight: 800; white-space: nowrap; }
.artifact-tag.is-pending { background: var(--color-warning-soft); color: var(--color-warning); }
.artifact-tag.is-running { background: var(--color-cool-soft); color: var(--color-cool); }
.artifact-tag.is-approved { background: var(--color-accent-soft); color: var(--color-accent); }
.artifact-summary { display: grid; gap: 0.4rem; margin: 0; padding: 0.8rem 1.05rem; color: var(--color-text-secondary); font-size: 0.74rem; list-style: none; }
.artifact-summary li::before { content: '· '; color: var(--color-accent); font-weight: 900; }
.artifact-card__actions { display: flex; gap: 0.8rem; padding: 0.6rem 1.05rem 0.75rem; border-top: 1px solid var(--color-border); }
.artifact-empty { display: grid; justify-items: center; gap: 0.45rem; padding: 1.8rem 1rem; text-align: center; }
.artifact-empty__icon { display: grid; width: 2.6rem; height: 2.6rem; place-items: center; border-radius: 0.7rem; background: var(--color-accent-soft); color: var(--color-accent); font-size: 1.05rem; }
.artifact-empty strong { color: var(--color-text-primary); font-size: 0.85rem; }
.artifact-empty p { max-width: 24rem; margin: 0; color: var(--color-text-muted); font-size: 0.7rem; line-height: 1.6; }
.artifact-skeleton { display: grid; gap: 0.55rem; padding: 0.9rem 1.05rem; }
.artifact-skeleton span { position: relative; height: 0.8rem; overflow: hidden; border-radius: 0.3rem; background: var(--color-fill); }
.artifact-skeleton span:nth-child(1) { width: 72%; }
.artifact-skeleton span:nth-child(2) { width: 88%; }
.artifact-skeleton span:nth-child(3) { width: 55%; }
.artifact-skeleton span::after { position: absolute; inset: 0; background: linear-gradient(100deg, transparent 30%, rgba(255, 255, 255, 0.85) 50%, transparent 70%); content: ''; animation: skeleton-shimmer 1.3s linear infinite; transform: translateX(-100%); }
@keyframes skeleton-shimmer { 100% { transform: translateX(100%); } }

/* 会话 */
.chat-panel { height: 34rem; overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: var(--shadow-panel); }

/* 档案栏 */
.archive-card { position: sticky; top: 0.6rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: var(--shadow-panel); overflow: hidden; }
.archive-tabs { display: flex; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); }
.archive-tab { flex: 1; padding: 0.65rem 0; border: 0; border-bottom: 2px solid transparent; background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.72rem; font-weight: 700; }
.archive-tab.is-active { border-bottom-color: var(--color-accent); background: var(--color-surface); color: var(--color-accent); }
.archive-body { display: grid; gap: 0.7rem; padding: 0.9rem 1rem; }
.file-row { display: flex; align-items: center; gap: 0.55rem; padding: 0.55rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface-inset); }
.file-row__icon { display: grid; width: 1.7rem; height: 1.9rem; place-items: center; border-radius: 0.3rem; background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.48rem; font-weight: 900; }
.file-row strong { display: block; font-size: 0.7rem; }
.file-row small { display: block; margin-top: 0.12rem; color: var(--color-text-muted); font-size: 0.6rem; }
.archive-note { margin: 0; color: var(--color-text-muted); font-size: 0.64rem; line-height: 1.6; }
.evidence-list { display: grid; gap: 0.7rem; margin: 0; padding: 0; list-style: none; }
.evidence-list li { display: flex; gap: 0.5rem; align-items: flex-start; }
.evidence-dot { width: 0.45rem; height: 0.45rem; flex: 0 0 auto; margin-top: 0.25rem; border-radius: 50%; background: var(--color-accent); box-shadow: 0 0 0 0.18rem var(--color-accent-soft); }
.evidence-dot.is-artifact { background: var(--color-cool); box-shadow: 0 0 0 0.18rem var(--color-cool-soft); }
.evidence-list strong { display: block; color: var(--color-text-secondary); font-size: 0.68rem; }
.evidence-list small { display: block; margin-top: 0.12rem; color: var(--color-text-muted); font-size: 0.6rem; }
.library-row { display: grid; gap: 0.15rem; padding: 0.5rem 0.6rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface-inset); cursor: pointer; text-align: left; }
.library-row:hover { border-color: var(--color-accent-line); }
.library-row strong { color: var(--color-text-primary); font-size: 0.7rem; }
.library-row small { color: var(--color-text-muted); font-size: 0.6rem; }

@media (max-width: 76rem) {
  .delivery-layout { grid-template-columns: 11rem minmax(0, 1fr); }
  .archive-card { grid-column: 1 / -1; position: static; }
}

@media (max-width: 56rem) {
  .delivery-layout { grid-template-columns: 1fr; }
  .rounds-rail { position: static; grid-template-columns: repeat(auto-fill, minmax(10rem, 1fr)); }
  .rail-title, .new-round { grid-column: 1 / -1; }
  .delivery-topbar { align-items: flex-start; flex-direction: column; }
  .chat-panel { height: 26rem; }
}
</style>
