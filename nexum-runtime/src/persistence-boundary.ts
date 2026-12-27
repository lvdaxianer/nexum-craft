export type PersistenceBoundaryInput = {
  runtimeDatabaseUrl: string
  platformDatabaseUrl?: string
}

type DatabaseIdentity = {
  host: string
  port: string
  database: string
}

/**
 * 验证 Runtime 与平台是否选择同一个 PostgreSQL 数据库。
 * 只比较连接身份，不比较凭据，避免错误信息泄露密码。
 *
 * @param input Runtime 与平台数据库 URL
 * @author lvdaxianer@yeah.net
 */
export function assertPersistenceBoundary(input: PersistenceBoundaryInput): void {
  const platformDatabaseUrl = input.platformDatabaseUrl?.trim()
  if (!platformDatabaseUrl) return

  const runtime = databaseIdentity(input.runtimeDatabaseUrl, "NEXUM_DATABASE_URL")
  const platform = databaseIdentity(platformDatabaseUrl, "NEXUM_PLATFORM_DATABASE_URL")
  if (runtime.host !== platform.host || runtime.port !== platform.port || runtime.database !== platform.database) {
    throw new Error("NEXUM_DATABASE_URL 与平台数据库不一致，请检查数据库配置后重启 Runtime")
  }
}

/**
 * 提取 PostgreSQL URL 中不包含凭据的连接身份。
 *
 * @param value 待解析的数据库 URL
 * @param variableName 错误信息中使用的环境变量名
 * @returns 主机、端口和数据库名
 * @author lvdaxianer@yeah.net
 */
function databaseIdentity(value: string, variableName: string): DatabaseIdentity {
  const trimmed = value.trim().replace(/^jdbc:/i, "")
  try {
    const url = new URL(trimmed)
    const database = decodeURIComponent(url.pathname.replace(/^\//, "")).trim()
    if (!database) throw new Error("database is missing")
    return {
      host: normalizeHost(url.hostname),
      port: url.port || "5432",
      database,
    }
  } catch {
    throw new Error(`${variableName} 必须是有效的 PostgreSQL URL`)
  }
}

/**
 * 将本地 PostgreSQL 常见的回环主机名归一化。
 *
 * @param host 原始主机名
 * @returns 用于比较的主机名
 * @author lvdaxianer@yeah.net
 */
function normalizeHost(host: string): string {
  const normalized = host.toLowerCase()
  return normalized === "localhost" ? "127.0.0.1" : normalized
}
