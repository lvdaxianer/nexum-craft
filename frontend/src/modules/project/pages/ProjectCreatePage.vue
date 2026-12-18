<script setup lang="ts">
import { computed, onMounted, reactive, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElInput, ElOption, ElSelect } from 'element-plus'
import { listModelsRequest } from '@/modules/marketplace/api'
import type { ModelRecord } from '@/modules/marketplace/stores/marketplace.store'
import { getPlatformRootStatusRequest, type PlatformRootStatus } from '../api'
import { createProjectRepositoryDraft, deriveRepositoryDirectory, isProjectRepositoryDraftValid, toProjectRepositoryInputs, type ProjectRepositoryDraft } from '../repository-config'
import ProjectCapabilityPicker from '../components/ProjectCapabilityPicker.vue'
import { useProjectStore, type ProjectScenario, type ProjectType } from '../stores/project.store'
import { saveSourcePreparation } from '@/modules/session/source-preparation'

const router = useRouter()
const store = useProjectStore()
const selectedScenario = shallowRef<ProjectScenario>('delivery')
const selectedType = shallowRef<ProjectType>('git')
const selectedTemplateId = shallowRef('')
const selectedTemplateVersion = shallowRef<number | null>(null)
const selectedPromptId = shallowRef('')
const selectedSkillIds = shallowRef<string[]>([])
const isSubmitting = shallowRef(false)
const errorMessage = shallowRef('')
const modelLoading = shallowRef(false)
const modelError = shallowRef('')
const models = shallowRef<ModelRecord[]>([])
const rootStatus = shallowRef<PlatformRootStatus | null>(null)
const rootLoading = shallowRef(false)
const form = reactive({ name: '', description: '', source: '', textModelId: '', multimodalModelId: '' })
let repositorySequence = 0
const repositories = reactive<ProjectRepositoryDraft[]>([createProjectRepositoryDraft(`repository-${++repositorySequence}`)])
const idempotencyKey = shallowRef('')

const textModels = computed(() => models.value.filter((model) => model.type === 'text-generation' && model.enabled))
const multimodalModels = computed(() => models.value.filter((model) => model.type === 'multimodal' && model.enabled))
const repositoryRows = repositories
const hasValidGitRepositories = computed(() => repositories.length > 0 && repositories.every(isProjectRepositoryDraftValid))
const hasValidSource = computed(() => {
  if (selectedScenario.value === 'qa' || selectedType.value === 'blank') return true
  return selectedType.value === 'git' ? hasValidGitRepositories.value : Boolean(form.source.trim())
})
const canSubmit = computed(() => Boolean(
  form.name.trim()
  && hasValidSource.value
  && form.textModelId
  && form.multimodalModelId
  && (selectedScenario.value !== 'custom' || Boolean(selectedTemplateId.value ? selectedTemplateVersion.value : selectedPromptId.value))
  && rootStatus.value?.usable === true
))

const scenarioOptions: Array<{ scenario: ProjectScenario; icon: string; label: string; detail: string }> = [
  { scenario: 'delivery', icon: '🚀', label: '代码交付', detail: '从需求分析、PRD、OpenSpec 到开发、测试和部署验收' },
  { scenario: 'qa', icon: '💬', label: 'AI 问答', detail: '围绕参考资料持续问答，使用一个长期主会话' },
  { scenario: 'custom', icon: '🧩', label: '自定义场景', detail: '复用已发布场景模板，或手动组合 Prompt 与 Skill（二选一）' },
]

const upcomingScenarios: Array<{ icon: string; label: string; detail: string }> = [
  { icon: '🔍', label: '代码分析', detail: '挂载已有仓库（只读），生成架构梳理与技术债报告' },
  { icon: '📝', label: '文档创作', detail: '方案 / 标书 / 制度：大纲 → 初稿 → 评审 → 定稿导出' },
  { icon: '🧩', label: '原型验证', detail: '一句话需求生成可交互原型与预览链接' },
  { icon: '📊', label: '数据分析', detail: '上传 Excel/CSV，沙箱分析并生成图表报告' },
  { icon: '⏱️', label: '定时巡检', detail: '调度驱动的日报、巡检与异常提醒' },
  { icon: '🛠️', label: 'Skill 工坊', detail: '开发、调试、评测 Skill，直通广场审核' },
]

const typeOptions: Array<{ type: ProjectType; icon: string; label: string; detail: string }> = [
  { type: 'git', icon: '🗃️', label: 'Git 仓库', detail: '从远程仓库 Clone 代码' },
  { type: 'folder', icon: '📁', label: '普通文件夹', detail: '使用服务器上的已有目录' },
  { type: 'blank', icon: '✨', label: '空白探索', detail: '创建一个全新的实验目录' },
]

function selectScenario(scenario: ProjectScenario): void {
  selectedScenario.value = scenario
  if (scenario === 'qa') selectedType.value = 'blank'
  if (scenario !== 'custom') {
    selectedTemplateId.value = ''
    selectedTemplateVersion.value = null
    selectedPromptId.value = ''
    selectedSkillIds.value = []
  }
}

/**
 * 在项目创建表单末尾追加一个 Git 仓库草稿。
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
function addRepository(): void {
  repositories.push(createProjectRepositoryDraft(`repository-${++repositorySequence}`))
}

/**
 * 删除指定 Git 仓库草稿，并保留至少一行输入。
 * @param id 仓库草稿标识
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
function removeRepository(id: string): void {
  if (repositories.length <= 1) return
  const index = repositories.findIndex((repository) => repository.id === id)
  if (index >= 0) repositories.splice(index, 1)
}

/**
 * 获取仓库草稿在当前列表中的位置。
 * @param id 仓库草稿标识
 * @returns 从零开始的列表位置
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
function repositoryPosition(id: string): number {
  return repositories.findIndex((repository) => repository.id === id)
}

async function loadModels() {
  modelLoading.value = true
  modelError.value = ''
  try {
    const result = await listModelsRequest({ enabled: true })
    models.value = result.items
  } catch (error) {
    modelError.value = error instanceof Error ? error.message : '模型加载失败，请重试。'
  } finally {
    modelLoading.value = false
  }
}

async function loadRootStatus() {
  rootLoading.value = true
  try {
    rootStatus.value = await getPlatformRootStatusRequest()
  } catch (error) {
    rootStatus.value = { configured: false, usable: false, status: 'ROOT_UNAVAILABLE', message: error instanceof Error ? error.message : '平台根目录状态不可用' }
  } finally {
    rootLoading.value = false
  }
}

onMounted(() => { void Promise.all([loadModels(), loadRootStatus()]) })

watch(
  () => [form.name, form.description, form.source, repositories.map((repository) => `${repository.source}|${repository.branch}|${repository.purpose}`).join(','), form.textModelId, form.multimodalModelId, selectedScenario.value, selectedType.value, selectedTemplateId.value, selectedTemplateVersion.value, selectedPromptId.value, selectedSkillIds.value.join(',')],
  () => {
    if (!isSubmitting.value && errorMessage.value) idempotencyKey.value = ''
  },
)

async function submit() {
  if (!canSubmit.value) {
    errorMessage.value = '请填写项目名称、来源并选择文本生成模型和多模态模型。'
    return
  }
  isSubmitting.value = true
  errorMessage.value = ''

  if (!idempotencyKey.value) {
    idempotencyKey.value = typeof globalThis.crypto?.randomUUID === 'function'
      ? globalThis.crypto.randomUUID()
      : `project-provision-${Date.now()}`
  }

  try {
    const gitRepositories = selectedType.value === 'git' ? toProjectRepositoryInputs(repositories) : undefined
    const primaryRepository = gitRepositories?.[0]
    const provision = await store.provisionProject({
      name: form.name.trim(),
      description: form.description.trim() || '暂无项目描述',
      scenario: selectedScenario.value,
      type: selectedType.value,
      source: selectedType.value === 'git' ? primaryRepository?.source || '' : form.source.trim(),
      branch: selectedType.value === 'git' ? primaryRepository?.branch || 'main' : undefined,
      textModelId: form.textModelId,
      multimodalModelId: form.multimodalModelId,
      idempotencyKey: idempotencyKey.value || undefined,
      templateId: selectedScenario.value === 'custom' ? selectedTemplateId.value || undefined : undefined,
      templateVersion: selectedScenario.value === 'custom' && selectedTemplateId.value ? selectedTemplateVersion.value ?? undefined : undefined,
      promptId: selectedScenario.value === 'custom' && !selectedTemplateId.value ? selectedPromptId.value || undefined : undefined,
      skillIds: selectedScenario.value === 'custom' && !selectedTemplateId.value ? selectedSkillIds.value : undefined,
      repositories: gitRepositories,
    })
    if (provision.status !== 'READY' || !provision.sessionRoute) {
      throw new Error(provision.errorMessage || '项目初始化未完成，请重试。')
    }
    if (selectedType.value === 'git') {
      saveSourcePreparation(provision.workspaceId, provision.repositories?.length
        ? { repositories: provision.repositories }
        : { source: primaryRepository?.source || '', branch: primaryRepository?.branch || 'main' })
    }
    await router.push(provision.sessionRoute)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '项目创建失败，请重试。'
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <div class="project-create-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">PROJECTS / NEW SOURCE</p>
        <h1>新建项目</h1>
        <p>先选择工作场景，系统会自动创建首个工作区和会话。</p>
      </div>
      <RouterLink class="page-heading__back" to="/projects">返回项目列表</RouterLink>
    </section>

    <p v-if="rootLoading" class="field-hint" data-testid="root-loading">正在检查平台根目录…</p>
    <p v-else-if="rootStatus && !rootStatus.usable" class="form-error" role="alert" data-testid="root-error">
      {{ rootStatus.message }}。平台根目录不可用前不能创建项目，请先到平台设置中修复。
    </p>

    <form class="create-layout" @submit.prevent="submit">
      <section class="surface-panel" aria-labelledby="scenario-title">
        <div class="surface-panel__heading">
          <div>
            <p class="surface-panel__eyebrow">WORKING SCENARIO</p>
            <h2 id="scenario-title">工作场景</h2>
          </div>
        </div>
        <div class="scenario-grid">
          <button
            v-for="option in scenarioOptions"
            :key="option.scenario"
            class="scenario-card"
            :class="{ 'scenario-card--active': selectedScenario === option.scenario }"
            type="button"
            :data-scenario="option.scenario"
            @click="selectScenario(option.scenario)"
          >
            <span class="scenario-card__icon" aria-hidden="true">{{ option.icon }}</span>
            <strong>{{ option.label }}</strong>
            <span class="scenario-card__detail">{{ option.detail }}</span>
            <span v-if="selectedScenario === option.scenario" class="scenario-card__check" aria-hidden="true">✓</span>
          </button>
          <div v-for="option in upcomingScenarios" :key="option.label" class="scenario-card scenario-card--soon" aria-disabled="true">
            <span class="scenario-card__soon">即将上线</span>
            <span class="scenario-card__icon" aria-hidden="true">{{ option.icon }}</span>
            <strong>{{ option.label }}</strong>
            <span class="scenario-card__detail">{{ option.detail }}</span>
          </div>
        </div>
        <p class="scenario-note">不同场景只是「工具箱」不同：创建后都会进入同一个会话工作台。</p>
        <ProjectCapabilityPicker
          v-if="selectedScenario === 'custom'"
          :template-id="selectedTemplateId"
          :template-version="selectedTemplateVersion"
          :prompt-id="selectedPromptId"
          :skill-ids="selectedSkillIds"
          @update:template-id="selectedTemplateId = $event"
          @update:template-version="selectedTemplateVersion = $event"
          @update:prompt-id="selectedPromptId = $event"
          @update:skill-ids="selectedSkillIds = $event"
        />
        <div v-if="selectedScenario === 'delivery' || selectedScenario === 'custom'" class="source-section">
          <p class="surface-panel__eyebrow">CODE SOURCE</p>
          <div class="source-list">
            <button
              v-for="option in typeOptions"
              :key="option.type"
              class="source-card"
              :class="{ 'source-card--active': selectedType === option.type }"
              type="button"
              :data-type="option.type"
              @click="selectedType = option.type"
            >
              <span class="source-card__icon" aria-hidden="true">{{ option.icon }}</span>
              <span class="source-card__body">
                <strong>{{ option.label }}</strong>
                <span>{{ option.detail }}</span>
              </span>
              <span v-if="selectedType === option.type" class="source-card__check" aria-hidden="true">✓</span>
            </button>
          </div>
        </div>
        <p v-else class="field-hint scenario-hint">问答项目只需要参考资料；创建后会直接进入长期主会话。</p>
      </section>

      <section class="surface-panel" aria-labelledby="detail-title">
        <div class="surface-panel__heading">
          <div>
            <p class="surface-panel__eyebrow">PROJECT DETAILS</p>
            <h2 id="detail-title">项目资料</h2>
          </div>
        </div>
        <div class="form-fields">
          <label class="field">
            <span>项目名称</span>
            <ElInput data-testid="project-name-input" v-model="form.name" required placeholder="例如：订单服务重构" />
          </label>
          <label class="field field--full">
            <span>项目描述</span>
            <ElInput v-model="form.description" type="textarea" :rows="3" placeholder="描述这个项目的用途和边界" />
          </label>
          <label class="field">
            <span>文本生成模型 <em>必选</em></span>
            <ElSelect
              v-model="form.textModelId"
              data-testid="text-model-select"
              placeholder="请选择文本生成模型"
              :disabled="modelLoading || textModels.length === 0"
            >
              <ElOption v-for="model in textModels" :key="model.id" :value="model.id" :label="`${model.name}（${model.model}）`" />
            </ElSelect>
          </label>
          <label class="field">
            <span>多模态模型 <em>必选</em></span>
            <ElSelect
              v-model="form.multimodalModelId"
              data-testid="multimodal-model-select"
              placeholder="请选择多模态模型"
              :disabled="modelLoading || multimodalModels.length === 0"
            >
              <ElOption v-for="model in multimodalModels" :key="model.id" :value="model.id" :label="`${model.name}（${model.model}）`" />
            </ElSelect>
          </label>
          <p v-if="modelLoading" class="field-hint">正在加载平台可用模型…</p>
          <p v-else-if="modelError" class="form-error" role="alert">{{ modelError }} 可重试后继续，当前输入已保留。</p>
          <p v-else-if="textModels.length === 0 || multimodalModels.length === 0" class="field-hint">平台需要同时配置启用的文本生成模型和多模态模型。</p>
          <div v-if="(selectedScenario === 'delivery' || selectedScenario === 'custom') && selectedType === 'git'" class="field field--full">
            <div class="repository-heading">
              <span>Git 仓库列表 <em>至少一个</em></span>
              <span class="field-hint-inline">代码会分别准备到 `git/&lt;仓库名&gt;/`</span>
            </div>
            <div class="repository-list" data-testid="git-repository-list">
              <!-- @vue-ignore -->
              <div v-for="repo in repositoryRows" :key="repo.id" class="repository-row" :data-testid="`project-repository-row-${repo.id}`">
                <div class="repository-row__index" aria-hidden="true">{{ repositoryPosition(repo.id) + 1 }}</div>
                <div class="repository-row__fields">
                  <label class="field field--full">
                    <span>仓库地址</span>
                    <!-- @vue-ignore -->
                    <ElInput
                      v-model="repo.source"
                      :data-testid="repositoryPosition(repo.id) === 0 ? 'project-source-input' : 'project-repository-source'"
                      data-repository-field="source"
                      required
                      placeholder="https://git.example.com/group/repository.git"
                    />
                  </label>
                  <label class="field">
                    <span>分支</span>
                    <!-- @vue-ignore -->
                    <ElInput
                      v-model="repo.branch"
                      :data-testid="repositoryPosition(repo.id) === 0 ? 'project-branch-input' : 'project-repository-branch'"
                      data-repository-field="branch"
                      required
                      placeholder="例如：main"
                    />
                  </label>
                  <label class="field">
                    <span>用途 <small>可选</small></span>
                    <!-- @vue-ignore -->
                    <ElInput v-model="repo.purpose" data-testid="project-repository-purpose" data-repository-field="purpose" placeholder="例如：前端应用" />
                  </label>
                  <!-- @vue-ignore -->
                  <p class="repository-row__target" data-testid="repository-target">
                    本地目录：
                    <!-- @vue-ignore -->
                    <code v-text="`git/${deriveRepositoryDirectory(repo.source) || '未命名仓库'}/`"></code>
                  </p>
                </div>
                <!-- @vue-ignore -->
                <button
                  v-if="repositories.length > 1"
                  type="button"
                  class="repository-row__remove"
                  data-testid="remove-git-repository"
                  :aria-label="`删除第 ${repositoryPosition(repo.id) + 1} 个 Git 仓库`"
                  @click="removeRepository(repo.id)"
                >删除</button>
              </div>
            </div>
            <button type="button" class="repository-add" data-testid="add-git-repository" @click="addRepository">＋ 添加 Git 仓库</button>
            <p v-if="!hasValidGitRepositories" class="field-hint">请填写每个仓库的来源和分支；目录名会从仓库地址自动推导。</p>
          </div>
          <!-- @vue-ignore -->
          <label v-if="(selectedScenario === 'delivery' || selectedScenario === 'custom') && selectedType === 'folder'" class="field field--full">
            <span>项目目录名称</span>
            <!-- @vue-ignore -->
            <ElInput v-model="form.source" data-testid="project-source-input" required placeholder="例如：payment-exploration" />
          </label>
          <p v-if="(selectedScenario === 'delivery' || selectedScenario === 'custom') && selectedType === 'blank'" class="field-hint">系统会在平台根目录下创建项目工作区，并自动进入首个会话。</p>
        </div>
        <div class="form-actions">
          <RouterLink class="form-actions__cancel" to="/projects">取消</RouterLink>
          <ElButton data-testid="project-submit" class="form-actions__submit" type="primary" native-type="submit" :loading="isSubmitting" :disabled="isSubmitting || !canSubmit">
            {{ isSubmitting ? '正在初始化…' : '创建项目并进入会话' }}
          </ElButton>
        </div>
        <p v-if="errorMessage" class="form-error" role="alert">{{ errorMessage }} 当前输入已保留，请重试。</p>
      </section>
    </form>
  </div>
</template>

<style lang="scss" scoped>
.project-create-page {
  display: grid;
  gap: 1.25rem;
}

.page-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
}

.page-heading__eyebrow,
.surface-panel__eyebrow {
  margin: 0 0 0.6rem;
  color: var(--color-accent);
  font-size: 0.67rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.page-heading h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.55rem, 3.5vw, 2.1rem);
  letter-spacing: -0.07em;
}

.page-heading p:last-child {
  margin: 0.7rem 0 0;
  color: var(--color-text-secondary);
}

.page-heading__back,
.form-actions__cancel {
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  text-decoration: none;
}

.create-layout {
  display: grid;
  grid-template-columns: 1fr;
  gap: 1rem;
}

.surface-panel {
  min-width: 0;
  padding: clamp(0.85rem, 2vw, 1.1rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.surface-panel__heading {
  margin-bottom: 1rem;
}

.surface-panel h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1rem;
}

.type-grid {
  display: grid;
  gap: 0.65rem;
}

.form-fields {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.65rem 1rem;
}

.form-fields > .field--full,
.form-fields > .field-hint,
.form-fields > .form-error {
  grid-column: 1 / -1;
}

.scenario-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 0.65rem;
}

.scenario-card {
  position: relative;
  display: grid;
  justify-items: start;
  gap: 0.4rem;
  padding: 0.9rem;
  border: 1.5px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  cursor: pointer;
  text-align: left;
  transition: border-color 160ms ease, background 160ms ease, box-shadow 160ms ease;
}

.scenario-card:hover {
  border-color: var(--color-accent-line);
}

.scenario-card--active {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--color-accent) 14%, transparent);
}

.scenario-card__icon {
  display: grid;
  width: 2.1rem;
  height: 2.1rem;
  place-items: center;
  border-radius: var(--radius-sm);
  background: var(--color-accent-soft);
  font-size: 1.05rem;
}

.scenario-card--active .scenario-card__icon {
  background: var(--color-surface);
}

.scenario-card strong {
  color: var(--color-text-primary);
  font-size: 0.84rem;
}

.scenario-card__detail {
  color: var(--color-text-muted);
  font-size: 0.68rem;
  line-height: 1.55;
}

.scenario-card__check {
  position: absolute;
  top: 0.6rem;
  right: 0.6rem;
  display: grid;
  width: 1.15rem;
  height: 1.15rem;
  place-items: center;
  border-radius: 50%;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 0.62rem;
  font-weight: 900;
}

.scenario-card--soon {
  border-style: dashed;
  background: var(--color-surface-inset);
  cursor: default;
  opacity: 0.62;
}

.scenario-card--soon .scenario-card__icon {
  background: var(--color-fill);
}

.scenario-card__soon {
  position: absolute;
  top: 0.65rem;
  right: 0.6rem;
  padding: 0.15rem 0.5rem;
  border-radius: var(--radius-pill);
  background: var(--color-fill);
  color: var(--color-text-muted);
  font-size: 0.58rem;
  font-weight: 700;
}

.scenario-note {
  margin: 0.7rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.7rem;
  line-height: 1.6;
}

.source-section {
  margin-top: 1.1rem;
}

.source-list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0.55rem;
  margin-top: 0.6rem;
}

.source-card {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 0.7rem;
  padding: 0.7rem 0.8rem;
  border: 1.5px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  cursor: pointer;
  text-align: left;
  transition: border-color 160ms ease, background 160ms ease;
}

.source-card:hover {
  border-color: var(--color-accent-line);
}

.source-card--active {
  border-color: var(--color-accent);
  background: var(--color-accent-soft);
}

.source-card__icon {
  display: grid;
  width: 1.9rem;
  height: 1.9rem;
  place-items: center;
  border-radius: var(--radius-sm);
  background: var(--color-fill);
  font-size: 0.92rem;
}

.source-card--active .source-card__icon {
  background: var(--color-surface);
}

.source-card__body {
  display: grid;
  min-width: 0;
  gap: 0.15rem;
}

.source-card__body strong {
  color: var(--color-text-primary);
  font-size: 0.8rem;
}

.source-card__body span {
  color: var(--color-text-muted);
  font-size: 0.68rem;
}

.source-card__check {
  display: grid;
  width: 1.15rem;
  height: 1.15rem;
  place-items: center;
  border-radius: 50%;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 0.62rem;
  font-weight: 900;
}

.field {
  display: grid;
  gap: 0.4rem;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  font-weight: 700;
}

.field :deep(.el-input__wrapper),
.field :deep(.el-textarea__inner),
.field :deep(.el-select__wrapper) {
  background: var(--color-surface-inset);
}

.field :deep(.el-select__wrapper) {
  min-height: 2.35rem;
}

.field em {
  color: var(--color-danger);
  font-size: 0.68rem;
  font-style: normal;
}

.field small {
  color: var(--color-text-muted);
  font-size: 0.68rem;
  font-weight: 500;
}

.repository-heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 0.75rem;
}

.field-hint-inline {
  color: var(--color-text-muted);
  font-size: 0.7rem;
  font-weight: 500;
}

.repository-list {
  display: grid;
  gap: 0.65rem;
  margin-top: 0.5rem;
}

.repository-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: start;
  gap: 0.65rem;
  padding: 0.75rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.repository-row__index {
  display: grid;
  width: 1.6rem;
  height: 1.6rem;
  place-items: center;
  border-radius: 50%;
  background: var(--color-accent-soft);
  color: var(--color-accent-strong);
  font-size: 0.72rem;
  font-weight: 800;
}

.repository-row__fields {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.7fr);
  gap: 0.6rem 0.8rem;
  min-width: 0;
}

.repository-row__fields .field--full,
.repository-row__target {
  grid-column: 1 / -1;
}

.repository-row__target {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  font-weight: 500;
}

.repository-row__target code {
  color: var(--color-text-primary);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.repository-row__remove {
  padding: 0.35rem 0.5rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-danger);
  cursor: pointer;
  font-size: 0.72rem;
  font-weight: 700;
}

.repository-row__remove:hover {
  background: color-mix(in srgb, var(--color-danger) 10%, transparent);
}

.repository-add {
  margin-top: 0.6rem;
  padding: 0.45rem 0.65rem;
  border: 1px dashed var(--color-accent-line);
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-accent-strong);
  cursor: pointer;
  font-size: 0.74rem;
  font-weight: 700;
}

.field-hint {
  margin: 0;
  padding: 0.8rem;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  color: var(--color-text-muted);
  font-size: 0.78rem;
  line-height: 1.6;
}

.form-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 1rem;
  margin-top: 1.25rem;
}

.form-error { margin: 0.85rem 0 0; color: var(--color-danger); font-size: 0.74rem; line-height: 1.5; }

.form-actions__submit {
  min-height: 2.55rem;
  padding: 0 0.9rem;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-weight: 800;
}

.form-actions__submit:hover:not(:disabled) {
  background: var(--color-accent-strong);
  color: var(--color-on-accent);
}

.form-actions__submit:disabled {
  cursor: wait;
  opacity: 0.6;
}

@media (max-width: 56rem) {
  .scenario-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .source-list,
  .form-fields,
  .repository-row__fields {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 40rem) {
  .page-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .page-heading__back {
    align-self: flex-start;
  }

  .scenario-grid {
    grid-template-columns: 1fr;
  }
}
</style>
