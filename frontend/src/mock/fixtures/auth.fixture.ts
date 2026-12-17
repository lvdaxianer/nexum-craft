import type { AuthUser } from '@/modules/auth/api'
import { ALL_MENU_PERMISSION_CODES } from '@/modules/auth/menu-permissions'

export const demoUser: AuthUser = {
  id: 'user-001',
  name: '林墨',
  username: 'admin',
  roleName: '平台管理员',
  departmentName: '研发中心',
  roleCodes: ['platform-admin'],
  permissionCodes: [...ALL_MENU_PERMISSION_CODES],
}
