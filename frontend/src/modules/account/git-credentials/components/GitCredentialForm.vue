<script setup lang="ts">
import { computed, reactive, shallowRef, watch } from 'vue'
import { ElButton, ElForm, ElFormItem, ElInput, ElRadioButton, ElRadioGroup, ElSwitch, type FormInstance, type FormRules } from 'element-plus'
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import { useI18n } from '@/i18n'
import { useGitCredentialsStore } from '../stores/git-credentials.store'
import type { GitCredentialInput } from '../api'

interface Props {
  open: boolean
  mode: 'create' | 'edit'
  credentialId: string | null
  submitting: boolean
  submitError: string
  submitErrorField?: 'matchPrefix' | 'username' | 'secret' | 'passphrase' | null
  copying: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; copy: []; clearError: []; submit: [values: GitCredentialInput] }>()
const { t } = useI18n()
const store = useGitCredentialsStore()
const formRef = shallowRef<FormInstance>()
const secretError = shallowRef('')

const form = reactive<GitCredentialInput>({
  matchPrefix: '',
  type: 'HTTPS',
  username: '',
  secret: '',
  passphrase: '',
  enabled: true,
})

const current = computed(() => store.findById(props.credentialId))
const configured = computed(() => Boolean(current.value?.secretConfigured))
const passphraseConfigured = computed(() => Boolean(current.value?.passphraseConfigured))
const secretLabel = computed(() => form.type === 'SSH' ? t('git.secretSsh') : t('git.secretHttps'))
const secretPlaceholder = computed(() => props.mode === 'edit' && configured.value
  ? t('git.secretKeepPlaceholder')
  : form.type === 'SSH' ? t('git.secretSshPlaceholder') : t('git.secretHttpsPlaceholder'))

const rules = computed<FormRules<GitCredentialInput>>(() => ({
  matchPrefix: [{ required: true, message: t('git.prefixRequired'), trigger: 'blur' }],
  username: [{ required: true, message: t('git.usernameRequired'), trigger: 'blur' }],
  secret: [{
    validator: (_rule, value, callback) => {
      if (props.mode === 'create' && !String(value ?? '').trim()) {
        callback(new Error(t('git.secretRequired')))
        return
      }
      if (form.type === 'SSH' && String(value ?? '').trim()
          && !String(value).includes('PRIVATE KEY-----')) {
        callback(new Error(t('git.sshKeyInvalid')))
        return
      }
      callback()
    },
    trigger: 'blur',
  }],
}))

function resetForm() {
  const item = current.value
  Object.assign(form, item
    ? { matchPrefix: item.matchPrefix, type: item.type, username: item.username, secret: '', passphrase: '', enabled: item.enabled }
    : { matchPrefix: '', type: 'HTTPS', username: '', secret: '', passphrase: '', enabled: true })
  secretError.value = ''
  formRef.value?.clearValidate()
}

function handleTypeChange(): void {
  form.secret = ''
  form.passphrase = ''
  secretError.value = ''
  formRef.value?.clearValidate(['secret', 'passphrase'])
}

function validateSecret(): boolean {
  const secret = form.secret.trim()
  if (props.mode === 'create' && !secret) {
    secretError.value = t('git.secretRequired')
    return false
  }
  if (form.type === 'SSH' && secret && !secret.includes('PRIVATE KEY-----')) {
    secretError.value = t('git.sshKeyInvalid')
    return false
  }
  secretError.value = ''
  return true
}

async function submit() {
  if (props.submitting) return
  const secretValid = validateSecret()
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || !secretValid) return
  emit('submit', {
    ...form,
    matchPrefix: form.matchPrefix.trim(),
    username: form.username.trim(),
    passphrase: form.type === 'SSH' ? form.passphrase : '',
  })
}

watch(() => [props.open, props.credentialId, props.mode], () => {
  if (props.open) resetForm()
}, { immediate: true })

function close() {
  if (!props.submitting) emit('close')
}
</script>

<template>
  <AppDrawer
    v-if="open"
    width="34rem"
    :title="mode === 'create' ? t('git.addTitle') : t('git.editTitle')"
    :eyebrow="t('git.drawerEyebrow')"
    data-testid="git-credential-form-drawer"
    @close="close"
  >
    <template #subheader>
      <p class="drawer-desc">{{ t('git.formDesc') }}</p>
    </template>

    <ElForm
      ref="formRef"
      class="credential-form"
      :model="form"
      :rules="rules"
      :validate-on-rule-change="false"
      label-position="top"
      data-testid="git-credential-form"
      @submit.prevent="submit"
    >
      <ElFormItem :label="t('git.typeLabel')">
        <ElRadioGroup v-model="form.type" :disabled="submitting || copying" @change="handleTypeChange">
          <ElRadioButton value="HTTPS">{{ t('git.typeHttps') }}</ElRadioButton>
          <ElRadioButton value="SSH">{{ t('git.typeSsh') }}</ElRadioButton>
        </ElRadioGroup>
      </ElFormItem>

      <ElFormItem :label="t('git.prefixLabel')" prop="matchPrefix">
        <ElInput v-model="form.matchPrefix" class="prefix-input" :class="{ 'is-invalid': submitErrorField === 'matchPrefix' }" :disabled="submitting" :placeholder="t('git.prefixPlaceholder')" data-testid="git-credential-prefix" @input="emit('clearError')" />
        <small class="field-hint">{{ t('git.prefixHint') }}</small>
        <small class="field-hint field-hint--example" data-testid="git-credential-prefix-hint">{{ t('git.prefixExample') }}</small>
        <p v-if="submitErrorField === 'matchPrefix'" class="field-error" role="alert" data-testid="git-credential-prefix-error">{{ submitError }}</p>
      </ElFormItem>

      <ElFormItem :label="t('git.usernameLabel')" prop="username">
        <ElInput v-model="form.username" :disabled="submitting" :placeholder="t('git.usernamePlaceholder')" data-testid="git-credential-username" @input="emit('clearError')" />
      </ElFormItem>

      <ElFormItem :label="secretLabel" prop="secret" class="secret-form-item" :class="[{ 'is-required': mode === 'create' }, { 'is-secret-error': Boolean(secretError) }]">
        <ElInput
          v-if="form.type === 'SSH'"
          v-model="form.secret"
          type="textarea"
          :rows="6"
          resize="vertical"
          :disabled="submitting || copying"
          :placeholder="secretPlaceholder"
          class="secret-textarea"
          data-testid="git-credential-secret"
          @input="secretError = ''; emit('clearError')"
        />
        <ElInput v-else v-model="form.secret" type="password" show-password :disabled="submitting || copying" :placeholder="secretPlaceholder" data-testid="git-credential-secret" @input="secretError = ''; emit('clearError')" />
        <p v-if="secretError" class="field-error" role="alert">{{ secretError }}</p>
        <div class="secret-helper">
          <small class="field-hint">{{ props.mode === 'edit' && configured ? t('git.secretKeepHint') : t('git.secretHint') }}</small>
          <ElButton v-if="props.mode === 'edit' && configured" text size="small" :loading="copying" :disabled="submitting || copying" data-testid="git-credential-form-copy" @click="emit('copy')">
            {{ t('git.copySecret') }}
          </ElButton>
        </div>
      </ElFormItem>

      <ElFormItem v-if="form.type === 'SSH'" :label="t('git.passphraseLabel')" prop="passphrase">
        <ElInput
          v-model="form.passphrase"
          type="password"
          show-password
          :disabled="submitting"
          :placeholder="passphraseConfigured && mode === 'edit' ? t('git.passphraseKeepPlaceholder') : t('git.passphrasePlaceholder')"
        />
        <small class="field-hint">{{ t('git.passphraseHint') }}</small>
      </ElFormItem>

      <div class="form-options">
        <div>
          <strong>{{ t('git.enabledLabel') }}</strong>
          <small>{{ t('git.enabledDesc') }}</small>
        </div>
        <ElSwitch v-model="form.enabled" :disabled="submitting" :aria-label="t('git.enabledLabel')" />
      </div>

      <p v-if="submitError && submitErrorField !== 'matchPrefix'" class="form-error" role="alert">{{ submitError }}</p>
      <div class="drawer-actions">
        <ElButton :disabled="submitting" @click="close">{{ t('common.cancel') }}</ElButton>
        <ElButton type="primary" native-type="submit" :loading="submitting" :disabled="submitting" data-testid="git-credential-submit">
          {{ submitting ? t('common.saving') : t('common.save') }}
        </ElButton>
      </div>
    </ElForm>
  </AppDrawer>
</template>

<style lang="scss" scoped>
.drawer-desc {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  line-height: 1.6;
}

.credential-form {
  display: flex;
  flex-direction: column;
  min-height: 100%;
}

.credential-form :deep(.el-form-item__label) {
  color: var(--color-text-primary);
  font-size: 0.78rem;
  font-weight: 600;
}

.credential-form :deep(.el-input__wrapper),
.credential-form :deep(.el-textarea__inner) {
  background: var(--color-surface-inset);
  box-shadow: 0 0 0 1px var(--color-border) inset;
}

.credential-form :deep(.prefix-input.is-invalid .el-input__wrapper) {
  box-shadow: 0 0 0 1px var(--color-danger) inset;
}

.credential-form :deep(.el-radio-group) {
  width: 100%;
}

.credential-form :deep(.el-radio-button) {
  flex: 1;
}

.credential-form :deep(.el-radio-button__inner) {
  width: 100%;
}

.secret-textarea :deep(textarea),
.secret-textarea textarea {
  font-family: var(--font-mono);
  font-size: 0.76rem;
}

.field-hint {
  display: block;
  margin-top: 0.35rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  line-height: 1.5;
}

.field-error {
  margin: 0.35rem 0 0;
  color: var(--color-danger);
  font-size: 0.74rem;
  line-height: 1.5;
}

.secret-helper {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
}

.secret-helper :deep(.el-button) {
  flex: 0 0 auto;
  margin-top: 0.15rem;
  color: var(--color-accent);
  font-size: 0.7rem;
  font-weight: 700;
}

.is-secret-error :deep(.el-input__wrapper),
.is-secret-error :deep(.el-textarea__inner) {
  box-shadow: 0 0 0 1px var(--color-danger) inset;
}

.form-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  margin: 0.2rem 0 1rem;
  padding: 0.75rem 0.85rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.form-options strong {
  display: block;
  color: var(--color-text-primary);
  font-size: 0.78rem;
}

.form-options small {
  display: block;
  margin-top: 0.2rem;
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.form-error {
  margin: 0 0 0.85rem;
  padding: 0.55rem 0.7rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.76rem;
  line-height: 1.5;
}

.drawer-actions {
  position: sticky;
  bottom: -1.1rem;
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  margin-top: auto;
  padding: 0.85rem 0 0;
  border-top: 1px solid var(--color-border);
  background: var(--color-surface);
}
</style>
