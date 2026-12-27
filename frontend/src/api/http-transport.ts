import { ApiError, type ApiRequest, type ApiTransport } from './client'
import { asApiRecord, unwrapApiSuccessResponse } from './response'
import { translate } from '@/i18n'

const DEFAULT_BASE_URL = '/api/v1'
const REQUEST_TIMEOUT_MS = 10_000
const REQUEST_TIMEOUT_STATUS = 408
const NETWORK_ERROR_STATUS = 0
const REQUEST_TIMEOUT_CODE = 'REQUEST_TIMEOUT'
const NETWORK_ERROR_CODE = 'NETWORK_ERROR'
const REQUEST_TIMEOUT_MESSAGE = translate('cp.timeout')
const NETWORK_ERROR_MESSAGE = translate('cp.network')

const isDevRuntime = import.meta.env.MODE === 'development'

/**
 * 真实 HTTP 请求执行参数。
 */
interface ExecuteRequestOptions {
  request: ApiRequest
  headers: Headers
  isMultipart: boolean
  signal: AbortSignal
}

/**
 * 开发环境下模拟网络延迟，便于观察骨架屏等加载态；生产与测试环境始终为 0。
 * @return  artificial delay in milliseconds
 */
function resolveDevDelayMs() {
  if (!isDevRuntime) return 0
  const value = Number(import.meta.env.VITE_API_DELAY_MS || 0)
  return Number.isFinite(value) && value > 0 ? value : 0
}

function buildUrl(baseUrl: string, request: ApiRequest) {
  const normalizedBase = baseUrl.replace(/\/$/, '')
  const normalizedPath = request.path.startsWith('/') ? request.path : `/${request.path}`
  const url = new URL(`${normalizedBase}${normalizedPath}`, window.location.origin)
  Object.entries(request.query ?? {}).forEach(([key, value]) => {
    if (value !== undefined) url.searchParams.set(key, String(value))
  })
  return url.toString()
}

/**
 * 生产 HTTP API 传输器，统一处理 JSON、Cookie credentials 和业务错误。
 * @param baseUrl API 前缀，例如 `/api/v1` 或 `https://backend/api/v1`
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export class HttpApiTransport implements ApiTransport {
  constructor(private readonly baseUrl = DEFAULT_BASE_URL) {}

  /**
   * 执行真实 HTTP 请求并在完成后释放请求资源。
   * @param request API 请求描述
   * @return API 响应数据
   * @author lvdaxianer@yeah.net
   * @date 2026-12-14
   */
  async request<TResponse>(request: ApiRequest) {
    const devDelayMs = resolveDevDelayMs()
    if (devDelayMs > 0) await new Promise((resolve) => window.setTimeout(resolve, devDelayMs))
    const headers = new Headers({ Accept: 'application/json', ...request.headers })
    const hasBody = request.body !== undefined
    const isMultipart = typeof FormData !== 'undefined' && request.body instanceof FormData
    if (hasBody && !isMultipart && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json')

    const abortContext = createAbortContext(request.signal, request.timeoutMs ?? REQUEST_TIMEOUT_MS)
    try {
      return await this.executeRequest<TResponse>({
        request,
        headers,
        isMultipart,
        signal: abortContext.controller.signal,
      })
    } catch (error) {
      throw normalizeTransportError(error, abortContext.didTimeout())
    } finally {
      abortContext.cleanup()
    }
  }

  /**
   * 构造请求并解析响应。
   * @param options 请求执行参数
   * @return API 响应数据
   * @author lvdaxianer@yeah.net
   * @date 2026-12-14
   */
  private async executeRequest<TResponse>({ request, headers, isMultipart, signal }: ExecuteRequestOptions) {
    const response = await fetch(buildUrl(this.baseUrl, request), {
      method: request.method,
      headers,
      credentials: 'include',
      body: serializeRequestBody(request, isMultipart),
      signal,
    })
    const payload = await readPayload(response)
    // 非 2xx 响应沿用统一服务端错误契约。
    if (!response.ok) throw createHttpError(response, payload)
    if (payload === null) return null as TResponse
    return unwrapResponse<TResponse>(response, payload)
  }
}

/**
 * 创建可区分调用方取消和内部超时的取消上下文。
 * @param signal 调用方取消信号
 * @return 取消控制器与资源清理函数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
function createAbortContext(signal: AbortSignal | undefined, timeoutMs: number) {
  const controller = new AbortController()
  let timedOut = false
  const timeoutId = setTimeout(() => {
    timedOut = true
    controller.abort()
  }, timeoutMs)
  const abortFromCaller = () => controller.abort(signal?.reason)
  if (signal?.aborted) {
    // 调用方已取消时立即同步底层请求。
    abortFromCaller()
  } else {
    // 调用方未取消时监听后续取消事件。
    signal?.addEventListener('abort', abortFromCaller, { once: true })
  }
  return {
    controller,
    didTimeout: () => timedOut,
    cleanup: () => { clearTimeout(timeoutId); signal?.removeEventListener('abort', abortFromCaller) },
  }
}

/**
 * 序列化非 multipart 请求体。
 * @param request API 请求描述
 * @param isMultipart 是否为 multipart 请求
 * @return fetch 请求体
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
function serializeRequestBody(request: ApiRequest, isMultipart: boolean) {
  // 没有请求体时保持 fetch 的默认行为。
  if (request.body === undefined) return undefined
  return isMultipart ? request.body as FormData : JSON.stringify(request.body)
}

/**
 * 将 HTTP 错误响应转换为统一 API 错误。
 * @param response HTTP 响应
 * @param payload 响应负载
 * @return 统一 API 错误
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
function createHttpError(response: Response, payload: unknown) {
  const errorPayload = asApiRecord(payload)
  const details = asApiRecord(errorPayload?.details)
  const probeMessage = typeof details?.probeMessage === 'string' ? details.probeMessage : undefined
  const errorCode = typeof errorPayload?.errorCode === 'string' ? errorPayload.errorCode : `HTTP_${response.status}`
  const message = probeMessage ?? (typeof errorPayload?.message === 'string' ? errorPayload.message : translate('cp.requestFailed'))
  return new ApiError(response.status, errorCode, message, details ?? {})
}

/**
 * 解包成功响应并将结构异常转换为统一 API 错误。
 * @param response HTTP 响应
 * @param payload 响应负载
 * @return 业务响应数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
function unwrapResponse<TResponse>(response: Response, payload: unknown) {
  try {
    return unwrapApiSuccessResponse<TResponse>(payload)
  } catch {
    throw new ApiError(response.status, 'INVALID_RESPONSE', translate('cp.invalidSuccess'))
  }
}

/**
 * 将底层 fetch 失败转换为稳定的可恢复错误。
 * @param error 原始错误
 * @param didTimeout 是否由 transport deadline 触发
 * @return 不返回，始终抛出标准化错误
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
function normalizeTransportError(error: unknown, didTimeout: boolean): never {
  // 内部 deadline 触发时返回可重试的超时错误。
  if (didTimeout) throw new ApiError(REQUEST_TIMEOUT_STATUS, REQUEST_TIMEOUT_CODE, REQUEST_TIMEOUT_MESSAGE)
  // 浏览器无法建立连接时返回用户可理解的网络错误。
  if (error instanceof TypeError) throw new ApiError(NETWORK_ERROR_STATUS, NETWORK_ERROR_CODE, NETWORK_ERROR_MESSAGE)
  throw error
}

async function readPayload(response: Response): Promise<unknown> {
  if (response.status === 204) return null
  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.includes('application/json')) return null
  return await response.json() as unknown
}
