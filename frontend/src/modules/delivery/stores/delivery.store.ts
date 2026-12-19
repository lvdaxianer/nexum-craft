import { computed, reactive, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { normalizeDiffInput, type DiffInput } from 'dinghai-diff-viewer'
import { deliveryApi, type DeliveryApiResponse } from '../api/delivery.api'
import { isHttpApiMode } from '@/api'
import { translate } from '@/i18n'

export interface DeliveryStage {
  key: string
  label: string
  caption: string
  artifactLabel: string
}

export const DELIVERY_STAGES: readonly DeliveryStage[] = [
  { key: 'requirement', get label() { return translate('dl.stageRequirement') }, get caption() { return translate('dl.stageRequirementCaption') }, get artifactLabel() { return translate('dl.stageRequirementArtifact') } },
  { key: 'prd', get label() { return 'PRD' }, get caption() { return translate('dl.stagePrdCaption') }, get artifactLabel() { return 'PRD' } },
  { key: 'openspec', get label() { return 'OpenSpec' }, get caption() { return translate('dl.stageOpenspecCaption') }, get artifactLabel() { return 'OpenSpec' } },
  { key: 'development', get label() { return translate('dl.stageDev') }, get caption() { return translate('dl.stageDevCaption') }, get artifactLabel() { return translate('dl.stageDevArtifact') } },
  { key: 'testing', get label() { return translate('dl.stageTesting') }, get caption() { return translate('dl.stageTestingCaption') }, get artifactLabel() { return translate('dl.stageTestingArtifact') } },
  { key: 'deployment', get label() { return translate('dl.stageDeployment') }, get caption() { return translate('dl.stageDeploymentCaption') }, get artifactLabel() { return translate('dl.stageDeploymentArtifact') } },
]

export type ArtifactStatus = '未生成' | '生成中' | '待人工审核' | '已审核'

const deliveryApiMode = isHttpApiMode

export interface DeliveryArtifact {
  stageKey: string
  version: number
  status: ArtifactStatus
  summary: readonly string[]
  content: string
  previousContent: string | null
}

export interface DeliveryRound {
  id: string
  index: number
  title: string
  status: '进行中' | '已完成'
  activeStage: number
  nexumSessionId: string | null
  nexumLastSequence: number
  artifacts: Record<string, DeliveryArtifact>
}

export type DeliveryArtifactGenerator = (input: {
  stageKey: string
  stageLabel: string
  version: number
  sourceContent: string
}) => Promise<string>

export interface DiffDrawerState {
  open: boolean
  title: string
  subtitle: string
  input: DiffInput | null
}

const STAGE_CONTENT: Record<string, (version: number) => { summary: readonly string[]; content: string }> = {
  requirement: (v) => ({
    summary: [translate('dl.sumReq1'), translate('dl.sumReq2'), translate('dl.sumReq3')],
    content: `# 需求理解纪要 v${v}\n\n## 目标\n- 统一 AI Coding 交付入口，覆盖需求到部署\n- 阶段产物全部可追溯、可复现\n- 人工审核作为阶段闸门\n\n## 依据\n- 原材料第 1 节"项目背景"\n- 对话消息 #2、#5`,
  }),
  prd: (v) => ({
    summary: [translate('dl.sumPrd1'), translate('dl.sumPrd2'), translate('dl.sumPrd3')],
    content: `# PRD v${v} · 支付平台需求\n\n## 1. 目标与范围\n为内部研发团队提供统一的 AI Coding 交付工作台，覆盖需求到部署的六个阶段。${v > 1 ? '本期新增：审核人角色支持平台管理员单级审核，预留多人扩展。' : ''}\n\n## 2. 用户故事\n已整理 7 条可验证场景，其中 2 条来自对话补充。\n\n## 3. 待确认问题\n${v > 1 ? '待确认项从 2 项减少为 1 项：变更轮次的回退边界。' : '还有 2 项需要人工决策：审核人角色定义、变更轮次的回退边界。'}`,
  }),
  openspec: (v) => ({
    summary: [translate('dl.sumSpec1'), translate('dl.sumSpec2'), translate('dl.sumSpec3')],
    content: `# OpenSpec v${v}\n\n## 变更提案\n1. reviewer-role：审核人角色字段与校验\n2. review-flow：审核通过/驳回状态机\n3. evidence-log：审核证据记录\n\n## 能力清单\n- 审核人解析（平台管理员）\n- 审核状态流转\n- 证据链写入\n- 驳回后重新生成\n- 版本只读归档`,
  }),
  development: (v) => ({
    summary: [translate('dl.sumDev1'), '+193 −75', translate('dl.sumDev3')],
    content: `diff --git a/src/modules/review/review.service.ts b/src/modules/review/review.service.ts\n--- a/src/modules/review/review.service.ts\n+++ b/src/modules/review/review.service.ts\n@@ -32,4 +32,7 @@\n   async approve(id: string, actor: User) {\n-    await this.guard.assertAdmin(actor)\n+    await this.guard.assertReviewer(actor, artifact)\n+    const role = resolveReviewerRole(actor)\n+    this.evidence.record({ actor, role, artifact: id })\n     artifact.status = 'approved'\n`,
  }),
  testing: (v) => ({
    summary: [translate('dl.sumTest1'), translate('dl.sumTest2'), '6/6'],
    content: `# 测试报告 v${v}\n\n## 结果\n- 单元测试：24/24 通过\n- 契约测试：6/6 通过\n- 覆盖率：87%（行）/ 82%（分支）\n\n## 结论\n满足 OpenSpec v${v} 的全部验收标准，建议进入部署。`,
  }),
  deployment: (v) => ({
    summary: [translate('dl.sumDeploy1'), '200 · 18ms', '0.02%'],
    content: `# 验收报告 v${v}\n\n## 发布记录\n- 镜像 nexum-craft:a3f8c2d 构建并推送成功\n- 滚动更新 2/2 副本，旧版本 v1.3.1 保留可回滚\n\n## 冒烟验证\n- 登录 / 创建工作区 / 审核流 5 条关键路径全部通过\n- P95 延迟较上版 +12ms（阈值内，建议观察）`,
  }),
}

const CHANGESET_OLD = `async approve(id: string, actor: User) {\n  await this.guard.assertAdmin(actor)\n  const artifact = await this.load(id)\n  artifact.status = 'approved'\n  this.log.info('approved by admin', actor.name)\n}`

const CHANGESET_NEW = `async approve(id: string, actor: User) {\n  await this.guard.assertReviewer(actor, artifact)\n  const role = resolveReviewerRole(actor)\n  const artifact = await this.load(id)\n  this.evidence.record({ actor, role, artifact: id })\n  artifact.status = 'approved'\n  this.log.info('approved', { actor: actor.name, role })\n}`

let roundSeed = 1

function buildRound(index: number, title: string): DeliveryRound {
  return {
    id: `round-${index}-${roundSeed++}`,
    index,
    title,
    status: '进行中',
    activeStage: 0,
    nexumSessionId: null,
    nexumLastSequence: 0,
    artifacts: {},
  }
}

export const useDeliveryStore = defineStore('delivery', () => {
  const rounds = reactive<DeliveryRound[]>([buildRound(1, translate('dl.roundOneTitle'))])
  const activeRoundId = shallowRef(rounds[0].id)
  const materialName = shallowRef(translate('dl.materialName'))
  const materialMeta = shallowRef(translate('dl.materialMetaFull'))
  const isGenerating = shallowRef(false)
  const notice = shallowRef('')
  const agentNotifier = shallowRef<((content: string) => void) | null>(null)
  const artifactGenerator = shallowRef<DeliveryArtifactGenerator | null>(null)
  const apiWorkspaceId = shallowRef<string | null>(null)
  const apiMaterialContent = shallowRef('')
  const drawer = reactive<DiffDrawerState>({ open: false, title: '', subtitle: '', input: null })

  const activeRound = computed(() => rounds.find((round) => round.id === activeRoundId.value) ?? rounds[0])
  const currentStage = computed(() => DELIVERY_STAGES[activeRound.value.activeStage])
  const currentArtifact = computed<DeliveryArtifact | null>(() => activeRound.value.artifacts[currentStage.value.key] ?? null)
  const artifactStatus = computed<ArtifactStatus>(() => currentArtifact.value?.status ?? '未生成')
  const artifactVersion = computed(() => currentArtifact.value?.version ?? 0)
  const roundProgress = computed(() => Math.round((activeRound.value.activeStage / (DELIVERY_STAGES.length - 1)) * 100))
  const artifactLibrary = computed(() =>
    rounds.flatMap((round) =>
      DELIVERY_STAGES.filter((stage) => round.artifacts[stage.key]).map((stage) => ({
        roundId: round.id,
        roundIndex: round.index,
        stageKey: stage.key,
        label: `${stage.artifactLabel} v${round.artifacts[stage.key].version}`,
        status: round.artifacts[stage.key].status,
      })),
    ),
  )
  const evidenceItems = computed(() => {
    const items = [{ kind: 'source', title: translate('dl.sourceRef'), detail: `${materialName.value} · ${translate('dl.materialSection')}` }]
    for (const round of rounds) {
      for (const stage of DELIVERY_STAGES) {
        const artifact = round.artifacts[stage.key]
        if (artifact && artifact.status !== '未生成') {
          items.push({ kind: 'artifact', title: `${stage.artifactLabel} v${artifact.version}`, detail: `${translate('dl.roundIndex', { n: round.index })} · ${artifactStatusLabel(artifact.status)}` })
        }
      }
    }
    return items
  })

  function mapArtifactStatus(status: string): ArtifactStatus {
    if (status === 'PENDING_REVIEW') return '待人工审核'
    if (status === 'GENERATING') return '生成中'
    if (status === 'APPROVED') return '已审核'
    return '未生成'
  }

  function artifactStatusLabel(status: string): string {
    if (status === '待人工审核') return translate('dl.stPending')
    if (status === '生成中') return translate('dl.stGenerating')
    if (status === '已审核') return translate('dl.stApproved')
    return translate('dl.stNotGenerated')
  }

  function roundStatusLabel(status: string): string {
    return status === '已完成' ? translate('dl.roundDone') : translate('dl.roundActive')
  }

  function contentSummary(content: string): readonly string[] {
    return content.split('\n').map((line) => line.trim()).filter(Boolean).slice(0, 3)
  }

  function syncFromApi(response: DeliveryApiResponse): void {
    const artifactById = new Map(response.artifacts.map((artifact) => [artifact.id, artifact]))
    const artifacts = Object.fromEntries(response.artifacts
      .filter((artifact) => artifact.stage !== 'requirement' || artifact.status === 'APPROVED')
      .map((artifact) => {
        const previous = artifact.previousArtifactId ? artifactById.get(artifact.previousArtifactId) : undefined
        return [artifact.stage, {
          stageKey: artifact.stage,
          version: artifact.version,
          status: mapArtifactStatus(artifact.status),
          summary: contentSummary(artifact.content),
          content: artifact.content,
          previousContent: previous?.content ?? null,
        } satisfies DeliveryArtifact]
      })) as Record<string, DeliveryArtifact>
    const activeStage = Math.max(0, DELIVERY_STAGES.findIndex((stage) => stage.key === response.round.currentStage))
    const isCompleted = response.round.currentStage === 'deployment'
      && artifacts.deployment?.status === '已审核'
    const round: DeliveryRound = {
      id: String(response.round.id),
      index: 1,
      title: response.material.title,
      status: isCompleted ? '已完成' : '进行中',
      activeStage: isCompleted ? DELIVERY_STAGES.length - 1 : activeStage,
      nexumSessionId: response.round.nexumSessionId,
      nexumLastSequence: response.round.nexumLastSequence,
      artifacts,
    }
    rounds.splice(0, rounds.length, round)
    activeRoundId.value = round.id
    materialName.value = response.material.title
    apiMaterialContent.value = response.material.content
    materialMeta.value = translate('dl.materialLocked')
  }

  function notifyAgent(content: string): void {
    agentNotifier.value?.(content)
  }

  function setActiveRound(roundId: string): void {
    if (rounds.some((round) => round.id === roundId)) activeRoundId.value = roundId
  }

  async function generateCurrentArtifact(): Promise<void> {
    const round = activeRound.value
    const stage = currentStage.value
    if (isGenerating.value || artifactStatus.value === '生成中') return
    const existing = round.artifacts[stage.key]
    if (existing && existing.status === '待人工审核') return
    isGenerating.value = true
    if (deliveryApiMode) {
      try {
        const version = existing?.version ? existing.version + 1 : 1
        if (!artifactGenerator.value) throw new Error('DELIVERY_NEXUM_SESSION_REQUIRED')
        const content = await artifactGenerator.value({
          stageKey: stage.key,
          stageLabel: stage.label,
          version,
          sourceContent: apiMaterialContent.value,
        })
        const response = await deliveryApi.generate(round.id, stage.key, content)
        syncFromApi(response)
        notice.value = translate('dl.artifactGenerated', { label: stage.artifactLabel, version: artifactVersion.value })
        notifyAgent(translate('dl.artifactGeneratedAgent', { label: stage.artifactLabel, version: artifactVersion.value }))
      } finally {
        isGenerating.value = false
      }
      return
    }
    const version = (existing?.version ?? 0) + 1
    round.artifacts[stage.key] = {
      stageKey: stage.key,
      version,
      status: '生成中',
      summary: existing?.summary ?? [],
      content: existing?.content ?? '',
      previousContent: existing?.content ?? null,
    }
    await new Promise((resolve) => setTimeout(resolve, 500))
    const produced = STAGE_CONTENT[stage.key](version)
    round.artifacts[stage.key] = {
      stageKey: stage.key,
      version,
      status: '待人工审核',
      summary: produced.summary,
      content: produced.content,
      previousContent: existing?.content ?? null,
    }
    isGenerating.value = false
    notice.value = `${stage.artifactLabel} v${version} 已生成，等待人工审核`
    notifyAgent(translate('dl.artifactGeneratedAgent2', { label: stage.artifactLabel, version }))
  }

  async function approveCurrentArtifact(): Promise<void> {
    const round = activeRound.value
    const stage = currentStage.value
    const artifact = round.artifacts[stage.key]
    if (!artifact || artifact.status !== '待人工审核') return
    if (deliveryApiMode) {
      const response = await deliveryApi.review(round.id, stage.key, artifact.version, true, translate('dl.approvePassed'))
      syncFromApi(response)
      notice.value = stage.key === 'deployment' ? translate('dl.roundAccepted', { n: round.index }) : translate('dl.nextStageApproved', { label: stage.artifactLabel })
      return
    }
    artifact.status = '已审核'
    if (round.activeStage >= DELIVERY_STAGES.length - 1) {
      round.status = '已完成'
      notice.value = translate('dl.roundAccepted', { n: round.index })
      notifyAgent(translate('dl.roundAcceptedAgent', { n: round.index }))
      return
    }
    round.activeStage += 1
    const next = DELIVERY_STAGES[round.activeStage]
    notice.value = translate('dl.nextStage', { label: stage.artifactLabel, next: next.label })
    notifyAgent(`${stage.artifactLabel} v${artifact.version} 已审核通过。现在进入${next.label}阶段，历史对话与产物仍可回看。`)
  }

  async function rejectCurrentArtifact(): Promise<void> {
    const round = activeRound.value
    const artifact = round.artifacts[currentStage.value.key]
    if (!artifact || artifact.status !== '待人工审核') return
    if (deliveryApiMode) {
      const response = await deliveryApi.review(round.id, currentStage.value.key, artifact.version, false, '请补充修改意见')
      syncFromApi(response)
      notice.value = '已驳回，继续对话说明修改意见后可重新生成'
      return
    }
    artifact.status = '未生成'
    notice.value = '已驳回，继续对话说明修改意见后可重新生成'
    notifyAgent('收到驳回。请在对话里说明修改意见，我会基于意见生成新版本，旧版本保持只读可查。')
  }

  async function createRound(title = ''): Promise<void> {
    if (deliveryApiMode && apiWorkspaceId.value) {
      const response = await deliveryApi.create(
        apiWorkspaceId.value,
        title || `补充需求 · 第 ${rounds.length + 1} 轮`,
        apiMaterialContent.value,
      )
      syncFromApi(response)
      notice.value = `已开启轮次 ${rounds.length}，原材料与历史产物保持只读可查`
      return
    }
    const current = activeRound.value
    if (current.status === '进行中') current.status = '已完成'
    const index = rounds.length + 1
    const round = buildRound(index, title || `补充需求 · 第 ${index} 轮`)
    rounds.unshift(round)
    activeRoundId.value = round.id
    notice.value = `已开启轮次 ${index}，原材料与历史产物保持只读可查`
  }

  function openDiff(kind: 'artifact' | 'changeset'): void {
    const stage = currentStage.value
    const artifact = currentArtifact.value
    if (kind === 'changeset') {
      drawer.title = '变更 Diff · 研发产物'
      drawer.subtitle = `分支 feat/review-role · 基于 OpenSpec · 轮次 ${activeRound.value.index}`
      drawer.input = normalizeDiffInput({
        type: 'content',
        files: [{ path: 'src/modules/review/review.service.ts', oldContent: CHANGESET_OLD, newContent: CHANGESET_NEW }],
      })
    } else {
      if (!artifact || !artifact.previousContent) return
      drawer.title = `版本对比 · ${stage.artifactLabel}`
      drawer.subtitle = `v${artifact.version - 1} → v${artifact.version} · 轮次 ${activeRound.value.index}`
      drawer.input = normalizeDiffInput({
        type: 'content',
        files: [{ path: `${stage.key}.md`, oldContent: artifact.previousContent, newContent: artifact.content }],
      })
    }
    drawer.open = true
  }

  function closeDiff(): void {
    drawer.open = false
  }

  function attachAgentNotifier(notifier: ((content: string) => void) | null): void {
    agentNotifier.value = notifier
  }

  function attachArtifactGenerator(generator: DeliveryArtifactGenerator | null): void {
    artifactGenerator.value = generator
  }

  async function initializeFromApi(workspaceId: string, title: string, content = ''): Promise<void> {
    if (!deliveryApiMode) return
    apiWorkspaceId.value = workspaceId
    apiMaterialContent.value = content || `# ${title}\n\n来源：工作区需求材料 ${title}`
    try {
      syncFromApi(await deliveryApi.latest(workspaceId))
    } catch (error) {
      if (!(error instanceof Error) || !('code' in error) || (error as { code?: string }).code !== 'DELIVERY_NOT_FOUND') throw error
      syncFromApi(await deliveryApi.create(workspaceId, title, apiMaterialContent.value))
    }
  }

  async function bindNexumSession(sessionId: string): Promise<void> {
    if (!deliveryApiMode) return
    syncFromApi(await deliveryApi.bindNexumSession(activeRound.value.id, sessionId))
  }

  return {
    rounds,
    activeRoundId,
    activeRound,
    currentStage,
    currentArtifact,
    artifactStatus,
    artifactStatusLabel,
    roundStatusLabel,
    artifactVersion,
    roundProgress,
    artifactLibrary,
    evidenceItems,
    materialName,
    materialMeta,
    isGenerating,
    notice,
    drawer,
    stages: DELIVERY_STAGES,
    setActiveRound,
    generateCurrentArtifact,
    approveCurrentArtifact,
    rejectCurrentArtifact,
    createRound,
    initializeFromApi,
    bindNexumSession,
    openDiff,
    closeDiff,
    attachAgentNotifier,
    attachArtifactGenerator,
  }
})
