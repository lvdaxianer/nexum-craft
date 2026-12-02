<script setup lang="ts">
import { shallowRef } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton } from 'element-plus'
import { useSettingsStore } from '../stores/settings.store'

const store = useSettingsStore()
const { settings } = storeToRefs(store)
const isSaving = shallowRef(false)
const notice = shallowRef('')
const errorMessage = shallowRef('')

async function saveSettings() {
  if (isSaving.value) return
  isSaving.value = true
  notice.value = ''
  errorMessage.value = ''
  try {
    await store.saveSettings()
    notice.value = '保存成功，新的平台设置已生效。'
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : '保存失败，请稍后重试。'
  } finally {
    isSaving.value = false
  }
}
</script>

<template>
  <div class="settings-page">
    <section class="page-heading"><div><p class="page-heading__eyebrow">SETTINGS / PRIVATE INSTANCE</p><h1>平台设置</h1><p>配置平台根目录、工作区运行环境和统一资源配额。</p></div><span class="page-heading__scope">仅平台管理员可修改</span></section>
    <p v-if="notice" class="notice notice--success" role="status">{{ notice }}</p>
    <p v-if="errorMessage" class="notice notice--error" role="alert">{{ errorMessage }} <ElButton link type="danger" :disabled="isSaving" @click="saveSettings">重试</ElButton></p>
    <form class="settings-grid" @submit.prevent="saveSettings">
      <section class="settings-card"><div class="settings-card__heading"><span class="settings-kicker">STORAGE BOUNDARY</span><h2>平台根目录</h2><p>所有项目和工作区必须落在该路径下，路径外操作会被拒绝。</p></div><label class="field"><span>根目录路径</span><input v-model="settings.rootDirectory" required placeholder="/data/nexum" /><small>建议使用独立磁盘，并为平台服务账号授予最小权限。</small></label></section>
      <section class="settings-card"><div class="settings-card__heading"><span class="settings-kicker">EXECUTION RUNTIME</span><h2>运行环境</h2><p>决定工作区终端和 Agent 工具的执行隔离方式。</p></div><label class="field"><span>默认运行时</span><select v-model="settings.runtime"><option value="docker">Docker 容器</option><option value="podman">Podman 容器</option><option value="host">宿主机进程（受限）</option></select></label><div class="runtime-note"><span class="runtime-dot"></span><span>运行时健康检查通过 · 最近检查 2 分钟前</span></div></section>
      <section class="settings-card settings-card--wide"><div class="settings-card__heading"><span class="settings-kicker">RESOURCE QUOTA</span><h2>资源配额</h2><p>配额作用于每个工作区，避免单个项目占用平台全部资源。</p></div><div class="quota-grid"><label class="field"><span>CPU 核心数</span><input v-model.number="settings.cpuQuota" type="number" min="1" max="256" /><small>核</small></label><label class="field"><span>内存上限</span><input v-model.number="settings.memoryQuota" type="number" min="1" max="1024" /><small>GB</small></label><label class="field"><span>存储上限</span><input v-model.number="settings.storageQuota" type="number" min="1" max="10000" /><small>GB</small></label></div></section>
      <div class="form-actions"><span>修改会记录到审计日志。</span><ElButton type="primary" native-type="submit" :loading="isSaving" :disabled="isSaving">{{ isSaving ? '保存中…' : '保存平台设置' }}</ElButton></div>
    </form>
  </div>
</template>

<style lang="scss" scoped>
.settings-page { display: grid; gap: 1.25rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(2rem, 5vw, 3.25rem); letter-spacing: -0.07em; }
.page-heading p:last-child { margin: 0.7rem 0 0; color: var(--color-text-secondary); line-height: 1.6; }
.page-heading__scope { color: var(--color-text-muted); font-size: 0.7rem; }
.notice { margin: 0; padding: 0.7rem 0.8rem; border-radius: var(--radius-sm); font-size: 0.74rem; }
.notice--success { border: 1px solid rgba(110, 231, 183, 0.25); background: rgba(110, 231, 183, 0.08); color: var(--color-accent); }
.notice--error { border: 1px solid rgba(251, 113, 133, 0.28); background: rgba(251, 113, 133, 0.08); color: var(--color-danger); }
.notice :deep(.el-button) { margin-left: 0.5rem; font-weight: 800; text-decoration: underline; }
.settings-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.85rem; }
.settings-card { min-width: 0; padding: 1.2rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: rgba(17, 24, 39, 0.72); }
.settings-card--wide { grid-column: 1 / -1; }
.settings-card__heading { margin-bottom: 1.2rem; }
.settings-kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.settings-card h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1rem; }
.settings-card__heading p { margin: 0.45rem 0 0; color: var(--color-text-secondary); font-size: 0.75rem; line-height: 1.6; }
.field { display: grid; gap: 0.4rem; color: var(--color-text-secondary); font-size: 0.75rem; font-weight: 700; }
.field input, .field select { width: 100%; min-height: 2.55rem; padding: 0.65rem 0.75rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-md); background: rgba(15, 23, 42, 0.75); color: var(--color-text-primary); }
.field input:focus, .field select:focus { border-color: var(--color-accent); outline: none; }
.field small { color: var(--color-text-muted); font-size: 0.66rem; font-weight: 400; }
.runtime-note { display: flex; align-items: center; gap: 0.45rem; margin-top: 1rem; color: var(--color-text-muted); font-size: 0.68rem; }
.runtime-dot { width: 0.45rem; height: 0.45rem; border-radius: 50%; background: var(--color-accent); }
.quota-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 0.75rem; }
.form-actions { display: flex; grid-column: 1 / -1; align-items: center; justify-content: space-between; gap: 1rem; color: var(--color-text-muted); font-size: 0.7rem; }
.form-actions :deep(.el-button) { min-height: 2.55rem; border: 0; border-radius: var(--radius-md); background: var(--color-accent); color: #0b1120; font-size: 0.75rem; font-weight: 800; }
.form-actions :deep(.el-button:disabled) { cursor: wait; opacity: 0.6; }
@media (max-width: 56rem) { .settings-grid { grid-template-columns: 1fr; } .settings-card--wide, .form-actions { grid-column: auto; } }
@media (max-width: 40rem) { .page-heading { align-items: stretch; flex-direction: column; } .quota-grid { grid-template-columns: 1fr; } .form-actions { align-items: stretch; flex-direction: column; } .form-actions :deep(.el-button) { width: 100%; } }
</style>
