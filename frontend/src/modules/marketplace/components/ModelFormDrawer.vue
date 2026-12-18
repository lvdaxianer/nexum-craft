<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElInputNumber, ElOption, ElSelect, ElSwitch, type FormInstance, type FormRules } from 'element-plus'
import { MODEL_CAPABILITY_LABELS, MODEL_SERVICE_SOURCE_LABELS, MODEL_TYPE_LABELS, useMarketplaceStore, type ModelCapability, type ModelFormValues, type ModelServiceSource, type ModelType } from '../stores/marketplace.store'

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
  if (props.mode !== 'edit') return '请输入 API Key'
  const masked = props.modelId ? store.findModel(props.modelId)?.apiKeyMasked : ''
  return masked ? `已配置 ${masked}，留空保持不变` : '请输入 API Key'
}
const rules: FormRules<ModelFormValues> = {
  name: [{ required: true, message: '请输入模型名称', trigger: 'blur' }],
  provider: [{ required: true, message: '请选择服务来源', trigger: 'change' }],
  accessUrl: [{ required: true, message: '请输入服务访问 URL', trigger: 'blur' }],
  model: [{ required: true, message: '请输入模型标识', trigger: 'blur' }],
  type: [{ required: true, message: '请选择模型类型', trigger: 'change' }],
  contextWindow: [{ required: true, message: '请输入上下文长度', trigger: 'change' }],
  maxOutputTokens: [
    { required: true, message: '请输入最大输出 token 数', trigger: 'change' },
    {
      validator: (_rule, value, callback) => {
        if (typeof value !== 'number' || value < 1) callback(new Error('最大输出 token 数必须大于 0'))
        else if (typeof modelForm.value.contextWindow === 'number' && value > modelForm.value.contextWindow) callback(new Error('最大输出 token 数不能超过上下文长度'))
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
      validationMessage.value = '请完善表单后再提交'
      return
    }
    emit('submit', { ...modelForm.value, apiKey: apiKeyInput.value, capabilities: [...modelForm.value.capabilities] })
  } catch {
    validationMessage.value = '请完善表单后再提交'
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
          <h2>{{ mode === 'create' ? '新建模型' : '编辑模型' }}</h2>
          <p>模型连接由平台服务端探测，API Key 只写入不回显。</p>
        </div>
        <ElButton text aria-label="关闭模型表单" :disabled="submitting" @click="emit('close')">×</ElButton>
      </header>

      <ElForm ref="formRef" :model="modelForm" :rules="rules" :validate-on-rule-change="false" label-position="top" data-testid="model-form" @submit.prevent="submit">
        <ElFormItem label="模型名称" prop="name"><ElInput v-model="modelForm.name" autofocus placeholder="例如：Nexum Code Pro" /></ElFormItem>
        <ElFormItem label="模型标识" prop="model"><ElInput v-model="modelForm.model" placeholder="例如：nexum-code-pro" /></ElFormItem>
        <div class="form-grid">
          <ElFormItem label="模型类型" prop="type"><ElSelect v-model="modelForm.type"><ElOption v-for="item in modelTypes" :key="item.value" :value="item.value" :label="item.label" /></ElSelect></ElFormItem>
          <ElFormItem label="上下文长度" prop="contextWindow"><ElInputNumber v-model="modelForm.contextWindow" :min="1" :step="1024" controls-position="right" placeholder="请输入上下文长度" /></ElFormItem>
          <ElFormItem label="最大输出 token 数" prop="maxOutputTokens"><ElInputNumber v-model="modelForm.maxOutputTokens" :min="1" :max="modelForm.contextWindow ?? undefined" :step="1024" controls-position="right" placeholder="请输入最大输出 token 数" /></ElFormItem>
        </div>
        <ElFormItem label="服务来源" prop="provider"><ElSelect v-model="modelForm.provider" placeholder="请选择服务来源"><ElOption v-for="item in modelServiceSources" :key="item.value" :value="item.value" :label="item.label" /></ElSelect></ElFormItem>
        <ElFormItem label="服务访问 URL" prop="accessUrl"><ElInput v-model="modelForm.accessUrl" placeholder="例如：https://gateway.example.com/v1" /></ElFormItem>
        <ElFormItem label="API Key"><ElInput v-model="apiKeyInput" type="password" show-password :placeholder="getApiKeyPlaceholder()" /></ElFormItem>
        <ElFormItem label="能力标签"><ElSelect v-model="modelForm.capabilities" multiple filterable collapse-tags placeholder="请选择能力标签"><ElOption v-for="capabilityOption in modelCapabilities" :key="capabilityOption.value" :value="capabilityOption.value" :label="capabilityOption.label" /></ElSelect></ElFormItem>
        <ElFormItem label="模型描述"><ElInput v-model="modelForm.description" type="textarea" :rows="3" placeholder="描述模型适用场景和能力边界" /></ElFormItem>
        <div class="form-options">
          <label><span>启用模型</span><ElSwitch v-model="modelForm.enabled" /></label>
        </div>
        <p v-if="submitError || validationMessage" class="form-error" role="alert">{{ submitError || validationMessage }}</p>
        <div class="drawer-actions">
          <ElButton :disabled="submitting" @click="emit('close')">取消</ElButton>
          <ElButton type="primary" native-type="button" :loading="submitting" :disabled="submitting" @click="submit">{{ submitting ? '探测并保存中…' : '探测并保存' }}</ElButton>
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
