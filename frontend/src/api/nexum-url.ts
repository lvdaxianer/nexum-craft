/**
 * 将平台提供的 Nexum bridge 路径解析为 Nexum client 可接受的绝对 URL。
 *
 * @param value bridge 的绝对 URL 或当前站点下的路径
 * @param origin 浏览器当前 origin；未传入时读取 globalThis.location.origin
 * @returns 规范化后的 HTTP(S) 绝对 URL
 * @throws Error 配置为空、缺少 origin 或 URL 协议不安全时抛出稳定错误码
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function resolveNexumBaseUrl(value: string, origin = globalThis.location?.origin ?? ''): string {
  const candidate = value.trim()
  if (!candidate) {
    // 空地址无法建立受控 bridge，必须在创建 Nexum client 前快速失败。
    throw new Error('NEXUM_BRIDGE_URL_REQUIRED')
  }

  const isAbsoluteHttpUrl = /^https?:\/\//i.test(candidate)
  if (!isAbsoluteHttpUrl && (!candidate.startsWith('/') || candidate.startsWith('//'))) {
    // 仅允许当前站点路径，拒绝协议相对地址绕过平台 bridge 边界。
    throw new Error('NEXUM_BRIDGE_URL_INVALID')
  }
  if (!isAbsoluteHttpUrl && !origin.trim()) {
    // 相对路径必须依赖浏览器 origin 才能解析成绝对 URL。
    throw new Error('NEXUM_BRIDGE_ORIGIN_UNAVAILABLE')
  }

  try {
    const url = new URL(candidate, origin)
    if (url.protocol !== 'http:' && url.protocol !== 'https:') {
      // 只允许 HTTP(S)，避免将模型请求转发到浏览器不安全协议。
      throw new Error('unsupported protocol')
    }
    return url.toString().replace(/\/+$/, '')
  } catch {
    throw new Error('NEXUM_BRIDGE_URL_INVALID')
  }
}
