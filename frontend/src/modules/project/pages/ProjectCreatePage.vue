<script setup lang="ts">
import { reactive, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { useProjectStore, type ProjectType } from '../stores/project.store'

const router = useRouter()
const store = useProjectStore()
const selectedType = shallowRef<ProjectType>('git')
const isSubmitting = shallowRef(false)
const errorMessage = shallowRef('')
const form = reactive({ name: '', description: '', source: '' })

const typeOptions: Array<{ type: ProjectType; label: string; detail: string }> = [
  { type: 'git', label: 'Git 仓库', detail: '从远程仓库 Clone 代码' },
  { type: 'folder', label: '普通文件夹', detail: '使用服务器上的已有目录' },
  { type: 'blank', label: '空白探索', detail: '创建一个全新的实验目录' },
]

async function submit() {
  if (!form.name.trim()) return
  isSubmitting.value = true
  errorMessage.value = ''

  try {
    const project = await store.createProject({
      name: form.name.trim(),
      description: form.description.trim() || '暂无项目描述',
      type: selectedType.value,
      source: form.source.trim() || (selectedType.value === 'blank' ? '空白目录' : '待配置'),
    })
    await router.push(`/projects/${project.id}`)
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '项目创建失败，请重试。'
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <div class="project-create-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">PROJECTS / NEW SOURCE</p>
        <h1>新建项目</h1>
        <p>先选择代码来源，再决定项目下如何创建工作区。</p>
      </div>
      <RouterLink class="page-heading__back" to="/projects">返回项目列表</RouterLink>
    </section>

    <form class="create-layout" @submit.prevent="submit">
      <section class="surface-panel" aria-labelledby="source-title">
        <div class="surface-panel__heading">
          <div>
            <p class="surface-panel__eyebrow">SOURCE TYPE</p>
            <h2 id="source-title">项目来源</h2>
          </div>
        </div>
        <div class="type-grid">
          <button
            v-for="option in typeOptions"
            :key="option.type"
            class="type-option"
            :class="{ 'type-option--active': selectedType === option.type }"
            type="button"
            :data-type="option.type"
            @click="selectedType = option.type"
          >
            <span class="type-option__radio" aria-hidden="true"></span>
            <strong>{{ option.label }}</strong>
            <span>{{ option.detail }}</span>
          </button>
        </div>
      </section>

      <section class="surface-panel" aria-labelledby="detail-title">
        <div class="surface-panel__heading">
          <div>
            <p class="surface-panel__eyebrow">PROJECT DETAILS</p>
            <h2 id="detail-title">项目资料</h2>
          </div>
        </div>
        <div class="form-fields">
          <label class="field">
            <span>项目名称</span>
            <input v-model="form.name" required placeholder="例如：订单服务重构" />
          </label>
          <label class="field">
            <span>项目描述</span>
            <textarea v-model="form.description" rows="4" placeholder="描述这个项目的用途和边界"></textarea>
          </label>
          <label v-if="selectedType === 'git'" class="field">
            <span>远程 Git 仓库地址</span>
            <input v-model="form.source" required placeholder="https://git.example.com/group/repository.git" />
          </label>
          <label v-else-if="selectedType === 'folder'" class="field">
            <span>项目目录名称</span>
            <input v-model="form.source" required placeholder="例如：payment-exploration" />
          </label>
          <p v-else class="field-hint">系统会在配置的根目录下创建一个新的空白项目目录。</p>
        </div>
        <div class="form-actions">
          <RouterLink class="form-actions__cancel" to="/projects">取消</RouterLink>
          <button class="form-actions__submit" type="submit" :disabled="isSubmitting">
            {{ isSubmitting ? '正在创建…' : '创建项目' }}
          </button>
        </div>
        <p v-if="errorMessage" class="form-error" role="alert">{{ errorMessage }} 当前输入已保留，请重试。</p>
      </section>
    </form>
  </div>
</template>

<style lang="scss" scoped>
.project-create-page {
  display: grid;
  gap: 1.25rem;
}

.page-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
}

.page-heading__eyebrow,
.surface-panel__eyebrow {
  margin: 0 0 0.6rem;
  color: var(--color-accent);
  font-size: 0.67rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.page-heading h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(2rem, 5vw, 3.25rem);
  letter-spacing: -0.07em;
}

.page-heading p:last-child {
  margin: 0.7rem 0 0;
  color: var(--color-text-secondary);
}

.page-heading__back,
.form-actions__cancel {
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  text-decoration: none;
}

.create-layout {
  display: grid;
  grid-template-columns: minmax(17rem, 0.8fr) minmax(0, 1.2fr);
  gap: 1rem;
}

.surface-panel {
  min-width: 0;
  padding: clamp(1rem, 2.5vw, 1.35rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: rgba(17, 24, 39, 0.72);
}

.surface-panel__heading {
  margin-bottom: 1rem;
}

.surface-panel h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1rem;
}

.type-grid,
.form-fields {
  display: grid;
  gap: 0.65rem;
}

.type-option {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 0.15rem 0.65rem;
  padding: 0.9rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  text-align: left;
}

.type-option:hover,
.type-option--active {
  border-color: rgba(110, 231, 183, 0.38);
  background: rgba(110, 231, 183, 0.08);
}

.type-option__radio {
  grid-row: span 2;
  align-self: center;
  width: 0.8rem;
  height: 0.8rem;
  border: 1px solid var(--color-text-muted);
  border-radius: 50%;
}

.type-option--active .type-option__radio {
  border: 0.25rem solid var(--color-accent);
}

.type-option strong {
  color: var(--color-text-primary);
  font-size: 0.82rem;
}

.type-option > span:last-child {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.field {
  display: grid;
  gap: 0.4rem;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  font-weight: 700;
}

.field input,
.field textarea {
  width: 100%;
  padding: 0.75rem 0.8rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  background: rgba(15, 23, 42, 0.72);
  color: var(--color-text-primary);
  resize: vertical;
}

.field input:focus,
.field textarea:focus {
  border-color: var(--color-accent);
  outline: none;
}

.field-hint {
  margin: 0;
  padding: 0.8rem;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  color: var(--color-text-muted);
  font-size: 0.78rem;
  line-height: 1.6;
}

.form-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 1rem;
  margin-top: 1.25rem;
}

.form-error { margin: 0.85rem 0 0; color: var(--color-danger); font-size: 0.74rem; line-height: 1.5; }

.form-actions__submit {
  min-height: 2.55rem;
  padding: 0 0.9rem;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--color-accent);
  color: #0b1120;
  cursor: pointer;
  font-weight: 800;
}

.form-actions__submit:disabled {
  cursor: wait;
  opacity: 0.6;
}

@media (max-width: 56rem) {
  .create-layout {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 40rem) {
  .page-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .page-heading__back {
    align-self: flex-start;
  }
}
</style>
