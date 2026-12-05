import { apiClient } from '@/api'

export type PlatformRuntime = 'docker' | 'podman' | 'host'

export interface PlatformSettingsRecord {
  rootDirectory: string
  runtime: PlatformRuntime
  cpuQuota: number
  memoryQuota: number
  storageQuota: number
}

export function getPlatformSettingsRequest(): Promise<PlatformSettingsRecord> {
  return apiClient.get<PlatformSettingsRecord>('/platform/settings')
}

export function updatePlatformSettingsRequest(
  settings: PlatformSettingsRecord,
): Promise<PlatformSettingsRecord> {
  return apiClient.put<PlatformSettingsRecord, PlatformSettingsRecord>('/platform/settings', {
    ...settings,
    rootDirectory: settings.rootDirectory.trim(),
  })
}
