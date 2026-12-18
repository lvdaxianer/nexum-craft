<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElCheckbox, ElInput } from 'element-plus'
import { ApiError } from '@/api'
import { useSplash } from '@/composables/useSplash'
import { useI18n } from '@/i18n'
import { getCaptchaRequest } from '../api'
import { useAuthStore } from '../stores/auth.store'

const SPLASH_DURATION_MS = 1200
const MAX_FAILED_ATTEMPTS = 5
const COOLDOWN_SECONDS = 30

const router = useRouter()
const authStore = useAuthStore()
const { t } = useI18n()
const { showSplash, hideSplash } = useSplash()
const defaultPassword = import.meta.env.MODE === 'production' ? '' : 'Thing@123456'
const form = reactive({ username: 'admin', password: defaultPassword, captchaCode: '', rememberMe: false })
const errorMessage = shallowRef('')
const captchaId = shallowRef('')
const captchaImageData = shallowRef('')
const isCaptchaLoading = shallowRef(false)
const cooldownRemaining = shallowRef(0)
let cooldownTimer: ReturnType<typeof setInterval> | undefined
let failedAttempts = 0

const isCoolingDown = computed(() => cooldownRemaining.value > 0)
const submitLabel = computed(() => {
  if (isCoolingDown.value) return `${t('login.submit')} (${cooldownRemaining.value}s)`
  return authStore.isSubmitting ? t('login.submitting') : t('login.submit')
})

function startCooldown() {
  cooldownRemaining.value = COOLDOWN_SECONDS
  if (cooldownTimer) clearInterval(cooldownTimer)
  cooldownTimer = setInterval(() => {
    cooldownRemaining.value -= 1
    if (cooldownRemaining.value <= 0 && cooldownTimer) {
      clearInterval(cooldownTimer)
      cooldownTimer = undefined
    }
  }, 1000)
}

async function refreshCaptcha() {
  if (isCaptchaLoading.value) return
  isCaptchaLoading.value = true
  form.captchaCode = ''

  try {
    const captcha = await getCaptchaRequest()
    captchaId.value = captcha.captchaId
    captchaImageData.value = captcha.imageData
  } catch {
    captchaId.value = ''
    captchaImageData.value = ''
    errorMessage.value = t('login.captchaLoadFailed')
  } finally {
    isCaptchaLoading.value = false
  }
}

async function submit() {
  errorMessage.value = ''
  if (isCoolingDown.value) return

  if (!captchaId.value) {
    errorMessage.value = t('login.captchaMissing')
    return
  }

  try {
    await authStore.login({ ...form, captchaId: captchaId.value })
    failedAttempts = 0
    showSplash(t('splash.entering'))
    await router.push({ name: 'dashboard' })
    window.setTimeout(hideSplash, SPLASH_DURATION_MS)
  } catch (error) {
    hideSplash()
    if (error instanceof ApiError && error.code === 'CAPTCHA_INVALID') {
      errorMessage.value = error.message
      await refreshCaptcha()
      return
    }
    failedAttempts += 1
    errorMessage.value = t('login.failed')
    if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
      failedAttempts = 0
      startCooldown()
    }
  }
}

onMounted(() => { void refreshCaptcha() })
onBeforeUnmount(() => {
  if (cooldownTimer) clearInterval(cooldownTimer)
})
</script>

<template>
  <main class="login-page">
    <section class="login-card" aria-labelledby="login-title">
      <div class="login-card__heading">
        <p class="login-card__eyebrow">{{ t('login.welcomeEyebrow') }}</p>
        <h1 id="login-title">{{ t('login.title') }}</h1>
        <p>{{ t('login.subtitle') }}</p>
      </div>

      <form class="login-form" @submit.prevent="submit">
        <label class="field">
          <span>{{ t('login.username') }}</span>
          <ElInput
            v-model="form.username"
            name="username"
            autocomplete="username"
            :placeholder="t('login.usernamePlaceholder')"
            required
          />
        </label>

        <label class="field">
          <span>{{ t('login.password') }}</span>
          <ElInput
            v-model="form.password"
            name="password"
            type="password"
            autocomplete="current-password"
            :placeholder="t('login.passwordPlaceholder')"
            show-password
            required
          />
        </label>

        <div class="remember-me">
          <ElCheckbox v-model="form.rememberMe">{{ t('login.rememberMe') }}</ElCheckbox>
          <span>{{ t('login.trustedDevice') }}</span>
        </div>

        <label class="field">
          <span>{{ t('login.captcha') }}</span>
          <div class="captcha-field">
            <ElInput
              v-model="form.captchaCode"
              name="captchaCode"
              autocomplete="one-time-code"
              :placeholder="t('login.captchaPlaceholder')"
              maxlength="6"
              required
            />
            <div class="captcha-preview" aria-live="polite">
              <img
                v-if="captchaImageData"
                data-testid="captcha-image"
                :src="captchaImageData"
                :alt="t('login.captchaAlt')"
              />
              <span v-else data-testid="captcha-placeholder">{{ t('login.captchaLoading') }}</span>
              <ElButton
                data-testid="captcha-refresh"
                native-type="button"
                link
                type="primary"
                :loading="isCaptchaLoading"
                :disabled="isCaptchaLoading || authStore.isSubmitting"
                @click="refreshCaptcha"
              >
                {{ isCaptchaLoading ? t('login.captchaRefreshing') : t('login.captchaRefresh') }}
              </ElButton>
            </div>
          </div>
        </label>

        <p v-if="errorMessage" class="login-form__error" role="alert">{{ errorMessage }}</p>

        <ElButton
          class="login-form__submit"
          type="primary"
          native-type="submit"
          :loading="authStore.isSubmitting"
          :disabled="authStore.isSubmitting || isCoolingDown"
        >
          {{ submitLabel }}
        </ElButton>
      </form>

      <p class="login-card__note">{{ t('login.note') }}</p>
    </section>
  </main>
</template>

<style lang="scss" scoped>
.login-page {
  position: relative;
  z-index: 1;
  width: min(100%, 24rem);
}

.login-card__heading {
  margin-bottom: 2rem;
}

.login-card__eyebrow {
  margin: 0 0 0.75rem;
  color: var(--color-accent);
  font-size: 0.7rem;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.login-card h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.5rem, 5vw, 1.9rem);
  letter-spacing: -0.05em;
}

.login-card__heading p:last-child,
.login-card__note {
  color: var(--color-text-secondary);
  line-height: 1.6;
}

.login-card__heading p:last-child {
  margin: 0.85rem 0 0;
}

.login-form {
  display: grid;
  gap: 1rem;
}

.remember-me {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.35rem 0.75rem;
  color: var(--color-text-muted);
  font-size: 0.78rem;
}

.remember-me :deep(.el-checkbox__label) {
  color: var(--color-text-secondary);
  font-weight: 600;
}

.field {
  display: grid;
  gap: 0.45rem;
  color: var(--color-text-secondary);
  font-size: 0.85rem;
  font-weight: 600;
}

.field :deep(.el-input__wrapper) {
  min-height: 3rem;
  padding: 0 0.9rem;
  background: var(--color-surface-inset);
  box-shadow: 0 0 0 1px var(--color-border-strong) inset;
}

.field :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--color-accent) inset, 0 0 0 0.2rem var(--color-accent-soft);
}

.captcha-field {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 0.7rem;
}

.captcha-preview {
  display: grid;
  min-width: 8.5rem;
  gap: 0.15rem;
  justify-items: center;
}

.captcha-preview img {
  display: block;
  width: 7.5rem;
  height: 2.5rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
  object-fit: cover;
}

.captcha-preview span {
  min-height: 2.5rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  line-height: 2.5rem;
  white-space: nowrap;
}

.captcha-preview :deep(.el-button) {
  min-height: 1.2rem;
  padding: 0;
  font-size: 0.7rem;
}

.login-form__error {
  margin: 0;
  color: var(--color-danger);
  font-size: 0.85rem;
}

.login-form__submit {
  width: 100%;
  min-height: 3.1rem;
  margin-top: 0.35rem;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 0.93rem;
  font-weight: 600;
  transition: background 160ms ease, opacity 160ms ease;
}

.login-form__submit:hover:not(:disabled) {
  background: var(--color-accent-strong);
}

.login-form__submit:disabled {
  cursor: wait;
  opacity: 0.62;
}

.login-card__note {
  margin: 1.25rem 0 0;
  font-size: 0.78rem;
  text-align: center;
}

@media (max-width: 40rem) {
  .captcha-field {
    grid-template-columns: 1fr;
  }

  .captcha-preview {
    grid-template-columns: auto 1fr;
    justify-items: start;
  }
}
</style>
