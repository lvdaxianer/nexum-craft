<script setup lang="ts">
import { reactive, watch } from 'vue'

interface Props {
  open: boolean
  workspaceName: string
  submitting: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; confirm: [name: string] }>()
const form = reactive({ name: '' })

watch(
  () => props.open,
  (open) => {
    if (open) form.name = `${props.workspaceName} 副本`
  },
)

function confirm() {
  if (form.name.trim()) emit('confirm', form.name.trim())
}
</script>

<template>
  <div v-if="open" class="dialog-layer" role="presentation" @click.self="emit('close')">
    <section class="clone-dialog" role="dialog" aria-modal="true" aria-labelledby="clone-title">
      <div class="clone-dialog__heading">
        <div>
          <p>WORKSPACE FORK</p>
          <h2 id="clone-title">克隆工作区</h2>
        </div>
        <button type="button" aria-label="关闭克隆对话框" @click="emit('close')">×</button>
      </div>
      <p class="clone-dialog__description">将复制代码、资源、标签和配置，创建一个完全独立的新工作区。</p>
      <label class="clone-dialog__field">
        <span>新工作区名称</span>
        <input v-model="form.name" autofocus />
      </label>
      <div class="clone-dialog__actions">
        <button type="button" @click="emit('close')">取消</button>
        <button type="button" :disabled="submitting" @click="confirm">{{ submitting ? '正在克隆…' : '确认克隆' }}</button>
      </div>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.dialog-layer {
  position: fixed;
  z-index: 40;
  inset: 0;
  display: grid;
  place-items: center;
  padding: 1rem;
  background: rgba(2, 6, 23, 0.72);
}

.clone-dialog {
  width: min(100%, 31rem);
  padding: 1.35rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-lg);
  background: #111827;
  box-shadow: var(--shadow-xl);
}

.clone-dialog__heading,
.clone-dialog__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.clone-dialog__heading p {
  margin: 0 0 0.45rem;
  color: var(--color-accent);
  font-size: 0.65rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.clone-dialog h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.25rem;
}

.clone-dialog__heading > button {
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 1.4rem;
}

.clone-dialog__description {
  margin: 1rem 0 1.25rem;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.6;
}

.clone-dialog__field {
  display: grid;
  gap: 0.45rem;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  font-weight: 700;
}

.clone-dialog__field input {
  min-height: 2.7rem;
  padding: 0.65rem 0.75rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  background: rgba(15, 23, 42, 0.78);
  color: var(--color-text-primary);
}

.clone-dialog__actions {
  justify-content: flex-end;
  margin-top: 1.4rem;
}

.clone-dialog__actions button {
  min-height: 2.45rem;
  padding: 0 0.85rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
}

.clone-dialog__actions button:last-child {
  border-color: transparent;
  background: var(--color-accent);
  color: #0b1120;
  font-weight: 800;
}

.clone-dialog__actions button:disabled {
  cursor: wait;
  opacity: 0.6;
}
</style>
