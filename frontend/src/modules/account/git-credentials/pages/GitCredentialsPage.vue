<script setup lang="ts">
import { computed, onMounted, reactive, shallowRef } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElForm, ElFormItem, ElIcon, ElInput, ElMessage, ElSwitch, type FormInstance, type FormRules } from 'element-plus'
import {
  CopyDocument,
  Delete,
  EditPen,
  InfoFilled,
  Key,
  Link,
  Lock,
  Plus,
  RefreshRight,
  WarningFilled,
} from '@element-plus/icons-vue'
import { useI18n } from '@/i18n'
import { notifyError } from '@/utils/notify'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import GitCredentialForm from '../components/GitCredentialForm.vue'
import { useGitCredentialsStore } from '../stores/git-credentials.store'
import type { GitCommitIdentityInput, GitCredentialInput } from '../api'

const { t } = useI18n()
const store = useGitCredentialsStore()
const { identity, identityLoading, items, isLoading } = storeToRefs(store)
const formOpen = shallowRef(false)
const formMode = shallowRef<'create' | 'edit'>('create')
const editingId = shallowRef<string | null>(null)
const formSubmitting = shallowRef(false)
const formError = shallowRef('')
const formErrorField = shallowRef<'matchPrefix' | 'username' | 'secret' | 'passphrase' | null>(null)
const pageError = shallowRef('')
const loadFailed = shallowRef(false)
const pendingId = shallowRef<string | null>(null)
const copyPendingId = shallowRef<string | null>(null)
const copyError = shallowRef('')
const deleteId = shallowRef<string | null>(null)
const deleteReference = shallowRef<HTMLElement | null>(null)
const deleteError = shallowRef('')
const identityFormRef = shallowRef<FormInstance>()
const identityForm = reactive<GitCommitIdentityInput>({ gitName: '', gitEmail: '' })
const identitySubmitting = shallowRef(false)
const identityError = shallowRef('')
const deleteTarget = computed(() => store.findById(deleteId.value))
const showLoadError = computed(() => loadFailed.value && !items.value.length)
const showInitialSkeleton = computed(() => isLoading.value && !store.loaded && !items.value.length)
const identityRules: FormRules<GitCommitIdentityInput> = {
  gitName: [{ max: 128, message: t('git.identityNameTooLong'), trigger: 'blur' }],
  gitEmail: [{ type: 'email', message: t('git.identityEmailInvalid'), trigger: 'blur' }, { max: 320, message: t('git.identityEmailTooLong'), trigger: 'blur' }],
}

function openCreate() {
  formMode.value = 'create'
  editingId.value = null
  formError.value = ''
  formErrorField.value = null
  copyError.value = ''
  formOpen.value = true
}

function openEdit(id: string) {
  formMode.value = 'edit'
  editingId.value = id
  formError.value = ''
  formErrorField.value = null
  copyError.value = ''
  formOpen.value = true
}

function closeForm() {
  if (!formSubmitting.value && !copyPendingId.value) {
    formOpen.value = false
    formError.value = ''
    formErrorField.value = null
    copyError.value = ''
  }
}

async function saveCredential(input: GitCredentialInput) {
  if (formSubmitting.value) return
  formSubmitting.value = true
  formError.value = ''
  formErrorField.value = null
  try {
    if (formMode.value === 'create') await store.create(input)
    else if (editingId.value) await store.update(editingId.value, input)
    formOpen.value = false
    formError.value = ''
    formErrorField.value = null
    ElMessage.success(t('git.saveSuccess'))
  } catch (error) {
    const field = resolveCredentialErrorField(error)
    formErrorField.value = field
    formError.value = field === 'matchPrefix'
      ? t('git.prefixInvalid')
      : error instanceof Error ? error.message : t('git.saveFailed')
  } finally {
    formSubmitting.value = false
  }
}

/**
 * 解析凭据接口返回的安全字段详情。
 *
 * @param error 接口或表单捕获的未知错误
 * @return 可映射到凭据表单的字段名，无法识别时返回 null
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function resolveCredentialErrorField(error: unknown): 'matchPrefix' | 'username' | 'secret' | 'passphrase' | null {
  if (!error || typeof error !== 'object') return null
  const candidate = error as { code?: unknown; details?: unknown }
  if (candidate.code !== 'GIT_CREDENTIAL_INVALID' || !candidate.details || typeof candidate.details !== 'object') return null
  const field = (candidate.details as { field?: unknown }).field
  return field === 'matchPrefix' || field === 'username' || field === 'secret' || field === 'passphrase'
    ? field
    : null
}

/**
 * 用户重新编辑凭据时清除上一次提交错误。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function clearFormError() {
  formError.value = ''
  formErrorField.value = null
}

async function toggleCredential(id: string, enabled: boolean) {
  if (pendingId.value) return
  pendingId.value = id
  pageError.value = ''
  try {
    await store.setEnabled(id, enabled)
    ElMessage.success(enabled ? t('git.enabledSuccess') : t('git.disabledSuccess'))
  } catch (error) {
    pageError.value = error instanceof Error ? error.message : t('git.statusFailed')
  } finally {
    pendingId.value = null
  }
}

/**
 * 获取主密钥并直接写入系统剪贴板，不展示或持久化明文。
 *
 * @param id Git 凭据标识
 * @returns 复制操作完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
async function copyCredential(id: string) {
  if (copyPendingId.value || pendingId.value) return
  copyPendingId.value = id
  copyError.value = ''
  let secret = ''
  try {
    secret = await store.copySecret(id)
    if (!navigator.clipboard?.writeText) throw new Error(t('git.copyFailed'))
    await navigator.clipboard.writeText(secret)
    ElMessage.success(t('git.copySuccess'))
  } catch (error) {
    copyError.value = error instanceof Error ? error.message : t('git.copyFailed')
  } finally {
    secret = ''
    copyPendingId.value = null
  }
}

function handleToggle(id: string, value: string | number | boolean) {
  if (typeof value === 'boolean') void toggleCredential(id, value)
}

function requestDelete(id: string, event: MouseEvent) {
  deleteError.value = ''
  deleteId.value = id
  deleteReference.value = event.currentTarget as HTMLElement
}

function closeDelete() {
  if (!pendingId.value) {
    deleteId.value = null
    deleteReference.value = null
    deleteError.value = ''
  }
}

async function confirmDelete() {
  const id = deleteTarget.value?.id
  if (!id || pendingId.value) return
  pendingId.value = id
  deleteError.value = ''
  try {
    await store.remove(id)
    deleteId.value = null
    deleteReference.value = null
    deleteError.value = ''
    ElMessage.success(t('git.deleteSuccess'))
  } catch (error) {
    deleteError.value = error instanceof Error ? error.message : t('git.deleteFailed')
  } finally {
    pendingId.value = null
  }
}

async function retryLoad() {
  if (isLoading.value) return
  pageError.value = ''
  try {
    await store.load(true)
    loadFailed.value = false
  } catch (error) {
    loadFailed.value = true
    pageError.value = error instanceof Error ? error.message : t('git.loadFailed')
  }
}

function syncIdentityForm() {
  Object.assign(identityForm, {
    gitName: identity.value?.gitName ?? '',
    gitEmail: identity.value?.gitEmail ?? '',
  })
}

async function saveIdentity() {
  if (identitySubmitting.value) return
  const valid = await identityFormRef.value?.validate().catch(() => false)
  if (!valid) return
  identitySubmitting.value = true
  identityError.value = ''
  try {
    await store.updateIdentity({ ...identityForm })
    ElMessage.success(t('git.identitySaveSuccess'))
  } catch (error) {
    identityError.value = error instanceof Error ? error.message : t('git.identitySaveFailed')
  } finally {
    identitySubmitting.value = false
  }
}

function formatUpdatedAt(value: string) {
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? value
    : new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' }).format(date)
}

onMounted(() => {
  void retryLoad()
  void store.loadIdentity().then(syncIdentityForm).catch((error) => {
    identityError.value = error instanceof Error ? error.message : t('git.identityLoadFailed')
  })
})
</script>

<template>
  <section class="git-page">
    <header class="page-heading">
      <div class="page-heading__copy">
        <p class="page-heading__eyebrow">ACCOUNT CAPABILITY / GIT CREDENTIALS</p>
        <h1>{{ t('git.title') }}</h1>
        <p class="page-heading__desc">{{ t('git.desc') }}</p>
      </div>
      <ElButton
        class="git-page__add"
        type="primary"
        :icon="Plus"
        :disabled="isLoading || showLoadError"
        data-testid="git-credential-add"
        @click="openCreate"
      >
        {{ t('git.add') }}
      </ElButton>
    </header>

    <div class="privacy-note" role="note">
      <span class="privacy-note__icon" aria-hidden="true">
        <ElIcon :size="15"><Lock /></ElIcon>
      </span>
      <p>{{ t('git.privacyNote') }}</p>
    </div>

    <section class="identity-card" aria-labelledby="git-identity-title">
      <div class="identity-card__heading">
        <div>
          <p class="identity-card__eyebrow">COMMIT IDENTITY</p>
          <h2 id="git-identity-title">{{ t('git.identityTitle') }}</h2>
          <p>{{ t('git.identityDesc') }}</p>
        </div>
        <span v-if="identityLoading" class="identity-card__status">{{ t('common.loading') }}</span>
      </div>
      <ElForm
        ref="identityFormRef"
        class="identity-card__form"
        :model="identityForm"
        :rules="identityRules"
        label-position="top"
        @submit.prevent="saveIdentity"
      >
        <div class="identity-card__fields">
          <ElFormItem :label="t('git.identityNameLabel')" prop="gitName">
            <ElInput v-model="identityForm.gitName" clearable :disabled="identitySubmitting || identityLoading" :placeholder="t('git.identityNamePlaceholder')" />
          </ElFormItem>
          <ElFormItem :label="t('git.identityEmailLabel')" prop="gitEmail">
            <ElInput v-model="identityForm.gitEmail" clearable :disabled="identitySubmitting || identityLoading" :placeholder="t('git.identityEmailPlaceholder')" />
          </ElFormItem>
        </div>
        <p v-if="identityError" class="notice notice--error identity-card__error" role="alert">{{ identityError }}</p>
        <div class="identity-card__actions">
          <p class="identity-card__fallback">
            <ElIcon :size="14" aria-hidden="true"><InfoFilled /></ElIcon>
            <span>{{ t('git.identityFallback', { name: identity?.userDisplayName || '—', email: identity?.userEmail || '—' }) }}</span>
          </p>
          <ElButton type="primary" :loading="identitySubmitting" :disabled="identityLoading" @click="saveIdentity">{{ t('git.identitySave') }}</ElButton>
        </div>
      </ElForm>
    </section>

    <div v-if="pageError && !showLoadError" class="notice notice--error" role="alert">
      <span>{{ pageError }}</span>
      <ElButton link type="danger" :disabled="Boolean(pendingId)" @click="retryLoad">
        {{ t('common.retry') }}
      </ElButton>
    </div>

    <div v-if="copyError && !formOpen" class="notice notice--error" role="alert">
      <span>{{ copyError }}</span>
      <ElButton link type="danger" :disabled="Boolean(copyPendingId)" @click="copyError = ''">
        {{ t('common.close') }}
      </ElButton>
    </div>

    <ListSkeleton v-if="showInitialSkeleton" variant="card" :count="3" />

    <div v-else-if="showLoadError" class="git-state-card git-load-error" role="alert">
      <span class="git-load-error__icon" aria-hidden="true">
        <ElIcon :size="26"><WarningFilled /></ElIcon>
      </span>
      <h2>{{ t('git.loadErrorTitle') }}</h2>
      <p>{{ pageError || t('git.loadFailed') }}</p>
      <ElButton
        type="primary"
        :icon="RefreshRight"
        :loading="isLoading"
        data-testid="git-credential-retry"
        @click="retryLoad"
      >
        {{ t('common.retry') }}
      </ElButton>
    </div>

    <div v-else-if="!items.length" class="git-state-card git-empty" role="status" data-testid="git-credential-empty">
      <div class="git-empty__illustration" aria-hidden="true">
        <ElIcon :size="30"><Key /></ElIcon>
        <span class="git-empty__lock">
          <ElIcon :size="11"><Lock /></ElIcon>
        </span>
      </div>
      <h2>{{ t('git.emptyTitle') }}</h2>
      <p>{{ t('git.emptyDesc') }}</p>
      <ElButton
        class="git-empty__cta"
        :icon="Plus"
        data-testid="git-credential-empty-add"
        @click="openCreate"
      >
        {{ t('git.add') }}
      </ElButton>
      <ul class="git-empty__features">
        <li>{{ t('git.emptyFeatureMatch') }}</li>
        <li>{{ t('git.emptyFeatureSecurity') }}</li>
      </ul>
    </div>

    <div v-else class="credential-list" data-testid="git-credential-list">
      <article v-for="credential in items" :key="credential.id" class="credential-card">
        <div class="credential-card__top">
          <div class="credential-card__identity">
            <span
              class="credential-icon"
              :class="{ 'credential-icon--ssh': credential.type === 'SSH' }"
              aria-hidden="true"
            >
              <ElIcon :size="19">
                <Key v-if="credential.type === 'SSH'" />
                <Link v-else />
              </ElIcon>
            </span>
            <div class="credential-card__title">
              <h2 :title="credential.matchPrefix">{{ credential.matchPrefix }}</h2>
              <p>{{ credential.type === 'SSH' ? t('git.typeSsh') : t('git.typeHttps') }} · {{ credential.username }}</p>
            </div>
          </div>
          <span class="status-badge" :class="{ 'is-off': !credential.enabled }">
            {{ credential.enabled ? t('git.enabled') : t('git.disabled') }}
          </span>
        </div>

        <dl class="credential-meta">
          <div>
            <dt>{{ t('git.secretStatus') }}</dt>
            <dd>{{ credential.secretConfigured ? t('git.configured') : t('git.notConfigured') }}</dd>
          </div>
          <div v-if="credential.type === 'SSH'">
            <dt>{{ t('git.passphraseStatus') }}</dt>
            <dd>{{ credential.passphraseConfigured ? t('git.configured') : t('git.notConfigured') }}</dd>
          </div>
          <div>
            <dt>{{ t('git.updatedAt') }}</dt>
            <dd>{{ formatUpdatedAt(credential.updatedAt) }}</dd>
          </div>
        </dl>

        <div class="credential-actions">
          <div class="credential-toggle">
            <span>{{ t('git.autoMatch') }}</span>
            <ElSwitch
              :model-value="credential.enabled"
              :loading="pendingId === credential.id"
              :disabled="Boolean(pendingId)"
              :aria-label="t('git.autoMatch')"
              @update:model-value="handleToggle(credential.id, $event)"
            />
          </div>
          <div class="credential-buttons">
            <ElButton
              v-if="credential.secretConfigured"
              text
              size="small"
              :icon="CopyDocument"
              :loading="copyPendingId === credential.id"
              :disabled="Boolean(pendingId) || Boolean(copyPendingId)"
              data-testid="git-credential-copy"
              @click="copyCredential(credential.id)"
            >
              {{ t('git.copySecret') }}
            </ElButton>
            <ElButton
              text
              size="small"
              :icon="EditPen"
              :disabled="Boolean(pendingId) || Boolean(copyPendingId)"
              @click="openEdit(credential.id)"
            >
              {{ t('common.edit') }}
            </ElButton>
            <ElButton
              text
              size="small"
              type="danger"
              :icon="Delete"
              :disabled="Boolean(pendingId) || Boolean(copyPendingId)"
              data-testid="git-credential-delete"
              @click="requestDelete(credential.id, $event)"
            >
              {{ t('common.delete') }}
            </ElButton>
          </div>
        </div>
      </article>
    </div>

    <GitCredentialForm
      :open="formOpen"
      :mode="formMode"
      :credential-id="editingId"
      :submitting="formSubmitting"
      :submit-error="formError || copyError"
      :submit-error-field="formErrorField"
      :copying="editingId !== null && copyPendingId === editingId"
      @close="closeForm"
      @clear-error="clearFormError"
      @copy="editingId && copyCredential(editingId)"
      @submit="saveCredential"
    />
    <ActionConfirmPopover
      :open="Boolean(deleteTarget)"
      :reference="deleteReference"
      :title="t('git.deleteTitle')"
      :description="t('git.deleteDesc')"
      :error="deleteError"
      :submitting="pendingId === deleteId"
      danger
      @close="closeDelete"
      @confirm="confirmDelete"
    />
  </section>
</template>

<style lang="scss" scoped>
.git-page {
  display: grid;
  min-width: 0;
  grid-template-columns: minmax(0, 1fr);
  gap: 1rem;
  padding: 0.5rem 0.25rem 2rem;
}

.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 1.5rem;
  padding: 0.25rem 0 0.1rem;
}

.page-heading__copy {
  min-width: 0;
}

.page-heading__eyebrow {
  margin: 0 0 0.55rem;
  color: var(--color-accent);
  font-size: 0.68rem;
  font-weight: 700;
  letter-spacing: 0.14em;
}

.page-heading h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.65rem, 2.4vw, 2rem);
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.2;
}

.page-heading .page-heading__desc {
  max-width: 44rem;
  margin: 0.65rem 0 0;
  color: var(--color-text-secondary);
  font-size: 0.86rem;
  line-height: 1.65;
}

.git-page__add {
  flex: 0 0 auto;
  min-height: 2.5rem;
  padding: 0 1rem;
  border-color: var(--color-accent);
  border-radius: var(--radius-md);
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 0.84rem;
  font-weight: 600;
}

.git-page__add:hover:not(:disabled) {
  border-color: var(--color-accent-strong);
  background: var(--color-accent-strong);
}

.git-page__add.is-disabled,
.git-page__add:disabled {
  border-color: var(--color-border);
  background: var(--color-surface-inset);
  color: var(--color-text-muted);
}

.privacy-note {
  display: flex;
  align-items: center;
  gap: 0.7rem;
  margin: 0;
  padding: 0.7rem 0.9rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
}

.privacy-note__icon {
  display: grid;
  width: 1.75rem;
  height: 1.75rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-accent);
}

.privacy-note p {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 0.76rem;
  line-height: 1.6;
}

.identity-card {
  display: grid;
  gap: 1rem;
  padding: 1.25rem 1.35rem 1rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-surface);
}

.identity-card__heading,
.identity-card__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.identity-card__eyebrow {
  margin: 0 0 0.35rem;
  color: var(--color-accent);
  font-size: 0.65rem;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.identity-card h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.05rem;
  font-weight: 600;
  line-height: 1.35;
}

.identity-card__heading p:last-child {
  margin: 0.35rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.78rem;
  line-height: 1.6;
}

.identity-card__form {
  display: grid;
  gap: 0;
}

.identity-card__fields {
  display: grid;
  max-width: 52rem;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 1rem;
}

.identity-card__fields :deep(.el-form-item) {
  margin-bottom: 1.125rem;
}

.identity-card__fields :deep(.el-form-item__label) {
  height: auto;
  margin-bottom: 0.4rem;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  font-weight: 500;
  line-height: 1.4;
}

.identity-card__fields :deep(.el-form-item__error) {
  font-size: 0.72rem;
  line-height: 1.4;
  padding-top: 0.25rem;
}

.identity-card__fields :deep(.el-input__wrapper) {
  min-height: 2.4rem;
  background: var(--color-surface);
}

.identity-card__error {
  margin-bottom: 0.85rem;
}

.identity-card__actions {
  padding-top: 0.85rem;
  border-top: 1px solid var(--color-border);
}

.identity-card__fallback {
  display: inline-flex;
  min-width: 0;
  align-items: center;
  gap: 0.4rem;
  margin: 0;
  color: var(--color-text-muted);
  font-size: 0.75rem;
  line-height: 1.5;
}

.identity-card__fallback .el-icon {
  flex: 0 0 auto;
  color: var(--color-accent);
}

.identity-card__fallback span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.identity-card__actions .el-button {
  flex: 0 0 auto;
  min-height: 2.25rem;
  padding: 0 1rem;
  font-size: 0.8rem;
  font-weight: 600;
}

.identity-card__status {
  color: var(--color-text-muted);
  font-size: 0.75rem;
}

.notice {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  margin: 0;
  padding: 0.65rem 0.9rem;
  border-radius: var(--radius-md);
  font-size: 0.78rem;
}

.notice--error {
  border: 1px solid var(--color-danger-line);
  background: var(--color-danger-soft);
  color: var(--color-danger);
}

.notice :deep(.el-button) {
  font-weight: 600;
}

.git-state-card {
  display: grid;
  justify-items: center;
  padding: 3.5rem 1.5rem 2.75rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-surface);
  text-align: center;
}

.git-state-card h2 {
  margin: 1.1rem 0 0;
  color: var(--color-text-primary);
  font-size: 1rem;
  font-weight: 600;
}

.git-state-card > p {
  max-width: 28rem;
  margin: 0.5rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.8rem;
  line-height: 1.65;
}

.git-empty {
  border-style: dashed;
  border-color: var(--color-border-strong);
  background: var(--color-surface);
  box-shadow: inset 0 1px 0 var(--color-surface);
}

.git-empty__illustration {
  position: relative;
  display: grid;
  width: 4.25rem;
  height: 4.25rem;
  place-items: center;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-xl);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.git-empty__lock {
  position: absolute;
  right: -0.35rem;
  bottom: -0.35rem;
  display: grid;
  width: 1.55rem;
  height: 1.55rem;
  place-items: center;
  border: 1px solid var(--color-accent-line);
  border-radius: 50%;
  background: var(--color-surface);
  color: var(--color-accent);
}

.git-empty__cta {
  min-height: 2.4rem;
  margin-top: 1.35rem;
  padding: 0 1.05rem;
  border-color: var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.82rem;
  font-weight: 600;
}

.git-empty__cta:hover {
  border-color: var(--color-accent);
  background: var(--color-accent-soft-strong);
  color: var(--color-accent-strong);
}

.git-empty__features {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 0.5rem 1.4rem;
  margin: 1.5rem 0 0;
  padding: 0.85rem 0 0;
  border-top: 1px solid var(--color-border);
  color: var(--color-text-muted);
  font-size: 0.72rem;
  list-style: none;
}

.git-empty__features li {
  display: inline-flex;
  align-items: center;
  gap: 0.4rem;
}

.git-empty__features li::before {
  width: 0.32rem;
  height: 0.32rem;
  border-radius: 50%;
  background: var(--color-accent);
  content: '';
}

.git-load-error__icon {
  display: grid;
  width: 3.5rem;
  height: 3.5rem;
  place-items: center;
  border-radius: 50%;
  background: var(--color-danger-soft);
  color: var(--color-danger);
}

.git-load-error > p {
  color: var(--color-danger);
}

.git-load-error :deep(.el-button) {
  margin-top: 1.35rem;
  border-color: var(--color-accent);
  background: var(--color-accent);
}

.credential-list {
  display: grid;
  min-width: 0;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 21rem), 26rem));
  gap: 1rem;
}

.credential-card {
  display: grid;
  min-width: 0;
  grid-template-columns: minmax(0, 1fr);
  gap: 0.95rem;
  padding: 1.15rem 1.2rem 0.85rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-surface);
  transition: border-color 180ms ease, box-shadow 180ms ease, transform 180ms ease;
}

.credential-card:hover {
  border-color: var(--color-border-strong);
  box-shadow: var(--shadow-panel);
  transform: translateY(-1px);
}

.credential-card__top {
  display: flex;
  min-width: 0;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem;
}

.credential-card__identity {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 0.75rem;
}

.credential-icon {
  display: grid;
  width: 2.5rem;
  height: 2.5rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.credential-icon--ssh {
  background: var(--color-cool-soft);
  color: var(--color-cool);
}

.credential-card__title {
  min-width: 0;
}

.credential-card h2 {
  overflow: hidden;
  margin: 0;
  color: var(--color-text-primary);
  font-family: var(--font-mono);
  font-size: 0.84rem;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.credential-card__identity p {
  overflow: hidden;
  margin: 0.32rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.status-badge {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 0.35rem;
  padding: 0.24rem 0.55rem;
  border-radius: var(--radius-pill);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.68rem;
  font-weight: 600;
}

.status-badge::before {
  width: 0.36rem;
  height: 0.36rem;
  border-radius: 50%;
  background: currentColor;
  content: '';
}

.status-badge.is-off {
  background: var(--color-fill);
  color: var(--color-text-muted);
}

.credential-meta {
  display: grid;
  gap: 0.5rem;
  margin: 0;
  padding: 0.75rem 0.85rem;
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.credential-meta div {
  display: flex;
  justify-content: space-between;
  gap: 0.75rem;
}

.credential-meta dt {
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.credential-meta dd {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 0.72rem;
  font-variant-numeric: tabular-nums;
  font-weight: 600;
  text-align: right;
}

.credential-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  padding-top: 0.7rem;
  border-top: 1px solid var(--color-border);
}

.credential-toggle {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 0.55rem;
  color: var(--color-text-secondary);
  font-size: 0.76rem;
  font-weight: 600;
  white-space: nowrap;
}

.credential-buttons {
  display: inline-flex;
  gap: 0.15rem;
}

.credential-buttons :deep(.el-button + .el-button) {
  margin-left: 0.15rem;
}

@media (max-width: 40rem) {
  .git-page {
    padding: 0.25rem 0 1.5rem;
  }

  .page-heading {
    align-items: stretch;
    flex-direction: column;
    gap: 1rem;
  }

  .git-page__add {
    width: 100%;
  }

  .identity-card {
    padding: 1.1rem 1rem 0.9rem;
  }

  .identity-card__heading {
    align-items: flex-start;
  }

  .identity-card__actions {
    align-items: stretch;
    flex-direction: column;
  }

  .identity-card__fallback span {
    white-space: normal;
  }

  .identity-card__actions .el-button {
    width: 100%;
  }

  .identity-card__fields {
    grid-template-columns: 1fr;
    column-gap: 0;
  }

  .git-state-card {
    padding: 2.5rem 1.1rem 2rem;
  }

  .credential-actions {
    align-items: stretch;
    flex-direction: column;
  }

  .credential-buttons {
    justify-content: flex-end;
  }
}
</style>
