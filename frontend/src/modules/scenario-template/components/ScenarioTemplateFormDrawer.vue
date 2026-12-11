<script setup lang="ts">
import { reactive, useTemplateRef, watch } from 'vue'
import { ElAlert, ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElOption, ElSelect, ElSkeleton, type FormInstance, type FormRules } from 'element-plus'
import IconPicker from '@/components/form/IconPicker.vue'
import { useScenarioTemplateStore } from '../stores/scenario-template.store'
import type { ScenarioTemplateFormInput } from '../scenario-template.types'

const props = defineProps<{
  open: boolean
  mode: 'create' | 'edit'
  templateId: string | null
  submitting: boolean
  error: string
}>()
const emit = defineEmits<{
  close: []
  submit: [input: ScenarioTemplateFormInput]
}>()
const store = useScenarioTemplateStore()
const formRef = useTemplateRef<FormInstance>('elForm')
const form = reactive<ScenarioTemplateFormInput>({ name: '', icon: '✦', description: '', promptId: '', skillIds: [] })
const formRules: FormRules<ScenarioTemplateFormInput> = {
  name: [{ required: true, whitespace: true, message: '请输入场景模板名称', trigger: 'blur' }],
  promptId: [{ required: true, message: '请选择 Prompt', trigger: 'change' }],
}
function resetForm(): void {
  const template = props.templateId ? store.findTemplate(props.templateId) : undefined
  form.name = template?.name ?? ''
  form.icon = template?.icon ?? '✦'
  form.description = template?.description ?? ''
  form.promptId = template?.promptId ?? ''
  form.skillIds = template?.skills.map((skill) => skill.id) ?? []
  void formRef.value?.clearValidate()
}

async function submit(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || !form.name.trim() || !form.promptId) return
  emit('submit', { ...form, name: form.name.trim(), skillIds: [...form.skillIds] })
}

function close(): void {
  if (!props.submitting) emit('close')
}

watch(() => [props.open, props.mode, props.templateId], ([open]) => {
  if (open) resetForm()
}, { immediate: true })
</script>

<template>
  <ElDrawer
    :model-value="open"
    size="min(100%, 35rem)"
    :close-on-press-escape="!submitting"
    :close-on-click-modal="!submitting"
    :show-close="false"
    class="scenario-template-drawer"
    data-testid="scenario-template-form-drawer"
    @close="close"
  >
    <template #header>
      <div class="scenario-template-drawer__heading">
        <div>
          <span class="scenario-template-drawer__kicker">SCENARIO TEMPLATE / {{ mode === 'create' ? 'NEW' : 'EDIT' }}</span>
          <h3>{{ mode === 'create' ? '新建场景模板' : '编辑场景模板' }}</h3>
          <p>组合已审核的 Prompt 与 Skill，保存草稿后可提交审核与发布。</p>
        </div>
        <ElButton text aria-label="关闭场景模板编辑" :disabled="submitting" @click="close">×</ElButton>
      </div>
    </template>

    <ElSkeleton v-if="store.state.optionsLoading && store.state.promptOptions.length === 0" :rows="6" animated />
    <ElAlert v-if="store.state.optionsError" type="error" show-icon :closable="false" role="alert">
      {{ store.state.optionsError }}
      <ElButton text type="danger" @click="store.loadFormOptions">重试</ElButton>
    </ElAlert>
    <ElForm v-else ref="elForm" class="scenario-template-form" :model="form" :rules="formRules" label-position="top" @submit.prevent="submit">
      <div class="scenario-template-form__fields">
        <ElFormItem label="模板名称" prop="name">
          <ElInput v-model="form.name" data-testid="scenario-template-name-input" maxlength="128" show-word-limit :disabled="submitting" placeholder="例如：代码交付助手" />
        </ElFormItem>
        <ElFormItem label="场景图标" prop="icon">
          <IconPicker v-model="form.icon" :disabled="submitting" />
        </ElFormItem>
        <ElFormItem label="描述" prop="description">
          <ElInput v-model="form.description" data-testid="scenario-template-description-input" maxlength="500" show-word-limit type="textarea" :rows="3" :disabled="submitting" placeholder="说明该场景模板适用的项目类型与产出目标" />
        </ElFormItem>
        <ElFormItem label="Prompt（必选 1 个）" prop="promptId">
          <ElSelect v-model="form.promptId" data-testid="scenario-template-prompt-select" filterable :disabled="submitting" placeholder="选择已审核的 Prompt">
            <ElOption v-for="prompt in store.state.promptOptions" :key="prompt.id" :label="prompt.name" :value="prompt.id" />
          </ElSelect>
          <p class="field-hint">仅展示已审核可用的 Prompt；创建项目时会锁定当时的版本快照。</p>
        </ElFormItem>
        <ElFormItem label="Skill（可选多个）" prop="skillIds">
          <ElSelect v-model="form.skillIds" data-testid="scenario-template-skill-select" collapse-tags :max-collapse-tags="3" filterable multiple :disabled="submitting" placeholder="选择已审核的 Skill">
            <ElOption v-for="skill in store.state.skillOptions" :key="skill.id" :label="`${skill.name} v${skill.version}`" :value="skill.id" />
          </ElSelect>
          <p class="field-hint">选中的 Skill 会在项目会话创建时下发到工作区供模型调用。</p>
        </ElFormItem>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      </div>
      <div class="scenario-template-form__actions">
        <ElButton :disabled="submitting" @click="close">取消</ElButton>
        <ElButton type="primary" native-type="button" data-testid="scenario-template-submit-button" :loading="submitting" :disabled="submitting" @click="submit">
          {{ submitting ? '保存中…' : '保存草稿' }}
        </ElButton>
      </div>
    </ElForm>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.scenario-template-drawer :deep(.el-drawer__header) { margin: 0; padding: 1.1rem 1.25rem .95rem; border-bottom: 1px solid var(--color-border); color: inherit; }
.scenario-template-drawer :deep(.el-drawer__body) { display: flex; flex-direction: column; padding: 1.1rem 1.25rem 1.25rem; }
.scenario-template-drawer__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; width: 100%; }
.scenario-template-drawer__heading h3 { margin: .35rem 0 .3rem; color: var(--color-text-primary); font-size: 1.12rem; }
.scenario-template-drawer__heading p { margin: 0; color: var(--color-text-secondary); font-size: .74rem; line-height: 1.5; }
.scenario-template-drawer__heading :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.35rem; line-height: 1; }
.scenario-template-drawer__kicker { color: var(--color-accent); font-size: .63rem; font-weight: 800; letter-spacing: .11em; }
.scenario-template-form { display: flex; min-height: 0; flex: 1; flex-direction: column; }
.scenario-template-form__fields { display: grid; gap: .15rem; }
.scenario-template-form__fields :deep(.el-select) { width: 100%; }
.scenario-template-form__fields :deep(.el-form-item__label) { color: var(--color-text-secondary); font-weight: 700; }
.field-hint { width: 100%; margin: .35rem 0 0; color: var(--color-text-muted); font-size: .68rem; line-height: 1.5; }
.scenario-template-form__actions { display: flex; justify-content: flex-end; gap: .5rem; margin-top: auto; padding-top: 1rem; border-top: 1px solid var(--color-border); }
.form-error { margin: 0 0 .8rem; padding: .55rem .7rem; border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: .72rem; }
.scenario-template-form__actions :deep(.el-button) { min-width: 6rem; }
</style>
