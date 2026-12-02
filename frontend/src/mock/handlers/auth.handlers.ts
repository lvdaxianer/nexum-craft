import { ApiError, type ApiRequest } from '@/api/client'
import { demoUser } from '../fixtures/auth.fixture'
import type { MockRoute } from './core.handlers'

const MOCK_ACCESS_TOKEN = 'mock-access-token'
const MOCK_EXPIRES_AT = '2026-12-03T02:39:00.000Z'

/**
 * 处理登录请求并返回后端登录响应结构。
 * @param request 登录请求
 * @return 登录响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleLogin(request: ApiRequest) {
  const body = (request.body || {}) as { username?: string; password?: string }
  if (!body.username || !body.password) throw new ApiError(400, 'INVALID_CREDENTIALS', '请输入用户名和密码')
  return {
    accessToken: MOCK_ACCESS_TOKEN,
    expiresAt: MOCK_EXPIRES_AT,
    user: {
      id: 1,
      username: body.username,
      displayName: demoUser.name,
      departmentName: demoUser.departmentName,
      roleNames: [demoUser.roleName],
    },
  }
}

/**
 * 创建认证 Mock 路由。
 * @return 认证 Mock 路由
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createAuthHandlers(): MockRoute[] {
  return [{ method: 'POST', pattern: /^\/auth\/login$/, handler: handleLogin }]
}
