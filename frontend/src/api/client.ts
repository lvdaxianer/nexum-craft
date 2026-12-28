import { beginGlobalLoading } from '@/components/feedback/global-loading'

export type ApiMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'

export interface ApiRequest<TBody = unknown> {
  method: ApiMethod
  path: string
  body?: TBody
  query?: Record<string, string | number | boolean | undefined>
  headers?: Record<string, string>
  skipAuth?: boolean
  skipRefresh?: boolean
  signal?: AbortSignal
  skipGlobalLoading?: boolean
  timeoutMs?: number
}

export interface ApiTransport {
  request<TResponse>(request: ApiRequest): Promise<TResponse>
}

export type ApiErrorDetails = Record<string, unknown>

/**
 * 表示 API 层可识别的业务错误。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
    public readonly details: ApiErrorDetails = {},
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

/**
 * 统一封装页面与数据传输层之间的请求契约。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
const NOOP_STOP: () => void = () => {}

export class ApiClient {
  private accessToken: string | null = null
  private refreshHandler: (() => Promise<string | null>) | null = null
  private authenticationLostHandler: (() => void) | null = null
  private refreshPromise: Promise<string | null> | null = null

  /**
   * 使用指定传输器创建 Client。
   * @param transport API 传输器
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  constructor(private readonly transport: ApiTransport) {}

  /**
   * 设置当前内存 Access Token。
   * @param token Access Token，传入 null 表示清理
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  setAccessToken(token: string | null) {
    this.accessToken = token
  }

  /**
   * 返回当前内存 Access Token，供认证恢复流程读取。
   * @return Access Token 或 null
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  getAccessToken() {
    return this.accessToken
  }

  /**
   * 设置 401 响应使用的会话刷新处理器。
   * @param handler 刷新处理器，传入 null 表示清理
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  setRefreshHandler(handler: (() => Promise<string | null>) | null) {
    this.refreshHandler = handler
  }

  /**
   * 设置受保护请求确认会话失效后的处理器。
   * @param handler 会话失效处理器，传入 null 表示清理
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-17
   */
  setAuthenticationLostHandler(handler: (() => void) | null) {
    this.authenticationLostHandler = handler
  }

  /**
   * 通知应用当前认证会话已失效，供非统一 API 客户端复用。
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-17
   */
  notifyAuthenticationLost() {
    this.authenticationLostHandler?.()
  }

  private refreshAccessToken() {
    if (!this.refreshHandler) return Promise.resolve<string | null>(null)
    if (!this.refreshPromise) {
      this.refreshPromise = this.refreshHandler().finally(() => {
        this.refreshPromise = null
      })
    }
    return this.refreshPromise
  }

  /**
   * 为非统一 API 的受保护客户端复用单飞会话刷新。
   * @return 新 Access Token，刷新不可用时返回 null
   * @author lvdaxianer@yeah.net
   * @date 2026-12-12
   */
  async refreshForAuthenticatedRequest() {
    try {
      const accessToken = await this.refreshAccessToken()
      if (accessToken) {
        this.accessToken = accessToken
        return accessToken
      }
      this.notifyAuthenticationLost()
      return null
    } catch (error) {
      this.notifyAuthenticationLost()
      throw error
    }
  }

  /**
   * 发送统一格式请求。
   * @param request API 请求
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async request<TResponse>(request: ApiRequest, hasRetried = false): Promise<TResponse> {
    // 后台静默轮询可显式跳过全局 Loading，避免全屏遮罩周期性打断用户视线。
    const loadingSource = `${request.method} ${request.path}`
    const stopGlobalLoading = request.skipGlobalLoading
      ? NOOP_STOP
      : beginGlobalLoading(undefined, loadingSource)
    const headers = { ...request.headers }
    if (this.accessToken && !request.skipAuth) {
      headers.Authorization = `Bearer ${this.accessToken}`
    }
    const authenticatedRequest = Object.keys(headers).length > 0
      ? { ...request, headers }
      : request

    try {
      return await this.transport.request<TResponse>(authenticatedRequest)
    } catch (error) {
      if (!(error instanceof ApiError) || error.status !== 401) {
        throw error
      }

      if (request.skipAuth) throw error
      if (request.skipRefresh || hasRetried || !this.refreshHandler) {
        this.notifyAuthenticationLost()
        throw error
      }

      let accessToken: string | null
      try {
        accessToken = await this.refreshAccessToken()
      } catch {
        this.notifyAuthenticationLost()
        throw error
      }
      if (!accessToken) {
        this.notifyAuthenticationLost()
        throw error
      }
      this.accessToken = accessToken
      return await this.request<TResponse>(request, true)
    } finally {
      stopGlobalLoading()
    }
  }

  /**
   * 发送 GET 请求。
   * @param path API 路径
   * @param options 查询参数
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  get<TResponse>(path: string, options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth' | 'skipRefresh' | 'signal' | 'skipGlobalLoading' | 'timeoutMs'>) {
    return this.request<TResponse>({ method: 'GET', path, ...options })
  }

  /**
   * 发送 POST 请求。
   * @param path API 路径
   * @param body 请求体
   * @param options 查询参数
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  post<TResponse, TBody = unknown>(
    path: string,
    body?: TBody,
    options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth' | 'skipRefresh' | 'signal' | 'timeoutMs'>,
  ) {
    return this.request<TResponse>({ method: 'POST', path, body, ...options })
  }

  /**
   * 发送 PUT 请求。
   * @param path API 路径
   * @param body 请求体
   * @param options 查询参数
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  put<TResponse, TBody = unknown>(
    path: string,
    body?: TBody,
    options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth' | 'skipRefresh' | 'signal' | 'timeoutMs'>,
  ) {
    return this.request<TResponse>({ method: 'PUT', path, body, ...options })
  }

  /**
   * 发送 PATCH 请求。
   * @param path API 路径
   * @param body 请求体
   * @param options 查询参数
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  patch<TResponse, TBody = unknown>(
    path: string,
    body?: TBody,
    options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth' | 'skipRefresh' | 'signal' | 'timeoutMs'>,
  ) {
    return this.request<TResponse>({ method: 'PATCH', path, body, ...options })
  }

  /**
   * 发送 DELETE 请求。
   * @param path API 路径
   * @param options 查询参数
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  delete<TResponse>(path: string, options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth' | 'skipRefresh' | 'signal' | 'timeoutMs'>) {
    return this.request<TResponse>({ method: 'DELETE', path, ...options })
  }
}
