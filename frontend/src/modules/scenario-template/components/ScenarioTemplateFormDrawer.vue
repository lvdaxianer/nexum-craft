<script setup lang="ts">
import { reactive, useTemplateRef, watch } from 'vue'
import { ElAlert, ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElOption, ElSelect, ElSkeleton, type FormInstance, type FormRules } from 'element-plus'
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
  name: [{ required: true, message: '请输入场景模板名称', trigger: 'blur' }],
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
  if (!valid) return
  emit('submit', { ...form, skillIds: [...form.skillIds] })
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
    :title="mode === 'create' ? '新建场景模板' : '编辑场景模板'"
    size="min(100%, 34rem)"
    :close-on-press-escape="!submitting"
    :close-on-click-modal="!submitting"
    :show-close="!submitting"
    data-testid="scenario-template-form-drawer"
    @close="close"
  >
    <ElSkeleton v-if="store.state.optionsLoading && store.state.promptOptions.length === 0" :rows="6" animated />
    <ElAlert v-if="store.state.optionsError" type="error" show-icon :closable="false" role="alert">
      {{ store.state.optionsError }}
      <ElButton text type="danger" @click="store.loadFormOptions">重试</ElButton>
    </ElAlert>
    <ElForm v-else ref="elForm" :model="form" :rules="formRules" label-position="top" @submit.prevent="submit">
      <ElFormItem label="模板名称" prop="name">
        <ElInput v-model="form.name" data-testid="scenario-template-name-input" maxlength="128" show-word-limit placeholder="例如：代码交付助手" />
      </ElFormItem>
      <ElFormItem label="图标" prop="icon">
        <ElInput v-model="form.icon" data-testid="scenario-template-icon-input" maxlength="32" placeholder="输入一个简短图标" />
      </ElFormItem>
      <ElFormItem label="描述" prop="description">
        <ElInput v-model="form.description" data-testid="scenario-template-description-input" maxlength="500" show-word-limit type="textarea" :rows="3" placeholder="说明该场景模板适用的项目类型" />
      </ElFormItem>
      <ElFormItem label="Prompt" prop="promptId">
        <ElSelect v-model="form.promptId" data-testid="scenario-template-prompt-select" filterable placeholder="选择已审核的 Prompt">
          <ElOption v-for="prompt in store.state.promptOptions" :key="prompt.id" :label="prompt.name" :value="prompt.id" />
        </ElSelect>
      </ElFormItem>
      <ElFormItem label="Skill（可选）" prop="skillIds">
        <ElSelect v-model="form.skillIds" data-testid="scenario-template-skill-select" collapse-tags filterable multiple placeholder="选择已审核的 Skill">
          <ElOption v-for="skill in store.state.skillOptions" :key="skill.id" :label="`${skill.name} v${skill.version}`" :value="skill.id" />
        </ElSelect>
      </ElFormItem>
      <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      <div class="scenario-template-form__actions">
        <ElButton :disabled="submitting" @click="close">取消</ElButton>
        <ElButton type="primary" native-type="submit" data-testid="scenario-template-submit-button" :loading="submitting" :disabled="submitting">保存草稿</ElButton>
      </div>
    </ElForm>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.scenario-template-form__actions { display: flex; justify-content: flex-end; gap: .5rem; margin-top: 1.2rem; }
.form-error { margin: .8rem 0 0; color: var(--color-danger); font-size: .78rem; }
.scenario-template-form__actions :deep(.el-button) { min-width: 6rem; }
</style>
