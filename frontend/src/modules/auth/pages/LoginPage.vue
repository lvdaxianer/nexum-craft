<script setup lang="ts">
import { onMounted, reactive, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElCheckbox, ElInput } from 'element-plus'
import { ApiError } from '@/api'
import { getCaptchaRequest } from '../api'
import { useAuthStore } from '../stores/auth.store'

const router = useRouter()
const authStore = useAuthStore()
const defaultPassword = import.meta.env.MODE === 'production' ? '' : 'Thing@123456'
const form = reactive({ username: 'admin', password: defaultPassword, captchaCode: '', rememberMe: false })
const errorMessage = shallowRef('')
const captchaId = shallowRef('')
const captchaImageData = shallowRef('')
const isCaptchaLoading = shallowRef(false)

async function refreshCaptcha() {
  if (isCaptchaLoading.value) return
  isCaptchaLoading.value = true
  form.captchaCode = ''

  try {
    const captcha = await getCaptchaRequest()
    captchaId.value = captcha.captchaId
    captchaImageData.value = captcha.imageData
  } catch (error) {
    captchaId.value = ''
    captchaImageData.value = ''
    errorMessage.value = error instanceof Error ? error.message : '验证码加载失败，请重试'
  } finally {
    isCaptchaLoading.value = false
  }
}

async function submit() {
  errorMessage.value = ''

  if (!captchaId.value) {
    errorMessage.value = '验证码尚未加载，请点击换一张重试'
    return
  }

  try {
    await authStore.login({ ...form, captchaId: captchaId.value })
    await router.push({ name: 'dashboard' })
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '登录失败，请稍后重试'
    if (error instanceof ApiError && error.code === 'CAPTCHA_INVALID') await refreshCaptcha()
  }
}

onMounted(() => { void refreshCaptcha() })
</script>

<template>
  <main class="login-page">
    <section class="login-card" aria-labelledby="login-title">
      <div class="login-card__brand">
        <span class="login-card__mark" aria-hidden="true">N</span>
        <span>NEXUM CRAFT</span>
      </div>

      <div class="login-card__heading">
        <p class="login-card__eyebrow">PRIVATE AI CODING PLATFORM</p>
        <h1 id="login-title">登录 Nexum Craft</h1>
        <p>进入公司的私有化 AI Coding 工作台</p>
      </div>

      <form class="login-form" @submit.prevent="submit">
        <label class="field">
          <span>用户名</span>
          <ElInput
            v-model="form.username"
            name="username"
            autocomplete="username"
            placeholder="请输入用户名"
            required
          />
        </label>

        <label class="field">
          <span>密码</span>
          <ElInput
            v-model="form.password"
            name="password"
            type="password"
            autocomplete="current-password"
            placeholder="请输入密码"
            show-password
            required
          />
        </label>

        <div class="remember-me">
          <ElCheckbox v-model="form.rememberMe">记住我（7天内免登录）</ElCheckbox>
          <span>仅在受信任的设备上使用</span>
        </div>

        <label class="field">
          <span>验证码</span>
          <div class="captcha-field">
            <ElInput
              v-model="form.captchaCode"
              name="captchaCode"
              autocomplete="one-time-code"
              placeholder="请输入验证码"
              maxlength="6"
              required
            />
            <div class="captcha-preview" aria-live="polite">
              <img
                v-if="captchaImageData"
                data-testid="captcha-image"
                :src="captchaImageData"
                alt="登录验证码"
              />
              <span v-else data-testid="captcha-placeholder">验证码加载中…</span>
              <ElButton
                data-testid="captcha-refresh"
                native-type="button"
                link
                type="primary"
                :loading="isCaptchaLoading"
                :disabled="isCaptchaLoading || authStore.isSubmitting"
                @click="refreshCaptcha"
              >
                {{ isCaptchaLoading ? '加载中…' : '换一张' }}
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
          :disabled="authStore.isSubmitting"
        >
          {{ authStore.isSubmitting ? '正在验证…' : '进入工作台' }}
        </ElButton>
      </form>

      <p class="login-card__note">账号由平台管理员创建和维护</p>
    </section>
  </main>
</template>

<style lang="scss" scoped>
.login-page {
  position: relative;
  z-index: 1;
  width: min(100%, 29rem);
}

.login-card {
  padding: clamp(1.5rem, 6vw, 3rem);
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-xl);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl), var(--highlight-panel);
}

.login-card__brand {
  display: inline-flex;
  align-items: center;
  gap: 0.65rem;
  color: var(--color-text-secondary);
  font-size: 0.7rem;
  font-weight: 800;
  letter-spacing: 0.16em;
}

.login-card__mark {
  display: grid;
  width: 2rem;
  height: 2rem;
  place-items: center;
  border-radius: var(--radius-md);
  background: linear-gradient(160deg, var(--color-accent-strong), var(--color-accent));
  box-shadow: var(--highlight-panel);
  color: var(--color-on-accent);
  font-size: 1.1rem;
  font-weight: 900;
  letter-spacing: normal;
}

.login-card__heading {
  margin-top: clamp(2rem, 8vw, 3.5rem);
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
  font-size: clamp(1.8rem, 7vw, 2.55rem);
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
  margin-top: 2rem;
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
  background: linear-gradient(160deg, var(--color-accent-strong), var(--color-accent));
  box-shadow:
    0 0.6rem 1.6rem var(--color-accent-soft),
    var(--highlight-panel);
  color: var(--color-on-accent);
  font-weight: 800;
  transition: filter 160ms ease, opacity 160ms ease;
}

.login-form__submit:hover:not(:disabled) {
  background: linear-gradient(160deg, var(--color-accent-strong), var(--color-accent));
  filter: brightness(1.08);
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
