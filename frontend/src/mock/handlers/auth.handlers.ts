import { ApiError, type ApiRequest } from '@/api/client'
import { demoUser } from '../fixtures/auth.fixture'
import type { MockRoute } from './core.handlers'

const MOCK_ACCESS_TOKEN = 'mock-access-token'
const MOCK_EXPIRES_AT = '2026-12-03T02:39:00.000Z'
const MOCK_CAPTCHA_ID = 'mock-captcha'
const MOCK_PASSWORD_PUBLIC_KEY = 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAs0LKGT/Ei1z2uLrenFCIbX7oy7E/oIIvZR8Q55LhE8GQ0kf6vxIEFSzi9rqQmsM9E01EWRmzrkM5sFvm5OGa8BQOcIkLpGF3ZA2279hB8iNb3TBva39SkD3K93MGhn7rnDoR223+NaopTSn18AL6DqA4vSt8jR25eYQsvQdhasS3fZ2mcQOntePjyADrC9NYnLinj9KoUa9hsJdtCdIifzwpNfNgZhjNte1XQGzraULudEgTGu1XEgO7niyvch26dOvplsIfkv98gC1KJl6kqWjlUG5MqvtT+j5Zvx24a9zk+LKKFzrkCVlmCdckrPq2QIfkOe8WltE3nrEq5zjRFQIDAQAB'
const MOCK_CAPTCHA_IMAGE = 'data:image/svg+xml;base64,PHN2ZyB4bWxucz0iaHR0cDovL3d3dy53My5vcmcvMjAwMC9zdmciIHdpZHRoPSIxMjAiIGhlaWdodD0iNDAiPjxyZWN0IHdpZHRoPSIxMjAiIGhlaWdodD0iNDAiIGZpbGwtPSIjZjNmNGY2Ii8+PHRleHQgeD0iNjAiIHk9IjI3IiB0ZXh0LWFuY2hvcj0ibWlkZGxlIiBmb250LXNpemU9IjE4Ij5BQkNEPC90ZXh0Pjwvc3ZnPg=='

/**
 * 处理登录请求并返回后端登录响应结构。
 * @param request 登录请求
 * @return 登录响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleLogin(request: ApiRequest) {
  const body = (request.body || {}) as { username?: string; password?: string; captchaId?: string; captchaCode?: string }
  if (!body.username || !body.password) throw new ApiError(400, 'INVALID_CREDENTIALS', '请输入用户名和密码')
  if (body.captchaId && body.captchaId !== MOCK_CAPTCHA_ID || body.captchaCode && body.captchaCode.toUpperCase() !== 'ABCD') {
    throw new ApiError(400, 'CAPTCHA_INVALID', '验证码无效或已过期')
  }
  return {
    accessToken: MOCK_ACCESS_TOKEN,
    expiresAt: MOCK_EXPIRES_AT,
    user: {
      id: 1,
      username: body.username,
      displayName: demoUser.name,
      departmentName: demoUser.departmentName,
      roleCodes: [...(demoUser.roleCodes ?? [])],
      roleNames: [demoUser.roleName],
      permissionCodes: [...demoUser.permissionCodes],
    },
  }
}

function handleCaptcha() {
  return { captchaId: MOCK_CAPTCHA_ID, imageData: MOCK_CAPTCHA_IMAGE, expiresAt: MOCK_EXPIRES_AT }
}

function handlePasswordKey() {
  return { keyId: 'mock-key', algorithm: 'RSA-OAEP-256', publicKey: MOCK_PASSWORD_PUBLIC_KEY }
}

function handleMe() {
  return { id: 1, username: demoUser.username, displayName: demoUser.name, departmentName: demoUser.departmentName, roleCodes: [...(demoUser.roleCodes ?? [])], roleNames: [demoUser.roleName], permissionCodes: [...demoUser.permissionCodes] }
}

function handleRefresh() {
  return { accessToken: MOCK_ACCESS_TOKEN, expiresAt: MOCK_EXPIRES_AT, user: handleMe() }
}

function handleLogout() {
  return undefined
}

/**
 * 创建认证 Mock 路由。
 * @return 认证 Mock 路由
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createAuthHandlers(): MockRoute[] {
  return [
    { method: 'GET', pattern: /^\/auth\/captcha$/, handler: handleCaptcha },
    { method: 'GET', pattern: /^\/auth\/password-key$/, handler: handlePasswordKey },
    { method: 'POST', pattern: /^\/auth\/login$/, handler: handleLogin },
    { method: 'POST', pattern: /^\/auth\/refresh$/, handler: handleRefresh },
    { method: 'GET', pattern: /^\/auth\/me$/, handler: handleMe },
    { method: 'POST', pattern: /^\/auth\/logout$/, handler: handleLogout },
  ]
}
