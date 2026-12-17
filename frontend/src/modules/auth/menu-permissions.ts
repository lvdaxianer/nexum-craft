export const MENU_PERMISSION = {
  DASHBOARD: 'menu:dashboard',
  PROJECTS: 'menu:projects',
  SESSIONS: 'menu:sessions',
  DEPARTMENTS: 'menu:organization:departments',
  USERS: 'menu:organization:users',
  ROLES: 'menu:organization:roles',
  SKILLS: 'menu:marketplace:skill',
  MCP: 'menu:marketplace:mcp',
  MODELS: 'menu:marketplace:model',
  PROMPTS: 'menu:marketplace:prompt',
  SCENARIO_TEMPLATES: 'menu:marketplace:scenario-template',
  AUDIT_LOGS: 'menu:audit:logs',
  TOKEN_USAGE: 'menu:audit:token-usage',
  SETTINGS: 'menu:settings',
} as const

export type MenuPermissionCode = typeof MENU_PERMISSION[keyof typeof MENU_PERMISSION]

export const ALL_MENU_PERMISSION_CODES: MenuPermissionCode[] = Object.values(MENU_PERMISSION)
