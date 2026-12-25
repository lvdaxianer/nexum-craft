import { readonly, ref } from 'vue'
import {
  getSystemNotificationPermission,
  isSystemNotificationEnabled,
  requestSystemNotificationEnable,
  setSystemNotificationEnabled,
  type SystemNotificationPermission,
} from '@/utils/system-notify'

const permission = ref<SystemNotificationPermission>(getSystemNotificationPermission())
const enabled = ref<boolean>(isSystemNotificationEnabled())

function refresh(): void {
  permission.value = getSystemNotificationPermission()
  enabled.value = isSystemNotificationEnabled()
}

export function useSystemNotification() {
  async function enable(): Promise<boolean> {
    const granted = await requestSystemNotificationEnable()
    refresh()
    return granted
  }

  function disable(): void {
    setSystemNotificationEnabled(false)
    refresh()
  }

  async function toggle(): Promise<boolean> {
    if (enabled.value && permission.value === 'granted') {
      disable()
      return false
    }
    return enable()
  }

  return {
    permission: readonly(permission),
    enabled: readonly(enabled),
    refresh,
    enable,
    disable,
    toggle,
  }
}
