export type ApiMethod = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'

export interface ApiRequest<TBody = unknown> {
  method: ApiMethod
  path: string
  body?: TBody
  query?: Record<string, string | number | boolean | undefined>
  headers?: Record<string, string>
  skipAuth?: boolean
}

export interface ApiTransport {
  request<TResponse>(request: ApiRequest): Promise<TResponse>
}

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
export class ApiClient {
  private accessToken: string | null = null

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
   * 发送统一格式请求。
   * @param request API 请求
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  request<TResponse>(request: ApiRequest) {
    const headers = { ...request.headers }
    if (this.accessToken && !request.skipAuth) {
      headers.Authorization = `Bearer ${this.accessToken}`
    }
    const authenticatedRequest = Object.keys(headers).length > 0
      ? { ...request, headers }
      : request
    return this.transport.request<TResponse>(authenticatedRequest)
  }

  /**
   * 发送 GET 请求。
   * @param path API 路径
   * @param options 查询参数
   * @return API 响应 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  get<TResponse>(path: string, options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth'>) {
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
    options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth'>,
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
    options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth'>,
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
    options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth'>,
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
  delete<TResponse>(path: string, options?: Pick<ApiRequest, 'query' | 'headers' | 'skipAuth'>) {
    return this.request<TResponse>({ method: 'DELETE', path, ...options })
  }
}
