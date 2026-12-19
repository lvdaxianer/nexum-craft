<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElInputNumber, ElOption, ElSelect, ElSwitch, type FormInstance, type FormRules } from 'element-plus'
import { MODEL_CAPABILITY_LABELS, MODEL_SERVICE_SOURCE_LABELS, MODEL_TYPE_LABELS, useMarketplaceStore, type ModelCapability, type ModelFormValues, type ModelServiceSource, type ModelType } from '../stores/marketplace.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  open: boolean
  mode: 'create' | 'edit'
  modelId: string | null
  submitting: boolean
  submitError: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; submit: [values: ModelFormValues] }>()
const store = useMarketplaceStore()
const formRef = ref<FormInstance>()
const validationMessage = ref('')
const modelForm = ref<ModelFormValues>(createEmptyForm())
const apiKeyInput = ref('')
const modelTypes: Array<{ value: ModelType; label: string }> = Object.entries(MODEL_TYPE_LABELS).map(([value, label]) => ({ value: value as ModelType, label }))
const modelServiceSources: Array<{ value: ModelServiceSource; label: string }> = Object.entries(MODEL_SERVICE_SOURCE_LABELS).map(([value, label]) => ({ value: value as ModelServiceSource, label }))
const modelCapabilities: Array<{ value: ModelCapability; label: string }> = Object.entries(MODEL_CAPABILITY_LABELS).map(([value, label]) => ({ value: value as ModelCapability, label }))
function getApiKeyPlaceholder(): string {
  if (props.mode !== 'edit') return t('mk.apiKeyRequired')
  const masked = props.modelId ? store.findModel(props.modelId)?.apiKeyMasked : ''
  return masked ? t('mk.apiKeyConfigured', { masked }) : t('mk.apiKeyRequired')
}
const rules: FormRules<ModelFormValues> = {
  name: [{ required: true, message: t('mk.nameRequired'), trigger: 'blur' }],
  provider: [{ required: true, message: t('mk.providerRequired'), trigger: 'change' }],
  accessUrl: [{ required: true, message: t('mk.accessUrlRequired'), trigger: 'blur' }],
  model: [{ required: true, message: t('mk.modelRequired'), trigger: 'blur' }],
  type: [{ required: true, message: t('mk.typeRequired'), trigger: 'change' }],
  contextWindow: [{ required: true, message: t('mk.contextRequired'), trigger: 'change' }],
  maxOutputTokens: [
    { required: true, message: t('mk.maxOutputRequired'), trigger: 'change' },
    {
      validator: (_rule, value, callback) => {
        if (typeof value !== 'number' || value < 1) callback(new Error(t('mk.maxOutputPositive')))
        else if (typeof modelForm.value.contextWindow === 'number' && value > modelForm.value.contextWindow) callback(new Error(t('mk.maxOutputExceeds')))
        else callback()
      },
      trigger: 'change',
    },
  ],
}

/**
 * 创建空白模型表单。
 *
 * @returns 空白模型表单
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function createEmptyForm(): ModelFormValues {
  return { name: '', provider: 'company-gateway', accessUrl: '', apiKey: '', model: '', type: 'text-generation', contextWindow: null, maxOutputTokens: null, capabilities: [], description: '', enabled: true }
}

/**
 * 将当前模型数据复制到表单。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function resetForm(): void {
  const current = props.modelId ? store.findModel(props.modelId) : undefined
  modelForm.value = current ? { ...current, apiKey: '', capabilities: [...current.capabilities] } : createEmptyForm()
  apiKeyInput.value = ''
  validationMessage.value = ''
}

/**
 * 检查统一表单校验后的业务必填兜底。
 *
 * @returns 是否满足提交条件
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function hasRequiredValues(): boolean {
  return Boolean(modelForm.value.name.trim() && modelForm.value.provider && modelForm.value.accessUrl.trim() && modelForm.value.model.trim() && modelForm.value.type && typeof modelForm.value.contextWindow === 'number' && modelForm.value.contextWindow > 0 && typeof modelForm.value.maxOutputTokens === 'number' && modelForm.value.maxOutputTokens > 0 && modelForm.value.maxOutputTokens <= modelForm.value.contextWindow)
}

/**
 * 提交模型表单。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
async function submit(): Promise<void> {
  validationMessage.value = ''
  if (!formRef.value) return
  try {
    const valid = await formRef.value.validate().catch(() => false)
    if (!valid || !hasRequiredValues()) {
      validationMessage.value = t('mk.formIncomplete')
      return
    }
    emit('submit', { ...modelForm.value, apiKey: apiKeyInput.value, capabilities: [...modelForm.value.capabilities] })
  } catch {
    validationMessage.value = t('mk.formIncomplete')
  }
}

/**
 * 在抽屉打开或切换编辑对象时同步表单。
 *
 * @param open - 抽屉是否打开
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function handleOpenChange(open: boolean): void {
  if (open) resetForm()
}

watch(() => [props.open, props.modelId, props.mode], () => handleOpenChange(props.open), { immediate: true })
</script>

<template>
  <ElDrawer
    :model-value="open"
    direction="rtl"
    :with-header="false"
    :close-on-click-modal="!submitting"
    :close-on-press-escape="!submitting"
    size="min(100%, 32rem)"
    data-testid="model-form-drawer"
    @close="emit('close')"
  >
    <div class="drawer-shell">
      <header class="drawer-header">
        <div>
          <p class="drawer-kicker">MODEL CONFIGURATION</p>
          <h2>{{ mode === 'create' ? t('mk.createModel') : t('mk.editModel') }}</h2>
          <p>{{ t('mk.formHint') }}</p>
        </div>
        <ElButton text :aria-label="t('mk.closeModelForm')" :disabled="submitting" @click="emit('close')">×</ElButton>
      </header>

      <ElForm ref="formRef" :model="modelForm" :rules="rules" :validate-on-rule-change="false" label-position="top" data-testid="model-form" @submit.prevent="submit">
        <ElFormItem :label="t('mk.modelNameLabel')" prop="name"><ElInput v-model="modelForm.name" autofocus :placeholder="t('mk.namePlaceholder')" /></ElFormItem>
        <ElFormItem :label="t('mk.modelId')" prop="model"><ElInput v-model="modelForm.model" :placeholder="t('mk.modelPlaceholder')" /></ElFormItem>
        <div class="form-grid">
          <ElFormItem :label="t('mk.modelTypeLabel')" prop="type"><ElSelect v-model="modelForm.type"><ElOption v-for="item in modelTypes" :key="item.value" :value="item.value" :label="item.label" /></ElSelect></ElFormItem>
          <ElFormItem :label="t('mk.contextLabel')" prop="contextWindow"><ElInputNumber v-model="modelForm.contextWindow" :min="1" :step="1024" controls-position="right" :placeholder="t('mk.contextPlaceholder')" /></ElFormItem>
          <ElFormItem :label="t('mk.maxOutputLabel')" prop="maxOutputTokens"><ElInputNumber v-model="modelForm.maxOutputTokens" :min="1" :max="modelForm.contextWindow ?? undefined" :step="1024" controls-position="right" :placeholder="t('mk.maxOutputPlaceholder')" /></ElFormItem>
        </div>
        <ElFormItem :label="t('mk.providerLabel')" prop="provider"><ElSelect v-model="modelForm.provider" :placeholder="t('mk.providerRequired')"><ElOption v-for="item in modelServiceSources" :key="item.value" :value="item.value" :label="item.label" /></ElSelect></ElFormItem>
        <ElFormItem :label="t('mk.accessUrlLabel')" prop="accessUrl"><ElInput v-model="modelForm.accessUrl" :placeholder="t('mk.accessUrlPlaceholder')" /></ElFormItem>
        <ElFormItem label="API Key"><ElInput v-model="apiKeyInput" type="password" show-password :placeholder="getApiKeyPlaceholder()" /></ElFormItem>
        <ElFormItem :label="t('mk.capabilitiesLabel')"><ElSelect v-model="modelForm.capabilities" multiple filterable collapse-tags :placeholder="t('mk.capabilitiesPlaceholder')"><ElOption v-for="capabilityOption in modelCapabilities" :key="capabilityOption.value" :value="capabilityOption.value" :label="capabilityOption.label" /></ElSelect></ElFormItem>
        <ElFormItem :label="t('mk.modelDescLabel')"><ElInput v-model="modelForm.description" type="textarea" :rows="3" :placeholder="t('mk.modelDescPlaceholder')" /></ElFormItem>
        <div class="form-options">
          <label><span>{{ t('mk.enabledSwitch') }}</span><ElSwitch v-model="modelForm.enabled" /></label>
        </div>
        <p v-if="submitError || validationMessage" class="form-error" role="alert">{{ submitError || validationMessage }}</p>
        <div class="drawer-actions">
          <ElButton :disabled="submitting" @click="emit('close')">{{ t('common.cancel') }}</ElButton>
          <ElButton type="primary" native-type="button" :loading="submitting" :disabled="submitting" @click="submit">{{ submitting ? t('mk.probeSaving') : t('mk.probeSave') }}</ElButton>
        </div>
      </ElForm>
    </div>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.drawer-shell { min-height: 100%; padding: 1.5rem; background: var(--color-surface); }
.drawer-header { display: flex; justify-content: space-between; gap: 1rem; margin-bottom: 1.4rem; }
.drawer-kicker { margin: 0 0 0.45rem; color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.drawer-header h2 { margin: 0; color: var(--color-text-primary); font-size: 1.35rem; }
.drawer-header p:last-child { margin: 0.5rem 0 0; color: var(--color-text-secondary); font-size: 0.74rem; line-height: 1.5; }
.drawer-header :deep(.el-button) { align-self: flex-start; padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.drawer-shell :deep(.el-form-item__label) { color: var(--color-text-secondary); font-size: 0.74rem; font-weight: 700; }
.drawer-shell :deep(.el-input__wrapper), .drawer-shell :deep(.el-textarea__inner), .drawer-shell :deep(.el-select__wrapper) { background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; }
.drawer-shell :deep(.el-input-number), .drawer-shell :deep(.el-select) { width: 100%; }
.form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; }
.form-options { display: grid; gap: 0.8rem; margin: 0.2rem 0 1rem; }
.form-options label { display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; color: var(--color-text-secondary); font-size: 0.76rem; }
.form-error { margin: 0 0 1rem; color: var(--color-danger); font-size: 0.74rem; line-height: 1.5; }
.drawer-actions { display: flex; justify-content: flex-end; gap: 0.6rem; padding-top: 1rem; border-top: 1px solid var(--color-border); }
.drawer-actions :deep(.el-button) { min-height: 2.35rem; border-radius: var(--radius-sm); font-weight: 800; }
.drawer-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
@media (max-width: 40rem) { .drawer-shell { padding: 1rem; } .form-grid { grid-template-columns: 1fr; gap: 0; } }
</style>
