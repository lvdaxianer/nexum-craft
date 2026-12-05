<script setup lang="ts">
import { computed, onMounted, reactive, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElInput } from 'element-plus'
import { listModelsRequest } from '@/modules/marketplace/api'
import type { ModelRecord } from '@/modules/marketplace/stores/marketplace.store'
import { useProjectStore, type ProjectType } from '../stores/project.store'

const router = useRouter()
const store = useProjectStore()
const selectedType = shallowRef<ProjectType>('git')
const isSubmitting = shallowRef(false)
const errorMessage = shallowRef('')
const modelLoading = shallowRef(false)
const modelError = shallowRef('')
const models = shallowRef<ModelRecord[]>([])
const form = reactive({ name: '', description: '', source: '', textModelId: '', multimodalModelId: '' })

const textModels = computed(() => models.value.filter((model) => model.type === 'text-generation' && model.enabled))
const multimodalModels = computed(() => models.value.filter((model) => model.type === 'multimodal' && model.enabled))
const canSubmit = computed(() => Boolean(
  form.name.trim()
  && (selectedType.value === 'blank' || form.source.trim())
  && form.textModelId
  && form.multimodalModelId,
))

const typeOptions: Array<{ type: ProjectType; label: string; detail: string }> = [
  { type: 'git', label: 'Git 仓库', detail: '从远程仓库 Clone 代码' },
  { type: 'folder', label: '普通文件夹', detail: '使用服务器上的已有目录' },
  { type: 'blank', label: '空白探索', detail: '创建一个全新的实验目录' },
]

async function loadModels() {
  modelLoading.value = true
  modelError.value = ''
  try {
    const result = await listModelsRequest({ enabled: true })
    models.value = result.items
  } catch (error) {
    modelError.value = error instanceof Error ? error.message : '模型加载失败，请重试。'
  } finally {
    modelLoading.value = false
  }
}

onMounted(() => { void loadModels() })

async function submit() {
  if (!canSubmit.value) {
    errorMessage.value = '请填写项目名称、来源并选择文本生成模型和多模态模型。'
    return
  }
  isSubmitting.value = true
  errorMessage.value = ''

  try {
    const project = await store.createProject({
      name: form.name.trim(),
      description: form.description.trim() || '暂无项目描述',
      type: selectedType.value,
      source: form.source.trim() || '空白目录',
      textModelId: form.textModelId,
      multimodalModelId: form.multimodalModelId,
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
            <ElInput data-testid="project-name-input" v-model="form.name" required placeholder="例如：订单服务重构" />
          </label>
          <label class="field">
            <span>项目描述</span>
            <ElInput v-model="form.description" type="textarea" :rows="4" placeholder="描述这个项目的用途和边界" />
          </label>
          <label class="field">
            <span>文本生成模型 <em>必选</em></span>
            <select
              v-model="form.textModelId"
              data-testid="text-model-select"
              :disabled="modelLoading || textModels.length === 0"
            >
              <option value="">请选择文本生成模型</option>
              <option v-for="model in textModels" :key="model.id" :value="model.id">
                {{ model.name }}（{{ model.model }}）
              </option>
            </select>
          </label>
          <label class="field">
            <span>多模态模型 <em>必选</em></span>
            <select
              v-model="form.multimodalModelId"
              data-testid="multimodal-model-select"
              :disabled="modelLoading || multimodalModels.length === 0"
            >
              <option value="">请选择多模态模型</option>
              <option v-for="model in multimodalModels" :key="model.id" :value="model.id">
                {{ model.name }}（{{ model.model }}）
              </option>
            </select>
          </label>
          <p v-if="modelLoading" class="field-hint">正在加载平台可用模型…</p>
          <p v-else-if="modelError" class="form-error" role="alert">{{ modelError }} 可重试后继续，当前输入已保留。</p>
          <p v-else-if="textModels.length === 0 || multimodalModels.length === 0" class="field-hint">平台需要同时配置启用的文本生成模型和多模态模型。</p>
          <label v-if="selectedType !== 'blank'" class="field">
            <span>{{ selectedType === 'git' ? '远程 Git 仓库地址' : '项目目录名称' }}</span>
            <ElInput
              v-model="form.source"
              data-testid="project-source-input"
              required
              :placeholder="selectedType === 'git' ? 'https://git.example.com/group/repository.git' : '例如：payment-exploration'"
            />
          </label>
          <p v-if="selectedType === 'blank'" class="field-hint">系统会在配置的根目录下创建一个新的空白项目目录。</p>
        </div>
        <div class="form-actions">
          <RouterLink class="form-actions__cancel" to="/projects">取消</RouterLink>
          <ElButton data-testid="project-submit" class="form-actions__submit" type="primary" native-type="submit" :loading="isSubmitting" :disabled="isSubmitting || !canSubmit">
            {{ isSubmitting ? '正在创建…' : '创建项目' }}
          </ElButton>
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
  font-size: clamp(1.55rem, 3.5vw, 2.1rem);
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
  padding: clamp(0.85rem, 2vw, 1.1rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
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
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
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

.field :deep(.el-input__wrapper),
.field :deep(.el-textarea__inner) {
  background: var(--color-surface-inset);
}

.field select {
  min-height: 2.35rem;
  padding: 0 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
  color: var(--color-text-primary);
  font: inherit;
}

.field select:focus {
  outline: 2px solid var(--color-accent-line);
  outline-offset: 1px;
}

.field select:disabled {
  cursor: wait;
  opacity: 0.65;
}

.field em {
  color: var(--color-danger);
  font-size: 0.68rem;
  font-style: normal;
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
  color: var(--color-on-accent);
  font-weight: 800;
}

.form-actions__submit:hover:not(:disabled) {
  background: var(--color-accent-strong);
  color: var(--color-on-accent);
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
