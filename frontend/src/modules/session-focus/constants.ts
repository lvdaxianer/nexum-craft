export const MONITOR_DEFAULT_PAGE = 0
export const MONITOR_PAGE_SIZE = 10
export const MONITOR_MAX_ITEMS = 10
export const MONITOR_GROUP_ACTIVE_LIMIT = 5
export const MONITOR_GROUP_RECENT_LIMIT = 5
export const MONITOR_RECENT_QUERY_LIMIT = 10
export const MONITOR_ACTIVE_STATUSES = ['WAITING_APPROVAL', 'WAITING_QUESTION', 'RUNNING'] as const
export const RECENT_OPENED_MAX_STORED = 20
export const RECENT_OPENED_STORAGE_PREFIX = 'nexum.sessionFocus.recentOpened'
export const MONITOR_POLL_INTERVAL_MS = 5000
export const MONITOR_MAX_BACKOFF_MS = 30000
export const STREAM_RETRY_COOLDOWN_MS = 15_000
export const WORKSPACE_BINDING_CACHE_TTL_MS = 60_000

// 浏览器同源 HTTP/1.1 连接预算必须优先留给当前会话和普通恢复请求。
// 后台会话状态由 5 秒监控轮询兜底；最多保留 1 条后台 SSE，避免 15 个长任务
// 场景中后台流占满浏览器连接槽位，导致当前会话的 state/messages 请求排队。
export const MAX_LIVE_SSE = 1

export const CARD_COLLAPSED_STORAGE_KEY = 'nexum.sessionFocus.cardCollapsed'
export const CARD_POSITION_STORAGE_KEY = 'nexum.sessionFocus.cardPosition'
export const CARD_DRAG_THRESHOLD_PX = 4
export const CARD_DEFAULT_OFFSET_PX = 16
export const CARD_VIEWPORT_MARGIN_PX = 8

export const PERMISSION_ALERT_DEBOUNCE_MS = 4_000
export const PERMISSION_ALERT_MIN_INTERVAL_MS = 8_000
export const PERMISSION_ALERT_MAX_BATCH_WAIT_MS = 15_000
export const PERMISSION_ALERT_NOTIFIED_HISTORY_MAX = 300
export const PERMISSION_ALERT_MAX_BATCH_ITEMS = 50
export const PERMISSION_NOTIFICATION_TAG = 'nexum-permission-confirmation'
export const PERMISSION_GATEWAY_TIMEOUT_MS = 2_500
export const PERMISSION_COMPENSATION_INTERVAL_MS = 8_000
export const PERMISSION_COMPENSATION_MAX_SESSIONS = 10
export const PERMISSION_COMPENSATION_CONCURRENCY = 2
export const PERMISSION_SESSION_ID_CACHE_TTL_MS = 60_000

// 旧版本抽屉 URL 参数键：仅用于一次性重定向到完整会话路由，应用内不再生成该参数
export const LEGACY_FOCUS_QUERY_KEY = 'focusSession'
export const WORKSPACE_TARGET_PREFIX = 'workspace:'
export const QUICK_TARGET_PREFIX = 'quick:'
export const TARGET_ID_PATTERN = /^[A-Za-z0-9][A-Za-z0-9_-]{0,127}$/

export const MONITOR_STATUS = {
  WAITING_APPROVAL: 'WAITING_APPROVAL',
  WAITING_QUESTION: 'WAITING_QUESTION',
  RUNNING: 'RUNNING',
  FAILED: 'FAILED',
  COMPLETED: 'COMPLETED',
  CANCELLED: 'CANCELLED',
  IDLE: 'IDLE',
} as const
