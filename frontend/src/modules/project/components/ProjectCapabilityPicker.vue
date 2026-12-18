<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
import { ElAlert, ElButton, ElForm, ElFormItem, ElOption, ElSelect, ElSkeleton } from 'element-plus'
import { ApiError } from '@/api'
import { listPromptOptionsRequest, listScenarioTemplateOptionsRequest, listSkillOptionsRequest, type PromptOption, type ScenarioTemplateOption, type SkillOption } from '../template-api'

const props = defineProps<{
  templateId: string
  templateVersion: number | null
  promptId: string
  skillIds: string[]
}>()
const emit = defineEmits<{
  'update:templateId': [value: string]
  'update:templateVersion': [value: number | null]
  'update:promptId': [value: string]
  'update:skillIds': [value: string[]]
}>()

type CapabilityMode = 'template' | 'custom'

const mode = shallowRef<CapabilityMode>('template')
const templates = shallowRef<ScenarioTemplateOption[]>([])
const prompts = shallowRef<PromptOption[]>([])
const skills = shallowRef<SkillOption[]>([])
const loading = shallowRef(false)
const error = shallowRef('')
let optionsRequestSequence = 0

const selectedTemplate = computed(() => templates.value.find((item) => item.id === props.templateId) ?? null)

/**
 * 将能力选项请求错误转换为项目创建页可恢复的提示。
 * @param reason 请求失败原因
 * @returns 面向用户的错误提示
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
function capabilityOptionsErrorMessage(reason: unknown): string {
  if (reason instanceof ApiError && reason.status === 403) return '能力选项暂时不可用，请重试；如果持续失败，请联系管理员检查项目权限。'
  return reason instanceof Error ? reason.message : '能力选项加载失败，请重试。'
}

/**
 * 加载项目创建页可读取的能力选项，并忽略过期请求结果。
 * @returns 加载完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
async function loadOptions(): Promise<void> {
  if (loading.value) return
  const requestSequence = ++optionsRequestSequence
  loading.value = true
  try {
    const [templateItems, promptItems, skillItems] = await Promise.all([listScenarioTemplateOptionsRequest(), listPromptOptionsRequest(), listSkillOptionsRequest()])
    if (requestSequence !== optionsRequestSequence) return
    error.value = ''
    templates.value = templateItems
    prompts.value = promptItems
    skills.value = skillItems
  } catch (reason) {
    if (requestSequence !== optionsRequestSequence) return
    error.value = capabilityOptionsErrorMessage(reason)
  } finally {
    if (requestSequence === optionsRequestSequence) loading.value = false
  }
}

function switchMode(nextMode: CapabilityMode): void {
  if (mode.value === nextMode) return
  mode.value = nextMode
  if (nextMode === 'template') {
    emit('update:promptId', '')
    emit('update:skillIds', [])
  } else {
    emit('update:templateId', '')
    emit('update:templateVersion', null)
  }
}

function selectTemplate(templateId: string): void {
  const template = templates.value.find((item) => item.id === templateId)
  emit('update:templateId', templateId)
  emit('update:templateVersion', template ? template.publishedVersion : null)
}

watch(() => props.templateId, (value) => {
  if (value) mode.value = 'template'
})

onMounted(() => { void loadOptions() })
</script>

<template>
  <section class="capability-picker" data-testid="project-capability-picker" aria-labelledby="capability-picker-title">
    <div class="capability-picker__heading">
      <div>
        <p class="surface-panel__eyebrow">PROMPT + SKILLS</p>
        <h3 id="capability-picker-title">能力组合（二选一）</h3>
      </div>
      <span v-if="loading" class="field-hint" data-testid="capability-options-loading" role="status" aria-live="polite">能力选项加载中…</span>
    </div>
    <p class="capability-picker__note">使用场景模板与手动组合 Prompt、Skill 互斥，创建时会将所选能力克隆为项目快照。</p>

    <ElAlert v-if="error" data-testid="capability-options-error" type="error" show-icon :closable="false"><template #default><span>{{ error }}</span><ElButton data-testid="capability-options-retry" text type="danger" :loading="loading" :disabled="loading" @click="loadOptions">重试</ElButton></template></ElAlert>
    <ElSkeleton v-if="loading && templates.length === 0" :rows="3" animated />
    <template v-else>
      <div class="capability-picker__modes" role="radiogroup" aria-label="选择能力组合方式">
        <button
          type="button"
          role="radio"
          class="mode-card"
          :class="{ 'mode-card--active': mode === 'template' }"
          :aria-checked="mode === 'template'"
          data-testid="capability-mode-template"
          @click="switchMode('template')"
        >
          <span class="mode-card__icon" aria-hidden="true">📦</span>
          <span class="mode-card__body"><strong>使用场景模板</strong><span>直接复用广场已发布的 Prompt + Skill 组合</span></span>
          <span v-if="mode === 'template'" class="mode-card__check" aria-hidden="true">✓</span>
        </button>
        <button
          type="button"
          role="radio"
          class="mode-card"
          :class="{ 'mode-card--active': mode === 'custom' }"
          :aria-checked="mode === 'custom'"
          data-testid="capability-mode-custom"
          @click="switchMode('custom')"
        >
          <span class="mode-card__icon" aria-hidden="true">🛠️</span>
          <span class="mode-card__body"><strong>自定义组合</strong><span>不使用模板，手动挑选 1 个 Prompt 与多个 Skill</span></span>
          <span v-if="mode === 'custom'" class="mode-card__check" aria-hidden="true">✓</span>
        </button>
      </div>

      <ElForm label-position="top" class="capability-picker__fields">
        <template v-if="mode === 'template'">
          <ElFormItem label="场景模板" class="field--full">
            <ElSelect :model-value="templateId" data-testid="project-template-select" clearable placeholder="选择已发布的场景模板" @update:model-value="selectTemplate">
              <ElOption v-for="template in templates" :key="template.id" :value="template.id" :disabled="!template.available" :label="`${template.icon} ${template.name}（v${template.publishedVersion}）`" />
            </ElSelect>
          </ElFormItem>
          <div v-if="selectedTemplate" class="capability-picker__bound" data-testid="project-template-bound-summary">
            <div class="bound-heading"><strong>已绑定场景模板 v{{ templateVersion }}</strong><span class="bound-lock">🔒 快照锁定</span></div>
            <p>创建项目时将克隆以下能力组合，后续模板更新不影响本项目：</p>
            <div class="bound-chips">
              <span class="bound-chip">Prompt：{{ selectedTemplate.promptSnapshot.slice(0, 24) || '已绑定' }}{{ selectedTemplate.promptSnapshot.length > 24 ? '…' : '' }}</span>
              <span v-for="skill in selectedTemplate.skills" :key="skill.id" class="bound-chip">Skill：{{ skill.name }} v{{ skill.version }}</span>
              <span v-if="selectedTemplate.skills.length === 0" class="bound-chip">未绑定 Skill</span>
            </div>
          </div>
          <p v-else-if="templates.length === 0" class="field-hint field--full">暂无已发布的场景模板，可切换到「自定义组合」手动挑选能力。</p>
        </template>

        <template v-else>
          <ElFormItem label="Prompt（必选 1 个）" class="field--full">
            <ElSelect :model-value="promptId" data-testid="project-prompt-select" filterable placeholder="选择已发布 Prompt" @update:model-value="emit('update:promptId', $event)">
              <ElOption v-for="prompt in prompts" :key="prompt.id" :value="prompt.id" :label="`${prompt.name}（v${prompt.version}）`" />
            </ElSelect>
          </ElFormItem>
          <ElFormItem label="Skill（可选 0~N 个）" class="field--full">
            <ElSelect :model-value="skillIds" data-testid="project-skill-select" multiple collapse-tags :max-collapse-tags="4" filterable placeholder="选择已发布 Skill" @update:model-value="emit('update:skillIds', $event)">
              <ElOption v-for="skill in skills" :key="skill.id" :value="skill.id" :label="`${skill.name} v${skill.version}`" />
            </ElSelect>
          </ElFormItem>
        </template>
      </ElForm>
    </template>
  </section>
</template>

<style lang="scss" scoped>
.capability-picker { display: grid; gap: .8rem; margin-top: 1rem; padding-top: 1rem; border-top: 1px solid var(--color-border); }
.capability-picker__heading { display: flex; align-items: start; justify-content: space-between; gap: .7rem; }
.surface-panel__eyebrow { margin: 0 0 .35rem; color: var(--color-accent); font-size: .64rem; font-weight: 800; letter-spacing: .12em; }
.capability-picker h3 { margin: 0; color: var(--color-text-primary); font-size: .95rem; }
.capability-picker__note { margin: 0; color: var(--color-text-muted); font-size: .72rem; line-height: 1.5; }
.capability-picker__modes { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: .6rem; }
.mode-card { position: relative; display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: .6rem; padding: .65rem .75rem; border: 1.5px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); color: var(--color-text-secondary); text-align: left; cursor: pointer; transition: border-color 160ms ease, background 160ms ease; }
.mode-card:hover { border-color: var(--color-accent-line); }
.mode-card--active { border-color: var(--color-accent); background: var(--color-accent-soft); }
.mode-card__icon { display: grid; width: 1.85rem; height: 1.85rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-surface-inset); font-size: .95rem; }
.mode-card--active .mode-card__icon { background: var(--color-surface); }
.mode-card__body { display: grid; min-width: 0; gap: .12rem; }
.mode-card__body strong { color: var(--color-text-primary); font-size: .78rem; }
.mode-card__body span { color: var(--color-text-muted); font-size: .66rem; line-height: 1.4; }
.mode-card__check { display: grid; width: 1.05rem; height: 1.05rem; place-items: center; border-radius: 50%; background: var(--color-accent); color: var(--color-on-accent); font-size: .6rem; font-weight: 900; }
.capability-picker__fields { display: grid; grid-template-columns: 1fr; gap: .65rem; }
.field--full { grid-column: 1 / -1; }
.capability-picker :deep(.el-select) { width: 100%; }
.capability-picker :deep(.el-form-item__label) { color: var(--color-text-secondary); font-size: .74rem; font-weight: 700; }
.field-hint { margin: 0; color: var(--color-text-muted); font-size: .72rem; }
.capability-picker__bound { display: grid; gap: .4rem; padding: .8rem .9rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-text-secondary); font-size: .72rem; line-height: 1.5; }
.bound-heading { display: flex; align-items: center; justify-content: space-between; gap: .5rem; }
.bound-heading strong { color: var(--color-accent); }
.bound-lock { color: var(--color-text-muted); font-size: .66rem; }
.capability-picker__bound p { margin: 0; }
.bound-chips { display: flex; flex-wrap: wrap; gap: .35rem; }
.bound-chip { padding: .2rem .5rem; border-radius: var(--radius-pill); background: var(--color-surface); color: var(--color-text-secondary); font-size: .66rem; }
@media (max-width: 48rem) { .capability-picker__modes { grid-template-columns: 1fr; } }
</style>
