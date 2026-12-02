<script setup lang="ts">
import { reactive, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElInput } from 'element-plus'
import { useAuthStore } from '../stores/auth.store'

const router = useRouter()
const authStore = useAuthStore()
const form = reactive({ username: 'admin', password: '' })
const errorMessage = shallowRef('')

async function submit() {
  errorMessage.value = ''

  try {
    await authStore.login(form)
    await router.push({ name: 'dashboard' })
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '登录失败，请稍后重试'
  }
}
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
</style>
