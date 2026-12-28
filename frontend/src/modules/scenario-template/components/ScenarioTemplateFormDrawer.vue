<script setup lang="ts">
import { reactive, useTemplateRef, watch } from 'vue'
import { ElAlert, ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElOption, ElSelect, ElSkeleton, type FormInstance, type FormRules } from 'element-plus'
import IconPicker from '@/components/form/IconPicker.vue'
import { useScenarioTemplateStore } from '../stores/scenario-template.store'
import type { ScenarioTemplateFormInput } from '../scenario-template.types'
import { useI18n } from '@/i18n'

const { t } = useI18n()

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
  name: [{ required: true, whitespace: true, message: t('sc.nameRequired'), trigger: 'blur' }],
  promptId: [{ required: true, message: t('sc.promptRequired'), trigger: 'change' }],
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

async function ensureDetail(): Promise<void> {
  if (props.mode !== 'edit' || !props.templateId) return
  const template = store.findTemplate(props.templateId)
  if (template?.promptSnapshot) return
  if (await store.loadTemplateDetail(props.templateId)) resetForm()
}

function close(): void {
  if (!props.submitting) emit('close')
}

watch(() => [props.open, props.mode, props.templateId], ([open]) => {
  if (open) {
    resetForm()
    void ensureDetail()
  }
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
          <h3>{{ mode === 'create' ? t('sc.createTitle') : t('sc.editTitle') }}</h3>
          <p>{{ t('sc.formDesc') }}</p>
        </div>
        <ElButton text :aria-label="t('sc.closeEdit')" :disabled="submitting" @click="close">×</ElButton>
      </div>
    </template>

    <ElSkeleton v-if="store.state.optionsLoading && store.state.promptOptions.length === 0" :rows="6" animated />
    <ElAlert v-if="templateId && store.state.detailError[templateId]" type="error" show-icon :closable="false" role="alert">
      {{ store.state.detailError[templateId] }}
      <ElButton text type="danger" @click="ensureDetail">{{ t('common.retry') }}</ElButton>
    </ElAlert>
    <ElAlert v-if="store.state.optionsError" type="error" show-icon :closable="false" role="alert">
      {{ store.state.optionsError }}
      <ElButton text type="danger" @click="store.loadFormOptions">{{ t('common.retry') }}</ElButton>
    </ElAlert>
    <ElForm v-else ref="elForm" class="scenario-template-form" :model="form" :rules="formRules" label-position="top" @submit.prevent="submit">
      <div class="scenario-template-form__fields">
        <ElFormItem :label="t('sc.nameLabel')" prop="name">
          <ElInput v-model="form.name" data-testid="scenario-template-name-input" maxlength="128" show-word-limit :disabled="submitting" :placeholder="t('sc.namePlaceholder')" />
        </ElFormItem>
        <ElFormItem :label="t('sc.iconLabel')" prop="icon">
          <IconPicker v-model="form.icon" :disabled="submitting" />
        </ElFormItem>
        <ElFormItem :label="t('org.description')" prop="description">
          <ElInput v-model="form.description" data-testid="scenario-template-description-input" maxlength="500" show-word-limit type="textarea" :rows="3" :disabled="submitting" :placeholder="t('sc.descPlaceholder')" />
        </ElFormItem>
        <ElFormItem :label="t('pj.promptLabel')" prop="promptId">
          <ElSelect v-model="form.promptId" data-testid="scenario-template-prompt-select" filterable :disabled="submitting" :placeholder="t('sc.promptPlaceholder')">
            <ElOption v-for="prompt in store.state.promptOptions" :key="prompt.id" :label="prompt.name" :value="prompt.id" />
          </ElSelect>
          <p class="field-hint">{{ t('sc.promptHint') }}</p>
        </ElFormItem>
        <ElFormItem :label="t('sc.skillLabel')" prop="skillIds">
          <ElSelect v-model="form.skillIds" data-testid="scenario-template-skill-select" collapse-tags :max-collapse-tags="3" filterable multiple :disabled="submitting" :placeholder="t('sc.skillPlaceholder')">
            <ElOption v-for="skill in store.state.skillOptions" :key="skill.id" :label="`${skill.name} v${skill.version}`" :value="skill.id" />
          </ElSelect>
          <p class="field-hint">{{ t('sc.skillHint') }}</p>
        </ElFormItem>
        <p v-if="error" class="form-error" role="alert">{{ error }}</p>
      </div>
      <div class="scenario-template-form__actions">
        <ElButton :disabled="submitting" @click="close">{{ t('common.cancel') }}</ElButton>
        <ElButton type="primary" native-type="button" data-testid="scenario-template-submit-button" :loading="submitting" :disabled="submitting" @click="submit">
          {{ submitting ? t('common.saving') : t('sc.saveDraft') }}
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
