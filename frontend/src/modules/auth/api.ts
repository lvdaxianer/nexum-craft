export interface LoginPayload {
  username: string
  password: string
}

export interface AuthUser {
  id: string
  name: string
  username: string
  roleName: string
  departmentName: string
}

const DEMO_USER: AuthUser = {
  id: 'user-001',
  name: '林墨',
  username: 'admin',
  roleName: '平台管理员',
  departmentName: '研发中心',
}

export async function loginRequest(payload: LoginPayload): Promise<AuthUser> {
  await new Promise((resolve) => window.setTimeout(resolve, 220))

  if (!payload.username || !payload.password) {
    throw new Error('请输入用户名和密码')
  }

  return { ...DEMO_USER, username: payload.username }
}
