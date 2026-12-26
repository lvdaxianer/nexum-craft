export const MONITOR_DEFAULT_PAGE = 0
export const MONITOR_PAGE_SIZE = 10
export const MONITOR_MAX_ITEMS = 10
export const MONITOR_POLL_INTERVAL_MS = 5000
export const MONITOR_MAX_BACKOFF_MS = 30000

export const DEFAULT_CHAT_CACHE_LIMIT = 10
export const MIN_CHAT_CACHE_LIMIT = 2
export const MAX_CHAT_CACHE_LIMIT = 20
export const HOT_CACHE_SIZE = 2
export const MAX_LIVE_SSE = 4

export const CHAT_CACHE_LIMIT_STORAGE_KEY = 'nexum.sessionFocus.cacheLimit'
export const CARD_COLLAPSED_STORAGE_KEY = 'nexum.sessionFocus.cardCollapsed'

export const FOCUS_QUERY_PARAM = 'focusSession'
export const WORKSPACE_TARGET_PREFIX = 'workspace:'
export const QUICK_TARGET_PREFIX = 'quick:'
export const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

export const MONITOR_STATUS = {
  WAITING_APPROVAL: 'WAITING_APPROVAL',
  WAITING_QUESTION: 'WAITING_QUESTION',
  RUNNING: 'RUNNING',
  FAILED: 'FAILED',
  COMPLETED: 'COMPLETED',
  CANCELLED: 'CANCELLED',
  IDLE: 'IDLE',
} as const
