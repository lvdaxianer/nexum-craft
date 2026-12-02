import { reactive } from 'vue'
import { defineStore } from 'pinia'

export interface PlatformSettings {
  rootDirectory: string
  runtime: 'docker' | 'podman' | 'host'
  cpuQuota: number
  memoryQuota: number
  storageQuota: number
}

const initialSettings: PlatformSettings = {
  rootDirectory: '/data/nexum',
  runtime: 'docker',
  cpuQuota: 16,
  memoryQuota: 64,
  storageQuota: 500,
}

export const useSettingsStore = defineStore('settings', () => {
  const settings = reactive({ ...initialSettings })

  function saveSettings() {
    return new Promise<void>((resolve, reject) => {
      window.setTimeout(() => {
        if (!settings.rootDirectory.trim()) {
          reject(new Error('平台根目录不能为空'))
          return
        }
        resolve()
      }, 280)
    })
  }

  return { saveSettings, settings }
})
