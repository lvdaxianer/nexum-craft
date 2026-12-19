import { reactive } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { getPlatformSettingsRequest, updatePlatformSettingsRequest, type PlatformRuntime } from '../api'
import { translate } from '@/i18n'

export interface PlatformSettings {
  rootDirectory: string
  runtime: PlatformRuntime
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

  async function loadSettings() {
    if (!isHttpApiMode) return settings
    const remoteSettings = await getPlatformSettingsRequest()
    Object.assign(settings, remoteSettings)
    return settings
  }

  async function saveSettings() {
    const rootDirectory = settings.rootDirectory.trim()
    if (!rootDirectory) throw new Error(translate('set.rootRequired'))

    if (isHttpApiMode) {
      const savedSettings = await updatePlatformSettingsRequest({
        ...settings,
        rootDirectory,
      })
      Object.assign(settings, savedSettings)
      return settings
    }

    return new Promise<void>((resolve) => {
      window.setTimeout(() => {
        resolve()
      }, 280)
    })
  }

  return { loadSettings, saveSettings, settings }
})
