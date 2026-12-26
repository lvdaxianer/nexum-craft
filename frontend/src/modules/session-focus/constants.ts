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
