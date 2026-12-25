<script setup lang="ts">
import { computed, reactive, shallowRef, watch } from 'vue'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElOption, ElSelect, ElSwitch, type FormInstance, type FormRules } from 'element-plus'
import { useI18n } from '@/i18n'
import { useGitCredentialsStore } from '../stores/git-credentials.store'
import type { GitCredentialInput } from '../api'
interface Props { open: boolean; mode: 'create' | 'edit'; credentialId: string | null; submitting: boolean; submitError: string; copying: boolean }
const props = defineProps<Props>()
const emit = defineEmits<{ close: []; copy: []; submit: [values: GitCredentialInput] }>()
const { t } = useI18n(); const store = useGitCredentialsStore(); const formRef = shallowRef<FormInstance>(); const validationMessage = shallowRef('')
const form = reactive<GitCredentialInput>({ matchPrefix: '', type: 'HTTPS', username: '', secret: '', passphrase: '', enabled: true })
const current = computed(() => store.findById(props.credentialId)); const configured = computed(() => Boolean(current.value?.secretConfigured)); const passphraseConfigured = computed(() => Boolean(current.value?.passphraseConfigured))
const secretLabel = computed(() => form.type === 'SSH' ? t('git.secretSsh') : t('git.secretHttps'))
const secretPlaceholder = computed(() => props.mode === 'edit' && configured.value ? t('git.secretKeepPlaceholder') : form.type === 'SSH' ? t('git.secretSshPlaceholder') : t('git.secretHttpsPlaceholder'))
const rules: FormRules<GitCredentialInput> = { matchPrefix: [{ required: true, message: t('git.prefixRequired'), trigger: 'blur' }], username: [{ required: true, message: t('git.usernameRequired'), trigger: 'blur' }] }
function resetForm() { const item = current.value; Object.assign(form, item ? { matchPrefix: item.matchPrefix, type: item.type, username: item.username, secret: '', passphrase: '', enabled: item.enabled } : { matchPrefix: '', type: 'HTTPS', username: '', secret: '', passphrase: '', enabled: true }); validationMessage.value = ''; formRef.value?.clearValidate() }
function validateSecret() { if (props.mode === 'create' && !form.secret.trim()) { validationMessage.value = t('git.secretRequired'); return false }; if (form.type === 'SSH' && form.secret.trim() && !form.secret.includes('PRIVATE KEY-----')) { validationMessage.value = t('git.sshKeyInvalid'); return false }; if (form.type === 'HTTPS' && form.passphrase.trim()) { validationMessage.value = t('git.passphraseSshOnly'); return false }; return true }
async function submit() { validationMessage.value = ''; const valid = await formRef.value?.validate().catch(() => false); if (!valid || !validateSecret()) return; emit('submit', { ...form, matchPrefix: form.matchPrefix.trim(), username: form.username.trim() }) }
watch(() => [props.open, props.credentialId, props.mode], () => { if (props.open) resetForm() }, { immediate: true })
function close() { if (!props.submitting) emit('close') }
</script>
<template>
  <ElDrawer :model-value="open" direction="rtl" :with-header="false" :close-on-click-modal="!submitting" :close-on-press-escape="!submitting" size="min(100%, 34rem)" data-testid="git-credential-form-drawer" @close="close">
    <div class="drawer-shell"><header class="drawer-header"><div><p class="drawer-kicker">ACCOUNT CAPABILITY / GIT</p><h2>{{ mode === 'create' ? t('git.addTitle') : t('git.editTitle') }}</h2><p>{{ t('git.formDesc') }}</p></div><ElButton text :aria-label="t('git.closeForm')" :disabled="submitting" @click="close">×</ElButton></header>
      <ElForm ref="formRef" :model="form" :rules="rules" :validate-on-rule-change="false" label-position="top" data-testid="git-credential-form" @submit.prevent="submit">
        <ElFormItem :label="t('git.typeLabel')"><ElSelect v-model="form.type" :disabled="submitting"><ElOption value="HTTPS" :label="t('git.typeHttps')" /><ElOption value="SSH" :label="t('git.typeSsh')" /></ElSelect></ElFormItem>
        <ElFormItem :label="t('git.prefixLabel')" prop="matchPrefix"><ElInput v-model="form.matchPrefix" :disabled="submitting" :placeholder="t('git.prefixPlaceholder')" data-testid="git-credential-prefix" /><small>{{ t('git.prefixHint') }}</small></ElFormItem>
        <ElFormItem :label="t('git.usernameLabel')" prop="username"><ElInput v-model="form.username" :disabled="submitting" :placeholder="t('git.usernamePlaceholder')" data-testid="git-credential-username" /></ElFormItem>
        <ElFormItem :label="secretLabel"><ElInput v-if="form.type === 'SSH'" v-model="form.secret" type="textarea" :rows="5" :disabled="submitting || copying" :placeholder="secretPlaceholder" /><ElInput v-else v-model="form.secret" type="password" show-password :disabled="submitting || copying" :placeholder="secretPlaceholder" /><div class="secret-helper"><small>{{ props.mode === 'edit' && configured ? t('git.secretKeepHint') : t('git.secretHint') }}</small><ElButton v-if="props.mode === 'edit' && configured" text size="small" :loading="copying" :disabled="submitting || copying" data-testid="git-credential-form-copy" @click="emit('copy')">{{ t('git.copySecret') }}</ElButton></div></ElFormItem>
        <ElFormItem v-if="form.type === 'SSH'" :label="t('git.passphraseLabel')"><ElInput v-model="form.passphrase" type="password" show-password :disabled="submitting" :placeholder="passphraseConfigured && mode === 'edit' ? t('git.passphraseKeepPlaceholder') : t('git.passphrasePlaceholder')" /><small>{{ t('git.passphraseHint') }}</small></ElFormItem>
        <div class="form-options"><span>{{ t('git.enabledLabel') }}</span><ElSwitch v-model="form.enabled" :disabled="submitting" :aria-label="t('git.enabledLabel')" /></div>
        <p v-if="submitError || validationMessage" class="form-error" role="alert">{{ submitError || validationMessage }}</p><div class="drawer-actions"><ElButton :disabled="submitting" @click="close">{{ t('common.cancel') }}</ElButton><ElButton type="primary" native-type="submit" :loading="submitting" :disabled="submitting" data-testid="git-credential-submit">{{ submitting ? t('common.saving') : t('common.save') }}</ElButton></div>
      </ElForm>
    </div>
  </ElDrawer>
</template>
<style lang="scss" scoped>
.drawer-shell { min-height: 100%; padding: 1.5rem; background: var(--color-surface); }.drawer-header { display: flex; justify-content: space-between; gap: 1rem; margin-bottom: 1.4rem; }.drawer-kicker { margin: 0 0 .45rem; color: var(--color-accent); font-size: .65rem; font-weight: 800; letter-spacing: .12em; }.drawer-header h2 { margin: 0; color: var(--color-text-primary); font-size: 1.35rem; }.drawer-header p:last-child { margin: .5rem 0 0; color: var(--color-text-secondary); font-size: .74rem; line-height: 1.5; }.drawer-header :deep(.el-button) { align-self: flex-start; padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }.drawer-shell :deep(.el-form-item__label) { color: var(--color-text-secondary); font-size: .74rem; font-weight: 700; }.drawer-shell :deep(.el-input__wrapper), .drawer-shell :deep(.el-textarea__inner), .drawer-shell :deep(.el-select__wrapper) { background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; }.drawer-shell small { display: block; margin-top: .35rem; color: var(--color-text-muted); font-size: .68rem; line-height: 1.5; }.form-options { display: flex; align-items: center; justify-content: space-between; margin: .4rem 0 1rem; color: var(--color-text-secondary); font-size: .75rem; font-weight: 700; }.form-error { margin: 0 0 .9rem; color: var(--color-danger); font-size: .72rem; line-height: 1.5; }.drawer-actions { display: flex; justify-content: flex-end; gap: .5rem; }.drawer-actions :deep(.el-button) { min-height: 2.4rem; border-radius: var(--radius-sm); font-weight: 800; }.drawer-actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.secret-helper { display: flex; align-items: flex-start; justify-content: space-between; gap: .75rem; }
.secret-helper :deep(.el-button) { flex: 0 0 auto; margin-top: .15rem; color: var(--color-accent); font-size: .7rem; font-weight: 700; }
</style>
