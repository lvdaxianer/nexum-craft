<script setup lang="ts">
import { onMounted, shallowRef } from 'vue'
import { ElAlert, ElButton, ElForm, ElFormItem, ElOption, ElSelect, ElSkeleton } from 'element-plus'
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

const templates = shallowRef<ScenarioTemplateOption[]>([])
const prompts = shallowRef<PromptOption[]>([])
const skills = shallowRef<SkillOption[]>([])
const loading = shallowRef(false)
const error = shallowRef('')

/**
 * 加载新建项目可用的模板、Prompt 与 Skill 选项。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
async function loadOptions(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const [templateItems, promptItems, skillItems] = await Promise.all([listScenarioTemplateOptionsRequest(), listPromptOptionsRequest(), listSkillOptionsRequest()])
    templates.value = templateItems
    prompts.value = promptItems
    skills.value = skillItems
  } catch (reason) {
    error.value = reason instanceof Error ? reason.message : '能力选项加载失败，请重试。'
  } finally {
    loading.value = false
  }
}

/**
 * 选择模板并同步其默认 Prompt 与 Skill。
 *
 * @param templateId - 模板标识
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function selectTemplate(templateId: string): void {
  const template = templates.value.find((item) => item.id === templateId)
  emit('update:templateId', templateId)
  if (template) {
    emit('update:templateVersion', template.publishedVersion)
    emit('update:promptId', template.promptId)
    emit('update:skillIds', template.skills.map((skill) => skill.id))
  } else {
    emit('update:templateVersion', null)
    emit('update:promptId', '')
    emit('update:skillIds', [])
  }
}

/**
 * 更新 Prompt 选择。
 *
 * @param promptId - Prompt 标识
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function updatePrompt(promptId: string): void { emit('update:promptId', promptId) }

/**
 * 更新 Skill 选择。
 *
 * @param skillIds - Skill 标识列表
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
function updateSkills(skillIds: string[]): void { emit('update:skillIds', skillIds) }

onMounted(() => { void loadOptions() })
</script>

<template>
  <section class="capability-picker" data-testid="project-capability-picker" aria-labelledby="capability-picker-title">
    <div class="capability-picker__heading"><div><p class="surface-panel__eyebrow">PROMPT + SKILLS</p><h3 id="capability-picker-title">能力组合</h3></div><span v-if="loading" class="field-hint">加载中…</span></div>
    <ElAlert v-if="error" type="error" show-icon :closable="false"><template #default><span>{{ error }}</span><ElButton text type="danger" @click="loadOptions">重试</ElButton></template></ElAlert>
    <ElSkeleton v-if="loading && templates.length === 0" :rows="3" animated />
    <ElForm v-else label-position="top" class="capability-picker__fields">
      <ElFormItem label="场景模板"><ElSelect :model-value="templateId" data-testid="project-template-select" clearable placeholder="选择已有模板" @update:model-value="selectTemplate"><ElOption v-for="template in templates" :key="template.id" :value="template.id" :label="`${template.icon} ${template.name}`" /></ElSelect></ElFormItem>
      <div v-if="templateId" class="capability-picker__bound" data-testid="project-template-bound-summary">
        <strong>已绑定场景模板 v{{ templateVersion }}</strong>
        <span>创建项目时将使用该版本固定的 Prompt 与 Skill 组合。</span>
      </div>
      <template v-else>
        <ElFormItem label="Prompt"><ElSelect :model-value="promptId" data-testid="project-prompt-select" placeholder="选择已发布 Prompt" @update:model-value="updatePrompt"><ElOption v-for="prompt in prompts" :key="prompt.id" :value="prompt.id" :label="prompt.name" /></ElSelect></ElFormItem>
        <ElFormItem class="field--full" label="Skill（可选）"><ElSelect :model-value="skillIds" data-testid="project-skill-select" multiple collapse-tags placeholder="选择已发布 Skill" @update:model-value="updateSkills"><ElOption v-for="skill in skills" :key="skill.id" :value="skill.id" :label="`${skill.name} v${skill.version}`" /></ElSelect></ElFormItem>
      </template>
    </ElForm>
  </section>
</template>

<style lang="scss" scoped>
.capability-picker { display: grid; gap: .9rem; margin-top: 1rem; padding-top: 1rem; border-top: 1px solid var(--color-border); }
.capability-picker__heading { display: flex; align-items: start; justify-content: space-between; gap: .7rem; }
.surface-panel__eyebrow { margin: 0 0 .35rem; color: var(--color-accent); font-size: .64rem; font-weight: 800; letter-spacing: .12em; }
.capability-picker h3 { margin: 0; color: var(--color-text-primary); font-size: .95rem; }
.capability-picker__fields { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: .65rem 1rem; }
.field--full { grid-column: 1 / -1; }
.capability-picker :deep(.el-select) { width: 100%; }
.capability-picker :deep(.el-form-item__label) { color: var(--color-text-secondary); font-size: .74rem; font-weight: 700; }
.field-hint, .form-error { margin: 0; font-size: .72rem; }
.field-hint { color: var(--color-text-muted); }
.capability-picker__bound { display: grid; gap: .35rem; grid-column: 1 / -1; padding: .8rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-text-secondary); font-size: .74rem; }
.capability-picker__bound strong { color: var(--color-accent); }
@media (max-width: 40rem) { .capability-picker__fields { grid-template-columns: 1fr; } .field--full { grid-column: auto; } }
</style>
