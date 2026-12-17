import type { AuthUser } from '@/modules/auth/api'
import { ALL_MENU_PERMISSION_CODES } from '@/modules/auth/menu-permissions'

export const demoUser: AuthUser = {
  id: 'user-001',
  name: '平台管理员',
  username: 'admin',
  roleName: '平台管理员',
  departmentName: 'lvdaxianer',
  roleCodes: ['platform-admin'],
  permissionCodes: [...ALL_MENU_PERMISSION_CODES],
}
