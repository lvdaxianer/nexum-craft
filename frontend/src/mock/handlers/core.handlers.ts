import { ApiError, type ApiRequest } from '@/api/client'
import { matchesMaterialKind } from '@/modules/project-material/utils/material-kind'
import type { CodingFile } from '@/modules/coding/api'
import type { ProjectRecord } from '@/modules/project/stores/project.store'
import type { WorkspaceRecord, WorkspaceSnapshot, WorkspaceTask } from '@/modules/workspace/stores/workspace.store'
import type { WorkspaceDiffContentResponse, WorkspaceDiffFile, WorkspaceMaterialRecord, WorkspaceMaterialUploadResponse, WorkspaceSyncScope, WorkspaceSyncStatusRecord, WorkspaceVersionDetailResponse, WorkspaceVersionFile, WorkspaceVersionListResponse, WorkspaceVersionRestoreResponse, WorkspaceVersionSummary } from '@/modules/workspace/api'
import type { DashboardActivity, DashboardProject } from '@/modules/dashboard/stores/dashboard.store'
import type { Department, OrganizationRole, OrganizationUser } from '@/modules/organization/stores/organization.store'
import type { ModelFormValues, ModelRecord, ModelType } from '@/modules/marketplace/stores/marketplace.store'
import type { SkillResource } from '@/modules/marketplace/skill.types'
import type { PlatformSettingsRecord } from '@/modules/settings/api'
import { PROJECT_DESCRIPTION_MAX_LENGTH, PROJECT_NAME_MAX_LENGTH } from '@/modules/project/constants'
import { deriveRepositoryDirectory } from '@/modules/project/repository-config'
import { codingFilesByWorkspace, diffFixtures, terminalFixtures } from '../fixtures/coding.fixture'
import { dashboardActivityFixtures, dashboardProjectFixtures, dashboardStatsFixture } from '../fixtures/dashboard.fixture'
import { organizationDepartmentFixtures, organizationRoleFixtures, organizationUserFixtures } from '../fixtures/organization.fixture'
import { projectFixtures } from '../fixtures/project.fixture'
import { workspaceFixtures, workspaceSnapshotFixtures } from '../fixtures/workspace.fixture'
import { mcpFixtures, modelFixtures } from '../fixtures/marketplace.fixture'
import { createDashboardHandlers } from './dashboard.handlers'
import { createOrganizationHandlers } from './organization.handlers'
import { createAuthHandlers } from './auth.handlers'
import { createSessionMonitorHandlers } from './session-monitor.handlers'
import { createAuditHandlers } from './audit.handlers'
import { paginate } from './pagination'
import type { McpResource } from '@/modules/marketplace/mcp.types'
const PROJECT_PATH = /^\/projects$/
const PROJECT_OPTIONS_PATH = /^\/projects\/options$/
const PROJECT_SUMMARY_PATH = /^\/projects\/summary$/
const PROJECT_ID_PATH = /^\/projects\/([^/]+)$/
const PROJECT_METADATA_PATH = /^\/projects\/([^/]+)\/metadata$/
const PROJECT_PROVISION_PATH = /^\/projects\/provision$/
const PROJECT_ARCHIVE_PATH = /^\/projects\/([^/]+)\/(archive|restore)$/
const PROJECT_MATERIALS_PATH = /^\/projects\/([^/]+)\/materials$/
const PROJECT_MATERIAL_ID_PATH = /^\/projects\/([^/]+)\/materials\/([^/]+)$/
const PROJECT_MATERIAL_LIFECYCLE_PATH = /^\/projects\/([^/]+)\/materials\/([^/]+)\/(deprecate|restore)$/
const WORKSPACE_PATH = /^\/workspaces$/
const WORKSPACE_ID_PATH = /^\/workspaces\/([^/]+)$/
const RENAME_PATH = /^\/workspaces\/([^/]+)\/name$/
const BRANCHES_PATH = /^\/workspaces\/([^/]+)\/branches$/
const SESSION_PATH = /^\/workspaces\/([^/]+)\/session$/
const SESSION_ARCHIVE_PATH = /^\/workspaces\/([^/]+)\/session\/(archive|restore)$/
const WORKSPACE_PERSONAL_SKILL_SYNC_PATH = /^\/workspaces\/([^/]+)\/session\/personal-skills\/sync$/
const CLONE_PATH = /^\/workspaces\/([^/]+)\/clone$/
const ARCHIVE_PATH = /^\/workspaces\/([^/]+)\/(archive|restore)$/
const MATERIALS_PATH = /^\/workspaces\/([^/]+)\/materials$/
const TASK_ACTION_PATH = /^\/workspaces\/([^/]+)\/tasks\/([^/]+)\/(cancel|retry)$/
const SNAPSHOT_PATH = /^\/workspaces\/([^/]+)\/snapshots$/
const RESTORE_PATH = /^\/workspaces\/([^/]+)\/snapshots\/([^/]+)\/restore$/
const SYNC_STATUS_PATH = /^\/workspaces\/([^/]+)\/sync-status$/
const SYNC_RETRY_PATH = /^\/workspaces\/([^/]+)\/sync-retry$/
const VERSION_PATH = /^\/workspaces\/([^/]+)\/versions$/
const VERSION_DETAIL_PATH = /^\/workspaces\/([^/]+)\/versions\/([^/]+)$/
const VERSION_RESTORE_PATH = /^\/workspaces\/([^/]+)\/versions\/([^/]+)\/restore$/
const DIFF_PATH = /^\/workspaces\/([^/]+)\/diff$/
const DIFF_FILE_PATH = /^\/workspaces\/([^/]+)\/diff\/file$/
const CODING_PATH = /^\/workspaces\/([^/]+)\/coding$/
const TERMINAL_PATH = /^\/workspaces\/([^/]+)\/terminal$/
const TERMINAL_EXEC_PATH = /^\/workspaces\/([^/]+)\/terminal\/exec$/
const FILE_PATH = /^\/workspaces\/([^/]+)\/files\/([^/]+)$/
const MODEL_PATH = /^\/models$/
const MODEL_ID_PATH = /^\/models\/([^/]+)$/
const MODEL_ENABLED_PATH = /^\/models\/([^/]+)\/enabled$/
const MODEL_PROBE_PATH = /^\/models\/([^/]+)\/probe$/
const MCP_PATH = /^\/mcps$/
const MCP_ID_PATH = /^\/mcps\/([^/]+)$/
const MCP_REVIEW_PATH = /^\/mcps\/([^/]+)\/review$/
const MCP_ENABLED_PATH = /^\/mcps\/([^/]+)\/enabled$/
const PLATFORM_ROOT_STATUS_PATH = /^\/platform\/root-status$/
const PLATFORM_SETTINGS_PATH = /^\/platform\/settings$/
const QUICK_SESSION_PATH = /^\/sessions$/
const QUICK_SESSION_ID_PATH = /^\/sessions\/([^/]+)$/
const QUICK_SESSION_ARCHIVE_PATH = /^\/sessions\/([^/]+)\/archive$/
const QUICK_SESSION_RESTORE_PATH = /^\/sessions\/([^/]+)\/restore$/
const QUICK_SESSION_FORK_PATH = /^\/sessions\/([^/]+)\/fork$/
const PERSONAL_SKILLS_PATH = /^\/skills\/mine$/
const PERSONAL_SKILL_ID_PATH = /^\/skills\/mine\/([^/]+)$/
const PERSONAL_SKILL_SYNC_PATH = /^\/sessions\/([^/]+)\/personal-skills\/sync$/
const SESSION_TAG_PATH = /^\/session-tags$/
const SESSION_TAG_ID_PATH = /^\/session-tags\/([^/]+)$/
const SESSION_TAG_ATTACH_PATH = /^\/session-tags\/sessions\/([^/]+)\/tags\/([^/]+)$/
const QUICK_SESSION_DEFAULT_PAGE = 0
const QUICK_SESSION_MIN_SIZE = 1
const QUICK_SESSION_DEFAULT_SIZE = 20
const QUICK_SESSION_MAX_SIZE = 100

interface MockSessionTag {
  id: string
  name: string
  color: string
}

interface MockQuickSession {
  id: string
  title: string
  titleSource: 'DEFAULT' | 'AUTO' | 'MANUAL'
  status: 'ACTIVE' | 'ARCHIVED'
  workspaceId: string
  forkedFromId: string | null
  lastMessageAt: string | null
  updatedAt: string
  messageSummary: string
  tags: MockSessionTag[]
  personalSkillVersion?: number | null
}

export interface MockDatabase {
  dashboardProjects: DashboardProject[]
  dashboardActivities: DashboardActivity[]
  dashboardActiveTaskCount: number
  departments: Department[]
  organizationUsers: OrganizationUser[]
  roles: OrganizationRole[]
  rolePermissions: Record<string, string[]>
  projects: ProjectRecord[]
  workspaces: WorkspaceRecord[]
  snapshots: WorkspaceSnapshot[]
  codingFilesByWorkspace: Record<string, CodingFile[]>
  models: ModelRecord[]
  mcps: McpResource[]
  personalSkills: SkillResource[]
  personalSkillVersion: number
  personalSkillFingerprints: Record<string, string>
  platformSettings: PlatformSettingsRecord
  quickSessions: MockQuickSession[]
  sessionTags: MockSessionTag[]
  sessionStatuses: Record<string, 'ACTIVE' | 'ARCHIVED'>
  syncStatuses: Record<string, WorkspaceSyncStatusRecord[]>
  materialsByWorkspace: Record<string, WorkspaceMaterialRecord[]>
  projectMaterials: Record<string, MockProjectMaterial[]>
  versions: Record<string, WorkspaceVersionSummary[]>
}

const mockMaterialFiles = new Map<string, Blob>()

export function getMockMaterialFile(id: string): Blob | undefined {
  return mockMaterialFiles.get(id)
}

function clearMockMaterialFiles(): void {
  mockMaterialFiles.clear()
}

interface MockProjectMaterial {
  id: string
  projectId: string
  title: string
  originalFilename?: string | null
  contentType?: string | null
  fileSize?: number | null
  downloadable?: boolean
  content: string
  groupName: string | null
  tags: string[]
  status: 'ACTIVE' | 'DEPRECATED'
  aiSearchable: boolean
  currentVersion: number
  version: number
  createdAt: string
  updatedAt: string
}

export type MockHandler = (request: ApiRequest, database: MockDatabase) => unknown
export interface MockRoute {
  method: ApiRequest['method']
  pattern: RegExp
  handler: MockHandler
}

/**
 * 创建独立的 Mock 数据副本，避免请求之间共享 fixture 引用。
 * @param value 待复制值
 * @return 深复制后的值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function clone<T>(value: T): T {
  return JSON.parse(JSON.stringify(value)) as T
}

/**
 * 创建唯一的 Mock 资源标识。
 * @param prefix 资源前缀
 * @return 新标识
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function createId(prefix: string) {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`
}

/**
 * 读取并类型化 Mock 请求体。
 * @param request API 请求
 * @return 请求体
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function readBody<T>(request: ApiRequest) {
  return (request.body || {}) as T
}

function modelId(request: ApiRequest, pattern: RegExp): string {
  return getPathMatch(request.path, pattern)?.[1] ?? ''
}

function replaceModel(database: MockDatabase, next: ModelRecord): ModelRecord {
  database.models = database.models.map((model) => model.id === next.id ? next : model)
  return clone(next)
}

function ensureModel(database: MockDatabase, id: string): ModelRecord {
  const model = database.models.find((item) => item.id === id)
  if (!model) throw new ApiError(404, 'NOT_FOUND', '模型不存在')
  return model
}

function ensureModelInput(
  database: MockDatabase,
  input: ModelFormValues,
  currentId?: string,
): asserts input is ModelFormValues & { contextWindow: number; maxOutputTokens: number } {
  if (!input.name.trim() || !input.provider || !input.accessUrl.trim() || !input.model.trim()) {
    throw new ApiError(400, 'VALIDATION_ERROR', '模型名称、服务来源、访问 URL 和模型标识不能为空')
  }
  if (typeof input.contextWindow !== 'number' || input.contextWindow < 1) {
    throw new ApiError(400, 'VALIDATION_ERROR', '上下文长度必须大于 0')
  }
  if (typeof input.maxOutputTokens !== 'number' || input.maxOutputTokens < 1) {
    throw new ApiError(400, 'VALIDATION_ERROR', '最大输出 token 数必须大于 0')
  }
  if (input.maxOutputTokens > input.contextWindow) {
    throw new ApiError(400, 'VALIDATION_ERROR', '最大输出 token 数不能超过上下文长度')
  }
  const duplicate = database.models.some((model) => model.id !== currentId && model.model.toLowerCase() === input.model.toLowerCase())
  if (duplicate) throw new ApiError(409, 'CONFLICT', '模型标识已存在')
}

function mcpId(request: ApiRequest, pattern: RegExp): string {
  return getPathMatch(request.path, pattern)?.[1] ?? ''
}

function ensureMcp(database: MockDatabase, id: string): McpResource {
  const mcp = database.mcps.find((item) => item.id === id)
  if (!mcp) throw new ApiError(404, 'MCP_NOT_FOUND', 'MCP 不存在')
  return mcp
}

function handleListMcps(request: ApiRequest, database: MockDatabase) {
  const status = String(request.query?.status ?? '').trim()
  const keyword = String(request.query?.keyword ?? '').trim().toLowerCase()
  const filtered = database.mcps.filter((mcp) => (!status || mcp.status === status)
    && (!keyword || `${mcp.name} ${mcp.description}`.toLowerCase().includes(keyword)))
  return paginate(filtered.map(clone), request)
}

function handleUploadMcp(request: ApiRequest, database: MockDatabase): McpResource {
  const form = request.body instanceof FormData ? request.body : null
  const file = form?.get('file') as File | null
  if (!file) throw new ApiError(400, 'MCP_FILE_REQUIRED', '请选择 MCP 配置文件')
  const now = new Date().toISOString()
  const record: McpResource = {
    id: createId('mcp'), name: file.name.replace(/\.(json|ya?ml)$/i, '') || '未命名 MCP',
    description: '等待平台管理员审核的 MCP 配置。', transport: file.name.toLowerCase().endsWith('.yaml') || file.name.toLowerCase().endsWith('.yml') ? 'HTTP' : 'HTTP',
    status: 'PENDING', currentVersion: 1, resourceLockVersion: 0, enabled: false, reviewComment: null,
    createdAt: now, updatedAt: now,
  }
  database.mcps = [record, ...database.mcps]
  return clone(record)
}

function handleReviewMcp(request: ApiRequest, database: MockDatabase): McpResource {
  const mcp = ensureMcp(database, mcpId(request, MCP_REVIEW_PATH))
  const input = readBody<{ decision?: 'APPROVE' | 'REJECT'; comment?: string; resourceLockVersion?: number }>(request)
  if (input.resourceLockVersion !== mcp.resourceLockVersion) throw new ApiError(409, 'MCP_VERSION_CONFLICT', 'MCP 已被其他管理员更新，请刷新后重试')
  if (input.decision !== 'APPROVE' && input.decision !== 'REJECT') throw new ApiError(400, 'MCP_REVIEW_INVALID', '审核决定无效')
  mcp.status = input.decision === 'APPROVE' ? 'APPROVED' : 'REJECTED'
  mcp.enabled = input.decision === 'APPROVE'
  mcp.reviewComment = input.comment?.trim() || null
  mcp.resourceLockVersion += 1
  mcp.updatedAt = new Date().toISOString()
  return clone(mcp)
}

function handleSetMcpEnabled(request: ApiRequest, database: MockDatabase): McpResource {
  const mcp = ensureMcp(database, mcpId(request, MCP_ENABLED_PATH))
  const input = readBody<{ enabled?: boolean; resourceLockVersion?: number }>(request)
  if (input.resourceLockVersion !== mcp.resourceLockVersion) throw new ApiError(409, 'MCP_VERSION_CONFLICT', 'MCP 已被其他管理员更新，请刷新后重试')
  if (mcp.status !== 'APPROVED' && mcp.status !== 'DISABLED') throw new ApiError(409, 'MCP_NOT_REVIEWED', '只有审核通过的 MCP 才能启停')
  mcp.enabled = Boolean(input.enabled)
  mcp.status = mcp.enabled ? 'APPROVED' : 'DISABLED'
  mcp.resourceLockVersion += 1
  mcp.updatedAt = new Date().toISOString()
  return clone(mcp)
}

function handleDeleteMcp(request: ApiRequest, database: MockDatabase): null {
  const id = mcpId(request, MCP_ID_PATH)
  const mcp = ensureMcp(database, id)
  const version = Number(request.query?.resourceLockVersion)
  if (version !== mcp.resourceLockVersion) throw new ApiError(409, 'MCP_VERSION_CONFLICT', 'MCP 已被其他管理员更新，请刷新后重试')
  if (mcp.enabled) throw new ApiError(409, 'MCP_ENABLED', '请先停用 MCP 再删除')
  database.mcps = database.mcps.filter((item) => item.id !== id)
  return null
}

function handleListModels(request: ApiRequest, database: MockDatabase) {
  const keyword = String(request.query?.keyword ?? '').trim().toLowerCase()
  const type = request.query?.type as ModelType | undefined
  const enabled = request.query?.enabled
  const filtered = database.models.filter((model) => {
    const matchesKeyword = !keyword || [model.name, model.model, model.provider].some((value) => value.toLowerCase().includes(keyword))
    const matchesType = !type || model.type === type
    const matchesEnabled = enabled === undefined || model.enabled === (enabled === true || enabled === 'true')
    return matchesKeyword && matchesType && matchesEnabled
  })
  const page = Number(request.query?.page ?? 1)
  const pageSize = Number(request.query?.pageSize ?? 100)
  const start = (page - 1) * pageSize
  return { items: clone(filtered.slice(start, start + pageSize)), page, pageSize, total: filtered.length, totalPages: filtered.length === 0 ? 0 : Math.ceil(filtered.length / pageSize) }
}

function handleCreateModel(request: ApiRequest, database: MockDatabase) {
  const input = readBody<ModelFormValues>(request)
  ensureModelInput(database, input)
  const { apiKey, ...safeInput } = input
  const model: ModelRecord = {
    ...safeInput,
    id: createId('model'),
    apiKeyConfigured: Boolean(apiKey?.trim()),
    apiKeyMasked: apiKey?.trim() ? `••••••••${apiKey.slice(-4)}` : '',
    probeStatus: 'success',
    probeLatencyMs: 128,
    probeAt: new Date().toISOString(),
    probeMessage: '模型连接正常',
    probedCapabilities: [...safeInput.capabilities],
  }
  database.models.unshift(model)
  return replaceModel(database, model)
}

function handleUpdateModel(request: ApiRequest, database: MockDatabase) {
  const id = modelId(request, MODEL_ID_PATH)
  const current = ensureModel(database, id)
  const input = readBody<ModelFormValues>(request)
  ensureModelInput(database, input, id)
  const { apiKey, ...safeInput } = input
  return replaceModel(database, {
    ...current,
    ...safeInput,
    id,
    apiKeyConfigured: apiKey?.trim() ? true : current.apiKeyConfigured,
    apiKeyMasked: apiKey?.trim() ? `••••••••${apiKey.slice(-4)}` : current.apiKeyMasked,
    probeStatus: 'success',
    probeLatencyMs: 128,
    probeAt: new Date().toISOString(),
    probeMessage: '模型连接正常',
    probedCapabilities: [...safeInput.capabilities],
  })
}

function handleDeleteModel(request: ApiRequest, database: MockDatabase) {
  const id = modelId(request, MODEL_ID_PATH)
  const model = ensureModel(database, id)
  database.models = database.models.filter((item) => item.id !== id)
  return null
}

function handleSetModelEnabled(request: ApiRequest, database: MockDatabase) {
  const model = ensureModel(database, modelId(request, MODEL_ENABLED_PATH))
  const enabled = readBody<{ enabled: boolean }>(request).enabled
  return replaceModel(database, { ...model, enabled })
}

function handleProbeModel(request: ApiRequest, database: MockDatabase) {
  const model = ensureModel(database, modelId(request, MODEL_PROBE_PATH))
  const probed: ModelRecord = {
    ...model,
    probeStatus: 'success',
    probeLatencyMs: 128,
    probeAt: new Date().toISOString(),
    probeMessage: '模型连接正常',
    probedCapabilities: model.capabilities,
  }
  return replaceModel(database, probed)
}

/**
 * 初始化 Mock 数据库。
 * @return Mock 数据库
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createMockDatabase(): MockDatabase {
  const syncStatuses = Object.fromEntries(workspaceFixtures.map((workspace) => [
    workspace.id,
    [
      {
        scopeDir: 'references' as const,
        state: 'synced' as const,
        pendingCount: 0,
        lastSyncedAt: '2026-12-06T08:00:00Z',
        failedCount: 0,
      },
      {
        scopeDir: 'artifacts' as const,
        state: workspace.id === 'workspace-main' ? 'failed' as const : 'synced' as const,
        pendingCount: workspace.id === 'workspace-main' ? 1 : 0,
        lastSyncedAt: '2026-12-06T07:59:00Z',
        failedCount: workspace.id === 'workspace-main' ? 1 : 0,
      },
    ],
  ]))
  const versions: Record<string, WorkspaceVersionSummary[]> = {
    'workspace-main': [
      {
        id: 'version-main-v2', scopeDir: 'references', kind: 'manual', versionNo: 2,
        label: '导航原型交付', fileCount: 2, totalBytes: 220, manifestHash: 'mock-hash-v2', createdBy: 'admin', createdAt: '2026-12-06T08:40:00Z',
      },
      {
        id: 'version-main-v1', scopeDir: 'references', kind: 'baseline', versionNo: 1,
        label: '创建时基线', fileCount: 2, totalBytes: 180, manifestHash: 'mock-hash-v1', createdBy: 'system', createdAt: '2026-12-05T09:40:00Z',
      },
    ],
  }
  clearMockMaterialFiles()
  const now = '2026-12-24T09:00:00Z'
  const docxMime = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
  const xlsxMime = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
  const projectMaterials: Record<string, MockProjectMaterial[]> = {
    'project-nexum': [
      { id: 'material-overview', projectId: 'project-nexum', title: '项目上下文说明', content: '# 项目上下文\n\n这里沉淀项目目标、边界和关键约束。\n\n- 面向项目共享\n- 可作为 AI 上下文\n\n## 协作约定\n\n| 模块 | 负责人 |\n| --- | --- |\n| 资料库 | 陈默 |\n| 运行时 | 周远 |', originalFilename: null, contentType: 'text/markdown', fileSize: 186, downloadable: true, groupName: '项目说明', tags: ['上下文', '需求'], status: 'ACTIVE', aiSearchable: true, currentVersion: 2, version: 2, createdAt: now, updatedAt: now },
      { id: 'material-api', projectId: 'project-nexum', title: '接口约定', content: '## API 约定\n\n所有写入接口都需要携带版本号，发生冲突时保留本地草稿。', originalFilename: null, contentType: 'text/markdown', fileSize: 128, downloadable: true, groupName: '技术资料', tags: ['API', '约定'], status: 'ACTIVE', aiSearchable: true, currentVersion: 1, version: 1, createdAt: now, updatedAt: now },
      { id: 'material-expense-pdf', projectId: 'project-nexum', title: '12月份费用报销', originalFilename: '12月份费用报销.pdf', contentType: 'application/pdf', fileSize: 8420, downloadable: true, content: '', groupName: '报销', tags: ['报销', '财务'], status: 'ACTIVE', aiSearchable: false, currentVersion: 1, version: 1, createdAt: now, updatedAt: now },
      { id: 'material-prd-docx', projectId: 'project-nexum', title: '产品需求说明书', originalFilename: '产品需求说明书.docx', contentType: docxMime, fileSize: 18432, downloadable: true, content: '', groupName: '需求文档', tags: ['需求', '评审'], status: 'ACTIVE', aiSearchable: false, currentVersion: 1, version: 1, createdAt: now, updatedAt: now },
      { id: 'material-budget-xlsx', projectId: 'project-nexum', title: '年度预算测算', originalFilename: '年度预算测算.xlsx', contentType: xlsxMime, fileSize: 12480, downloadable: true, content: '', groupName: '经营数据', tags: ['预算', '测算'], status: 'ACTIVE', aiSearchable: false, currentVersion: 1, version: 1, createdAt: now, updatedAt: now },
    ],
  }
  return {
    dashboardProjects: clone(dashboardProjectFixtures),
    dashboardActivities: clone(dashboardActivityFixtures),
    dashboardActiveTaskCount: dashboardStatsFixture.activeTaskCount,
    departments: clone(organizationDepartmentFixtures),
    organizationUsers: clone(organizationUserFixtures),
    roles: clone(organizationRoleFixtures),
    rolePermissions: {
      'role-admin': ['permission-menu-dashboard', 'permission-menu-projects', 'permission-menu-sessions', 'permission-menu-departments', 'permission-menu-users', 'permission-menu-roles', 'permission-menu-skills', 'permission-menu-mcp', 'permission-menu-models', 'permission-menu-prompts', 'permission-menu-scenario-templates', 'permission-menu-audit-logs', 'permission-menu-token-usage', 'permission-menu-settings', 'permission-user-manage'],
    },
    projects: clone(projectFixtures),
    workspaces: clone(workspaceFixtures),
    snapshots: clone(workspaceSnapshotFixtures),
    codingFilesByWorkspace: clone(codingFilesByWorkspace),
    models: clone(modelFixtures),
    mcps: clone(mcpFixtures),
    personalSkills: [],
    personalSkillVersion: 1,
    personalSkillFingerprints: {},
    platformSettings: {
      rootDirectory: '/data/nexum',
      runtime: 'docker',
      cpuQuota: 16,
      memoryQuota: 64,
      storageQuota: 500,
    },
    quickSessions: [
      {
        id: 'quick-session-1', title: '快速会话：接口梳理', titleSource: 'DEFAULT', status: 'ACTIVE',
        workspaceId: 'quick-workspace-1', forkedFromId: null, lastMessageAt: '2026-12-15T08:30:00Z',
        updatedAt: '2026-12-15T08:30:00Z', messageSummary: '整理会话模式的接口边界',
        tags: [{ id: 'tag-product', name: '产品', color: '#18a058' }], personalSkillVersion: 1,
      },
      {
        id: 'quick-session-2', title: '归档的调研', titleSource: 'MANUAL', status: 'ARCHIVED',
        workspaceId: 'quick-workspace-2', forkedFromId: null, lastMessageAt: null,
        updatedAt: '2026-12-14T08:30:00Z', messageSummary: '', tags: [],
        personalSkillVersion: 1,
      },
    ],
    sessionTags: [{ id: 'tag-product', name: '产品', color: '#18a058' }],
    sessionStatuses: {},
    syncStatuses,
    materialsByWorkspace: Object.fromEntries(workspaceFixtures.map((workspace) => [workspace.id, []])),
    projectMaterials,
    versions,
  }
}

/**
 * 从请求路径提取动态路由参数。
 * @param path 请求路径
 * @param pattern 路由正则
 * @return 路由匹配结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function getPathMatch(path: string, pattern: RegExp) {
  return path.match(pattern)
}

function ensureProjectWritable(database: MockDatabase, projectId: string): ProjectRecord {
  const project = database.projects.find((item) => item.id === projectId)
  if (!project) throw new ApiError(404, 'PROJECT_NOT_FOUND', '项目不存在')
  if (project.archived) throw new ApiError(409, 'PROJECT_ARCHIVED', '项目已归档，请先恢复项目')
  return project
}

function ensureProject(database: MockDatabase, projectId: string): ProjectRecord {
  const project = database.projects.find((item) => item.id === projectId)
  if (!project) throw new ApiError(404, 'NOT_FOUND', '项目不存在')
  return project
}

function materialId(request: ApiRequest) {
  return getPathMatch(request.path, PROJECT_MATERIAL_ID_PATH)?.[2] ?? ''
}

function materialPage(items: MockProjectMaterial[], request: ApiRequest) {
  const keyword = String(request.query?.keyword ?? '').trim().toLowerCase()
  const includeDeprecated = request.query?.includeDeprecated === true || request.query?.includeDeprecated === 'true'
  const groupName = String(request.query?.groupName ?? '').trim()
  const kind = String(request.query?.kind ?? '').trim()
  const filtered = items.filter((item) => (includeDeprecated || item.status === 'ACTIVE')
    && (!groupName || item.groupName === groupName)
    && matchesMaterialKind(item, kind)
    && (!keyword || `${item.title} ${item.content} ${item.groupName ?? ''} ${item.tags.join(' ')}`.toLowerCase().includes(keyword)))
  const page = Math.max(1, Number(request.query?.page ?? 1))
  const pageSize = Math.min(100, Math.max(1, Number(request.query?.pageSize ?? 20)))
  const start = (page - 1) * pageSize
  return { items: clone(filtered.slice(start, start + pageSize)), page, pageSize, total: filtered.length, totalPages: filtered.length ? Math.ceil(filtered.length / pageSize) : 0 }
}

function handleListProjectMaterials(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_MATERIALS_PATH)?.[1] ?? ''
  ensureProject(database, projectId)
  return materialPage(database.projectMaterials[projectId] ?? [], request)
}

function handleGetProjectMaterial(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_MATERIAL_ID_PATH)?.[1] ?? ''
  ensureProject(database, projectId)
  const material = (database.projectMaterials[projectId] ?? []).find((item) => item.id === materialId(request))
  if (!material) throw new ApiError(404, 'NOT_FOUND', '资料不存在')
  return clone(material)
}

function materialInput(request: ApiRequest) {
  if (request.body instanceof FormData) {
    const file = request.body.get('file') as File | null
    const isText = Boolean(file && (/\.(md|markdown|txt)$/i.test(file.name) || file.type.startsWith('text/')))
    return { title: file?.name?.replace(/\.[^.]+$/, '') || '未命名资料', content: file ? (isText ? `# ${file.name}\n\n已上传文本资料。` : '') : '', groupName: String(request.body.get('groupName') ?? '') || null, tags: String(request.body.get('tags') ?? '').split(',').map((tag) => tag.trim()).filter(Boolean), aiSearchable: true }
  }
  return readBody<{ title: string; content: string; groupName?: string | null; tags?: string[]; aiSearchable?: boolean }>(request)
}

function handleCreateProjectMaterial(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_MATERIALS_PATH)?.[1] ?? ''
  ensureProjectWritable(database, projectId)
  const input = materialInput(request)
  const materials = database.projectMaterials[projectId] ?? (database.projectMaterials[projectId] = [])
  const duplicate = materials.some((item) => item.title.trim().toLowerCase() === input.title.trim().toLowerCase() && (item.groupName ?? '') === (input.groupName?.trim() ?? ''))
  if (duplicate) throw new ApiError(409, 'PROJECT_MATERIAL_TITLE_CONFLICT', '同一分组中已有同名资料')
  const now = new Date().toISOString()
  const file = request.body instanceof FormData ? request.body.get('file') as File | null : null
  const material: MockProjectMaterial = { id: createId('material'), projectId, title: input.title.trim(), content: input.content ?? '', originalFilename: file?.name ?? null, contentType: file?.type || (file ? 'application/octet-stream' : 'text/markdown'), fileSize: file ? file.size : new TextEncoder().encode(input.content ?? '').length, downloadable: true, groupName: input.groupName?.trim() || null, tags: input.tags ?? [], status: 'ACTIVE', aiSearchable: input.aiSearchable !== false, currentVersion: 1, version: 1, createdAt: now, updatedAt: now }
  if (file) mockMaterialFiles.set(material.id, file)
  materials.unshift(material)
  return clone(material)
}

function handleUpdateProjectMaterial(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_MATERIAL_ID_PATH)?.[1] ?? ''
  ensureProjectWritable(database, projectId)
  const material = (database.projectMaterials[projectId] ?? []).find((item) => item.id === materialId(request))
  if (!material) throw new ApiError(404, 'NOT_FOUND', '资料不存在')
  const input = materialInput(request) as { title: string; content: string; groupName?: string | null; tags?: string[]; version?: number; aiSearchable?: boolean }
  if (Number(input.version) !== material.version) throw new ApiError(409, 'PROJECT_MATERIAL_VERSION_CONFLICT', '资料版本已更新')
  material.title = input.title.trim(); material.content = input.content ?? ''; material.groupName = input.groupName?.trim() || null; material.tags = input.tags ?? []; material.aiSearchable = input.aiSearchable !== false; material.currentVersion += 1; material.version += 1; material.updatedAt = new Date().toISOString()
  return clone(material)
}

function handleProjectMaterialLifecycle(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, PROJECT_MATERIAL_LIFECYCLE_PATH)
  const projectId = match?.[1] ?? ''
  ensureProjectWritable(database, projectId)
  const material = (database.projectMaterials[projectId] ?? []).find((item) => item.id === match?.[2])
  if (!material) throw new ApiError(404, 'NOT_FOUND', '资料不存在')
  if (Number(request.query?.version) !== material.version) throw new ApiError(409, 'PROJECT_MATERIAL_VERSION_CONFLICT', '资料版本已更新')
  material.status = match?.[3] === 'deprecate' ? 'DEPRECATED' : 'ACTIVE'
  material.updatedAt = new Date().toISOString()
  return clone(material)
}

function ensureWorkspaceWritable(database: MockDatabase, workspaceId: string): WorkspaceRecord {
  const workspace = database.workspaces.find((item) => item.id === workspaceId)
  if (!workspace) throw new ApiError(404, 'WORKSPACE_NOT_FOUND', '工作区不存在')
  ensureProjectWritable(database, workspace.projectId)
  if (workspace.archived) throw new ApiError(409, 'WORKSPACE_ARCHIVED', '工作区已归档，请先恢复工作区')
  return workspace
}

/**
 * 创建项目记录并写入 Mock 数据库。
 * @param request 创建请求
 * @param database Mock 数据库
 * @return 新项目
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function createProject(request: ApiRequest, database: MockDatabase) {
  const body = readBody<Pick<ProjectRecord, 'name' | 'description' | 'scenario' | 'type' | 'source' | 'textModelId' | 'multimodalModelId'>>(request)
  const textModel = ensureModel(database, body.textModelId)
  const multimodalModel = ensureModel(database, body.multimodalModelId)
  if (!textModel.enabled || textModel.type !== 'text-generation' || !multimodalModel.enabled || multimodalModel.type !== 'multimodal') {
    throw new ApiError(400, 'PROJECT_MODEL_INVALID', '项目模型绑定无效')
  }
  const modelSummary = (model: ModelRecord) => ({ id: model.id, name: model.name, model: model.model, type: model.type, enabled: model.enabled })
  const project: ProjectRecord = {
    ...body,
    scenario: body.scenario || 'delivery',
    id: createId('project'),
    textModel: modelSummary(textModel),
    multimodalModel: modelSummary(multimodalModel),
    workspaceCount: 0,
    memberCount: 1,
    updatedAt: '刚刚',
    accent: body.type === 'git' ? '#6ee7b7' : body.type === 'folder' ? '#93c5fd' : '#f9a8d4',
  }
  database.projects.unshift(project)
  return clone(project)
}

/**
 * 处理项目分页列表请求，保持 Mock 与真实接口的分页契约一致。
 * @param request 项目列表请求
 * @param database Mock 数据库
 * @return 当前项目页及分页元数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function handleListProjects(request: ApiRequest, database: MockDatabase) {
  const page = Math.max(1, Number(request.query?.page ?? 1))
  const pageSize = Math.min(100, Math.max(1, Number(request.query?.size ?? 10)))
  const keyword = String(request.query?.like ?? '').trim().toLowerCase()
  const archived = request.query?.archived === true || request.query?.archived === 'true'
  const filtered = database.projects.filter((project) => {
    const matchesArchive = Boolean(project.archived) === archived
    const matchesKeyword = !keyword || project.name.toLowerCase().includes(keyword)
    return matchesArchive && matchesKeyword
  })
  const start = (page - 1) * pageSize
  return {
    items: clone(filtered.slice(start, start + pageSize).map((project) => ({
      id: project.id,
      name: project.name,
      description: project.description,
      scenario: project.scenario,
      type: project.type,
      source: project.source,
      workspaceCount: database.workspaces.filter((workspace) => workspace.projectId === project.id && !workspace.archived).length,
      memberCount: project.memberCount,
      updatedAt: project.updatedAt,
      archived: Boolean(project.archived),
      accent: project.accent,
    }))),
    page,
    pageSize,
    total: filtered.length,
    totalPages: filtered.length === 0 ? 0 : Math.ceil(filtered.length / pageSize),
  }
}

/**
 * 处理项目页签汇总请求。
 * @param _request 项目汇总请求
 * @param database Mock 数据库
 * @return 未归档与已归档项目数量
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function handleProjectSummary(_request: ApiRequest, database: MockDatabase) {
  return {
    activeCount: database.projects.filter((project) => !project.archived).length,
    archivedCount: database.projects.filter((project) => Boolean(project.archived)).length,
  }
}

function handleProjectOptions(_request: ApiRequest, database: MockDatabase) {
  return clone(database.projects.map((project) => ({
    id: project.id,
    name: project.name,
    archived: Boolean(project.archived),
  })))
}

function handleProjectDetail(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_ID_PATH)?.[1]
  const project = database.projects.find((item) => item.id === projectId)
  if (!project) throw new ApiError(404, 'NOT_FOUND', '项目不存在')
  return clone(project)
}

/**
 * 处理项目资料更新请求。
 * @param request 项目更新请求
 * @param database Mock 数据库
 * @return 更新后的项目
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
function handleProjectUpdate(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_ID_PATH)?.[1] || ''
  const project = ensureProjectWritable(database, projectId)
  const body = readBody<Pick<ProjectRecord, 'name' | 'description' | 'scenario' | 'type' | 'source' | 'textModelId' | 'multimodalModelId'>>(request)
  if (!body.name?.trim()) throw new ApiError(400, 'VALIDATION_ERROR', '项目名称不能为空')
  if (body.name.trim().length > PROJECT_NAME_MAX_LENGTH) throw new ApiError(400, 'VALIDATION_ERROR', `项目名称不能超过 ${PROJECT_NAME_MAX_LENGTH} 个字符`)
  if ((body.description || '').length > PROJECT_DESCRIPTION_MAX_LENGTH) throw new ApiError(400, 'VALIDATION_ERROR', `项目描述不能超过 ${PROJECT_DESCRIPTION_MAX_LENGTH} 个字符`)
  const duplicate = database.projects.some((item) => item.id !== projectId && item.name.toLowerCase() === body.name.trim().toLowerCase())
  if (duplicate) throw new ApiError(409, 'CONFLICT', '项目名称已存在')
  const updated: ProjectRecord = {
    ...project,
    ...body,
    name: body.name.trim(),
    description: body.description?.trim() || '',
    updatedAt: '刚刚',
  }
  database.projects = database.projects.map((item) => item.id === projectId ? updated : item)
  return clone(updated)
}

/**
 * 处理项目名称和描述的部分更新请求。
 * @param request 项目资料请求
 * @param database Mock 数据库
 * @return 更新后的项目
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
function handleProjectMetadataUpdate(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_METADATA_PATH)?.[1] || ''
  const project = ensureProjectWritable(database, projectId)
  const body = readBody<Pick<ProjectRecord, 'name' | 'description'>>(request)
  if (!body.name?.trim()) throw new ApiError(400, 'VALIDATION_ERROR', '项目名称不能为空')
  if (body.name.trim().length > PROJECT_NAME_MAX_LENGTH) throw new ApiError(400, 'VALIDATION_ERROR', `项目名称不能超过 ${PROJECT_NAME_MAX_LENGTH} 个字符`)
  if ((body.description || '').length > PROJECT_DESCRIPTION_MAX_LENGTH) throw new ApiError(400, 'VALIDATION_ERROR', `项目描述不能超过 ${PROJECT_DESCRIPTION_MAX_LENGTH} 个字符`)
  const duplicate = database.projects.some((item) => item.id !== projectId && item.name.toLowerCase() === body.name.trim().toLowerCase())
  if (duplicate) throw new ApiError(409, 'CONFLICT', '项目名称已存在')
  const updated: ProjectRecord = {
    ...project,
    name: body.name.trim(),
    description: body.description?.trim() || '',
    updatedAt: '刚刚',
  }
  database.projects = database.projects.map((item) => item.id === projectId ? updated : item)
  return clone(updated)
}

/**
 * 模拟项目初始化 Saga，并返回首个工作区和会话入口。
 * @param request 初始化请求
 * @param database Mock 数据库
 * @return 初始化结果
 */
function provisionProject(request: ApiRequest, database: MockDatabase) {
  const body = readBody<Pick<ProjectRecord, 'name' | 'description' | 'scenario' | 'type' | 'source' | 'textModelId' | 'multimodalModelId'> & {
    branch?: string
    repositories?: Array<{ source: string; purpose?: string; branch?: string }>
  }>(request)
  const repositories = (body.repositories || []).map((repository) => ({
    source: repository.source.trim(),
    purpose: repository.purpose?.trim() || undefined,
    branch: repository.branch?.trim() || 'main',
    directoryName: deriveRepositoryDirectory(repository.source),
    status: 'PENDING',
    retryable: true,
  }))
  const project = createProject({ ...request, body: { ...body, scenario: body.scenario || 'delivery' } }, database)
  const workspaceId = createId('workspace')
  const workspacePath = `/data/nexum/${project.id}/${workspaceId}`
  const workspace: WorkspaceRecord = {
    id: workspaceId,
    name: `${project.name} 主工作区`,
    projectId: project.id,
    projectName: project.name,
    type: project.type,
    branch: project.type === 'git' ? body.branch?.trim() || 'main' : '无 Git 分支',
    path: workspacePath,
    status: 'ready',
    tags: [project.scenario === 'qa' ? '长期问答' : '首个交付轮次'],
    updatedAt: '刚刚',
  }
  database.workspaces.unshift(workspace)
  project.workspaceCount = 1
  return {
    provisioningId: createId('provision'),
    projectId: project.id,
    workspaceId,
    sessionId: `${project.scenario}-session-${Date.now()}`,
    status: 'READY',
    checkpoint: 'READY',
    sessionRoute: `/projects/${project.id}/workspaces/${workspaceId}/session`,
    workspacePath,
    retryable: false,
    repositories,
    project: clone(project),
  }
}

/**
 * 返回工作区绑定的可恢复会话。
 * @param request 会话查询请求
 * @param database Mock 数据库
 * @return 会话恢复信息
 */
function getSessionBinding(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, SESSION_PATH)?.[1]
  const workspace = ensureWorkspaceWritable(database, workspaceId || '')
  const project = database.projects.find((item) => item.id === workspace.projectId)
  return {
    projectId: workspace.projectId,
    workspaceId,
    scenario: project?.scenario || 'delivery',
    sessionId: `${project?.scenario || 'delivery'}-${workspaceId}`,
    textModelId: project?.textModelId || '',
    multimodalModelId: project?.multimodalModelId || '',
    modelSnapshot: '{}',
    lastEventSequence: 0,
    personalSkillVersion: database.personalSkillVersion,
    status: database.sessionStatuses[workspaceId || ''] || 'ACTIVE',
    sessionRoute: `/projects/${workspace.projectId}/workspaces/${workspaceId}/session`,
    repositories: [],
  }
}

function archiveSession(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, SESSION_ARCHIVE_PATH)?.[1] || ''
  const target = request.path.endsWith('/restore') ? 'ACTIVE' : 'ARCHIVED'
  database.sessionStatuses[workspaceId] = target
  return { ...getSessionBinding({ ...request, path: `/workspaces/${workspaceId}/session` }, database), status: target }
}

/**
 * 模拟工作区会话的个人 Skill 指纹同步。
 *
 * @param request - 模拟请求
 * @param database - 模拟数据存储
 * @returns 工作区同步结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleSyncWorkspacePersonalSkills(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, WORKSPACE_PERSONAL_SKILL_SYNC_PATH)?.[1] ?? ''
  const fingerprint = personalSkillFingerprint(database)
  const changed = database.personalSkillFingerprints[workspaceId] !== fingerprint
  database.personalSkillFingerprints[workspaceId] = fingerprint
  return { workspaceId, fingerprint, changed, skillVersion: database.personalSkillVersion }
}

function getPlatformRootStatus(_request: ApiRequest, database: MockDatabase) {
  const configured = Boolean(database.platformSettings.rootDirectory.trim())
  return configured
    ? { configured: true, usable: true, status: 'READY', message: '平台根目录可用' }
    : { configured: false, usable: false, status: 'ROOT_INVALID', message: '平台根目录尚未配置' }
}

function getPlatformSettings(_request: ApiRequest, database: MockDatabase) {
  return clone(database.platformSettings)
}

function updatePlatformSettings(request: ApiRequest, database: MockDatabase) {
  const settings = readBody<PlatformSettingsRecord>(request)
  if (!settings.rootDirectory?.trim()) throw new ApiError(400, 'ROOT_INVALID', '平台根目录不能为空')
  database.platformSettings = { ...settings, rootDirectory: settings.rootDirectory.trim() }
  return clone(database.platformSettings)
}

/**
 * 创建工作区记录并写入 Mock 数据库。
 * @param request 创建请求
 * @param database Mock 数据库
 * @return 新工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function createWorkspace(request: ApiRequest, database: MockDatabase) {
  const body = readBody<Pick<WorkspaceRecord, 'name' | 'projectId' | 'projectName' | 'type' | 'branch' | 'path' | 'tags'>>(request)
  ensureProjectWritable(database, body.projectId)
  const workspace: WorkspaceRecord = { ...body, id: createId('workspace'), status: 'ready', updatedAt: '刚刚' }
  database.workspaces.unshift(workspace)
  return clone(workspace)
}

function handleListWorkspaces(request: ApiRequest, database: MockDatabase) {
  const projectId = typeof request.query?.projectId === 'string' ? request.query.projectId : undefined
  const page = Math.max(1, Number(request.query?.page ?? 1))
  const pageSize = Math.min(100, Math.max(1, Number(request.query?.pageSize ?? 50)))
  const filtered = projectId ? database.workspaces.filter((workspace) => workspace.projectId === projectId) : database.workspaces
  const start = (page - 1) * pageSize
  return {
    items: clone(filtered.slice(start, start + pageSize).map(({ path: _path, agentTask: _agentTask, ...card }) => card)),
    page,
    pageSize,
    total: filtered.length,
    totalPages: filtered.length === 0 ? 0 : Math.ceil(filtered.length / pageSize),
  }
}

function handleWorkspaceDetail(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, WORKSPACE_ID_PATH)?.[1]
  const workspace = database.workspaces.find((item) => item.id === workspaceId)
  if (!workspace) throw new ApiError(404, 'NOT_FOUND', '工作区不存在')
  return clone(workspace)
}

/**
 * 处理工作区名称修改请求。
 * @param request 重命名请求
 * @param database Mock 数据库
 * @return 修改后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
function handleWorkspaceRename(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, RENAME_PATH)?.[1] || ''
  const workspace = ensureWorkspaceWritable(database, workspaceId)
  const name = readBody<{ name?: string }>(request).name?.trim()
  if (!name || name.length > 128) throw new ApiError(400, 'VALIDATION_ERROR', '工作区名称不能为空且不能超过 128 个字符')
  const duplicate = database.workspaces.some((item) => item.id !== workspace.id
    && item.projectId === workspace.projectId
    && item.name.toLowerCase() === name.toLowerCase())
  if (duplicate) throw new ApiError(409, 'CONFLICT', '工作区名称已存在')
  workspace.name = name
  workspace.updatedAt = '刚刚'
  return clone(workspace)
}

/**
 * 根据源工作区生成独立副本。
 * @param source 源工作区
 * @param name 新工作区名称
 * @return 克隆工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function cloneWorkspace(source: WorkspaceRecord, name: string, branch: string | undefined, hasGitSource: boolean): WorkspaceRecord {
  return { ...source, id: createId('workspace'), name, branch: hasGitSource ? branch || source.branch : '无 Git 分支', path: `${source.path}-clone`, status: 'ready', tags: ['克隆', ...source.tags.filter((tag) => tag !== 'Agent 运行中')], updatedAt: '刚刚', agentTask: undefined }
}

/**
 * 处理工作区克隆请求。
 * @param request 克隆请求
 * @param database Mock 数据库
 * @return 克隆后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleClone(request: ApiRequest, database: MockDatabase) {
  const sourceId = getPathMatch(request.path, CLONE_PATH)?.[1]
  const source = ensureWorkspaceWritable(database, sourceId || '')
  const body = readBody<{ name?: string; branch?: string }>(request)
  const name = body.name?.trim()
  if (!source || !name) throw new ApiError(404, 'WORKSPACE_NOT_FOUND', '工作区不存在')
  const project = database.projects.find((item) => item.id === source.projectId)
  const hasGitSource = source.type === 'git' && project?.type === 'git' && Boolean(project.source.trim())
  const workspace = cloneWorkspace(source, name, body.branch?.trim(), hasGitSource)
  database.workspaces.unshift(workspace)
  return clone(workspace)
}

function handleWorkspaceBranches(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, BRANCHES_PATH)?.[1] || ''
  const workspace = ensureWorkspaceWritable(database, workspaceId)
  if (workspace.type !== 'git') throw new ApiError(400, 'WORKSPACE_GIT_ONLY', '只有 Git 工作区支持分支列表')
  return { branches: [workspace.branch, 'develop', 'release/stable'].filter((branch, index, list) => list.indexOf(branch) === index), currentBranch: workspace.branch, available: true, warning: null }
}

/**
 * 处理工作区长任务的取消和重试动作。
 *
 * @param request 任务动作请求
 * @param database Mock 数据库
 * @returns 更新后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleTaskAction(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, TASK_ACTION_PATH)
  const workspace = ensureWorkspaceWritable(database, match?.[1] || '')
  const task = workspace?.agentTask
  if (!workspace || !task || task.id !== match?.[2]) throw new ApiError(404, 'TASK_NOT_FOUND', '工作区任务不存在')
  const action = match?.[3]
  const nextTask: WorkspaceTask = action === 'cancel' ? createCancelledTask(task) : createQueuedTask(task)
  workspace.agentTask = nextTask
  workspace.updatedAt = '刚刚'
  return clone(workspace)
}

/**
 * 创建取消后的任务状态。
 *
 * @param task 当前任务
 * @returns 取消后的任务
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function createCancelledTask(task: WorkspaceTask): WorkspaceTask {
  if (!['queued', 'processing'].includes(task.status)) throw new ApiError(409, 'TASK_NOT_CANCELLABLE', '当前任务无法取消')
  return { ...task, status: 'cancelled', message: '任务已取消，工作区内容未改变。', canCancel: false }
}

/**
 * 创建重试后的任务状态。
 *
 * @param task 当前任务
 * @returns 重新排队的任务
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function createQueuedTask(task: WorkspaceTask): WorkspaceTask {
  if (!['failed', 'cancelled'].includes(task.status)) throw new ApiError(409, 'TASK_NOT_RETRYABLE', '当前任务无需重试')
  return { ...task, status: 'queued', progress: 0, message: '任务已重新排队，等待 Agent 调度资源。', canCancel: true }
}

/**
 * 处理工作区删除请求。
 * @param request 删除请求
 * @param database Mock 数据库
 * @return 删除结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleProjectArchive(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, PROJECT_ARCHIVE_PATH)
  const projectId = match?.[1] || ''
  const archived = match?.[2] === 'archive'
  const project = database.projects.find((item) => item.id === projectId)
  if (!project) throw new ApiError(404, 'NOT_FOUND', '项目不存在')
  if (archived) {
    project.archived = true
    database.workspaces = database.workspaces.map((workspace) => workspace.projectId === projectId ? { ...workspace, archived: true } : workspace)
  } else {
    project.archived = false
  }
  return clone(project)
}

/**
 * 处理已归档项目的逻辑删除请求。
 * @param request 删除请求
 * @param database Mock 数据库
 * @return 空删除响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
function handleDeleteProject(request: ApiRequest, database: MockDatabase) {
  const projectId = getPathMatch(request.path, PROJECT_ID_PATH)?.[1] || ''
  const project = database.projects.find((item) => item.id === projectId)
  if (!project) throw new ApiError(404, 'NOT_FOUND', '项目不存在')
  if (!project.archived) throw new ApiError(409, 'PROJECT_ARCHIVE_REQUIRED', '请先归档项目后再删除')
  database.projects = database.projects.filter((item) => item.id !== projectId)
  return null
}

function handleArchive(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, ARCHIVE_PATH)
  const workspaceId = match?.[1] || ''
  const archived = match?.[2] === 'archive'
  const workspace = database.workspaces.find((item) => item.id === workspaceId)
  if (!workspace) throw new ApiError(404, 'NOT_FOUND', '工作区不存在')
  ensureProjectWritable(database, workspace.projectId)
  workspace.archived = archived
  return clone(workspace)
}

function handleDelete(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, WORKSPACE_ID_PATH)?.[1]
  ensureWorkspaceWritable(database, workspaceId || '')
  database.workspaces = database.workspaces.filter((workspace) => workspace.id !== workspaceId)
  database.snapshots = database.snapshots.filter((snapshot) => snapshot.workspaceId !== workspaceId)
  return { deleted: true }
}

/**
 * 查询工作区快照。
 * @param request 查询请求
 * @param database Mock 数据库
 * @return 快照列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleListSnapshots(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, SNAPSHOT_PATH)?.[1]
  return clone(database.snapshots.filter((snapshot) => snapshot.workspaceId === workspaceId))
}

function syncStatusFor(database: MockDatabase, workspaceId: string): WorkspaceSyncStatusRecord[] {
  ensureWorkspaceWritable(database, workspaceId)
  return database.syncStatuses[workspaceId] ?? [
    { scopeDir: 'references', state: 'synced', pendingCount: 0, lastSyncedAt: null, failedCount: 0 },
    { scopeDir: 'artifacts', state: 'synced', pendingCount: 0, lastSyncedAt: null, failedCount: 0 },
  ]
}

function handleSyncStatus(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, SYNC_STATUS_PATH)?.[1] || ''
  return clone(syncStatusFor(database, workspaceId))
}

function handleSyncRetry(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, SYNC_RETRY_PATH)?.[1] || ''
  const statuses = syncStatusFor(database, workspaceId)
  const scopeDir = readBody<{ scopeDir?: WorkspaceSyncScope }>(request).scopeDir
  if (scopeDir !== 'references' && scopeDir !== 'artifacts') {
    throw new ApiError(400, 'VALIDATION_ERROR', 'scopeDir 只能是 references 或 artifacts')
  }
  const current = statuses.find((status) => status.scopeDir === scopeDir)
  if (!current) throw new ApiError(404, 'NOT_FOUND', '同步状态不存在')
  const retriedCount = current.failedCount
  const next: WorkspaceSyncStatusRecord = { ...current, state: 'synced', pendingCount: 0, failedCount: 0, lastSyncedAt: new Date().toISOString() }
  database.syncStatuses[workspaceId] = statuses.map((status) => status.scopeDir === scopeDir ? next : status)
  return { scopeDir, retriedCount, status: clone(next) }
}

function handleListWorkspaceMaterials(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, MATERIALS_PATH)?.[1] || ''
  ensureWorkspaceWritable(database, workspaceId)
  return clone(database.materialsByWorkspace[workspaceId] || [])
}

function handleUploadWorkspaceMaterials(request: ApiRequest, database: MockDatabase): WorkspaceMaterialUploadResponse {
  const workspaceId = getPathMatch(request.path, MATERIALS_PATH)?.[1] || ''
  ensureWorkspaceWritable(database, workspaceId)
  const form = request.body instanceof FormData ? request.body : null
  const files = (form?.getAll('files') || []).filter((file): file is File => file instanceof File)
  const existing = database.materialsByWorkspace[workspaceId] || []
  const uploaded = files.map((file) => {
    const duplicate = existing.some((item) => item.filename === file.name)
    if (duplicate) {
      return {
        filename: file.name, path: '', size: file.size, status: 'FAILED' as const,
        errorCode: 'CONFLICT', message: '同名资料已存在', retryable: false,
      }
    }
    const material: WorkspaceMaterialRecord = {
      filename: file.name, path: `references/raw/${file.name}`, size: file.size,
    }
    existing.push(material)
    return { ...material, status: 'UPLOADED' as const, errorCode: null, message: null, retryable: false }
  })
  database.materialsByWorkspace[workspaceId] = existing
  return {
    files: uploaded,
    uploadedCount: uploaded.filter((item) => item.status === 'UPLOADED').length,
    failedCount: uploaded.filter((item) => item.status === 'FAILED').length,
  }
}

function versionsFor(database: MockDatabase, workspaceId: string, scopeDir: WorkspaceSyncScope) {
  ensureWorkspaceWritable(database, workspaceId)
  return (database.versions[workspaceId] || []).filter((version) => version.scopeDir === scopeDir).sort((left, right) => right.versionNo - left.versionNo)
}

function handleListVersions(request: ApiRequest, database: MockDatabase): WorkspaceVersionListResponse {
  const workspaceId = getPathMatch(request.path, VERSION_PATH)?.[1] || ''
  const scopeDir = readBody<{ scopeDir?: WorkspaceSyncScope }>(request).scopeDir || request.query?.scopeDir as WorkspaceSyncScope
  if (scopeDir !== 'references' && scopeDir !== 'artifacts') throw new ApiError(400, 'VALIDATION_ERROR', 'scopeDir 只能是 references 或 artifacts')
  const page = Number(request.query?.page ?? 0)
  const size = Number(request.query?.size ?? 20)
  const items = versionsFor(database, workspaceId, scopeDir)
  const start = page * size
  return { items: clone(items.slice(start, start + size)), page, size, totalElements: items.length, totalPages: items.length ? Math.ceil(items.length / size) : 0 }
}

function handleCreateVersion(request: ApiRequest, database: MockDatabase): WorkspaceVersionSummary {
  const workspaceId = getPathMatch(request.path, VERSION_PATH)?.[1] || ''
  ensureWorkspaceWritable(database, workspaceId)
  const input = readBody<{ scopeDir?: WorkspaceSyncScope; label?: string }>(request)
  if (input.scopeDir !== 'references' && input.scopeDir !== 'artifacts') throw new ApiError(400, 'VALIDATION_ERROR', 'scopeDir 只能是 references 或 artifacts')
  const current = versionsFor(database, workspaceId, input.scopeDir)
  if (current.length >= 5) throw new ApiError(409, 'VERSION_LIMIT_REACHED', '版本数量已达到上限，请先淘汰旧版本。')
  const nextNo = current.reduce((max, version) => Math.max(max, version.versionNo), 0) + 1
  const created: WorkspaceVersionSummary = {
    id: createId('version'), scopeDir: input.scopeDir, kind: 'manual', versionNo: nextNo,
    label: input.label?.trim() || null, fileCount: 2, totalBytes: 220, manifestHash: `mock-hash-v${nextNo}`,
    createdBy: 'admin', createdAt: new Date().toISOString(),
  }
  database.versions[workspaceId] = [...(database.versions[workspaceId] || []), created]
  return clone(created)
}

function handleVersionDetail(request: ApiRequest, database: MockDatabase): WorkspaceVersionDetailResponse {
  const match = getPathMatch(request.path, VERSION_DETAIL_PATH)
  const workspaceId = match?.[1] || ''
  const version = database.versions[workspaceId]?.find((item) => item.id === match?.[2])
  if (!version) throw new ApiError(404, 'NOT_FOUND', '版本不存在')
  const files: WorkspaceVersionFile[] = [
    { path: '需求说明.md', blobHash: `${version.manifestHash}-a`, sizeBytes: 140, blobIndexed: true },
    { path: '流程图.json', blobHash: `${version.manifestHash}-b`, sizeBytes: 80, blobIndexed: true },
  ]
  const page = Number(request.query?.page ?? 0)
  const size = Number(request.query?.size ?? 50)
  return { version: clone(version), files: files.slice(page * size, page * size + size), page, size, totalElements: files.length, totalPages: files.length ? Math.ceil(files.length / size) : 0 }
}

function handleDeleteVersion(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, VERSION_DETAIL_PATH)
  const workspaceId = match?.[1] || ''
  const version = database.versions[workspaceId]?.find((item) => item.id === match?.[2])
  if (!version) throw new ApiError(404, 'NOT_FOUND', '版本不存在')
  if (version.kind === 'baseline') throw new ApiError(400, 'BASELINE_IMMUTABLE', '基线版本不可删除')
  database.versions[workspaceId] = (database.versions[workspaceId] || []).filter((item) => item.id !== version.id)
  return null
}

function handleRestoreVersion(request: ApiRequest, database: MockDatabase): WorkspaceVersionRestoreResponse {
  const match = getPathMatch(request.path, VERSION_RESTORE_PATH)
  const workspaceId = match?.[1] || ''
  const version = database.versions[workspaceId]?.find((item) => item.id === match?.[2])
  if (!version) throw new ApiError(404, 'NOT_FOUND', '版本不存在')
  return {
    restoredVersionId: version.id, scopeDir: version.scopeDir, snapshotVersionId: readBody<{ snapshotCurrent?: boolean }>(request).snapshotCurrent === false ? null : 'mock-snapshot-current',
    overwrittenFileCount: version.fileCount, overwrittenBytes: version.totalBytes, queuedChangeCount: version.fileCount,
    checkpointScheduled: true, restoredAt: new Date().toISOString(),
  }
}

function diffFilesFor(request: ApiRequest): WorkspaceDiffFile[] {
  const from = String(request.query?.from || '')
  const to = String(request.query?.to || '')
  if (from === to) return []
  return [
    { path: '需求说明.md', changeType: 'modified', addLines: 0, delLines: 0, sizeFrom: 140, sizeTo: 178, binary: false, truncated: false, contentDeferred: true },
    { path: '流程图.json', changeType: 'added', addLines: 0, delLines: 0, sizeFrom: 0, sizeTo: 80, binary: false, truncated: false, contentDeferred: true },
  ]
}

function handleDiff(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, DIFF_PATH)?.[1] || ''
  ensureWorkspaceWritable(database, workspaceId)
  const items = diffFilesFor(request)
  const page = Number(request.query?.page ?? 0)
  const size = Number(request.query?.size ?? 50)
  return { items: items.slice(page * size, page * size + size), page, size, totalElements: items.length, totalPages: items.length ? Math.ceil(items.length / size) : 0 }
}

function handleDiffFile(request: ApiRequest, database: MockDatabase): WorkspaceDiffContentResponse {
  const workspaceId = getPathMatch(request.path, DIFF_FILE_PATH)?.[1] || ''
  ensureWorkspaceWritable(database, workspaceId)
  const path = String(request.query?.path || '')
  if (path === '流程图.json') return { path, fromContent: null, toContent: '{"nodes":2}\n', truncated: false, binary: false, sizeFrom: 0, sizeTo: 14, addLines: 1, delLines: 0 }
  return { path, fromContent: '# 原需求\n保留旧流程。\n', toContent: '# 新需求\n增加校验流程。\n', truncated: false, binary: false, sizeFrom: 25, sizeTo: 30, addLines: 1, delLines: 1 }
}

/**
 * 创建工作区快照。
 * @param request 创建请求
 * @param database Mock 数据库
 * @return 新快照
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleCreateSnapshot(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, SNAPSHOT_PATH)?.[1]
  const name = readBody<{ name?: string }>(request).name?.trim()
  if (!workspaceId || !name) throw new ApiError(400, 'INVALID_SNAPSHOT', '快照名称不能为空')
  ensureWorkspaceWritable(database, workspaceId)
  const snapshot: WorkspaceSnapshot = { id: createId('snapshot'), workspaceId, name, createdAt: '刚刚', size: '计算中' }
  database.snapshots.unshift(snapshot)
  return clone(snapshot)
}

/**
 * 恢复工作区快照。
 * @param request 恢复请求
 * @param database Mock 数据库
 * @return 恢复后的工作区
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleRestore(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, RESTORE_PATH)
  const workspace = ensureWorkspaceWritable(database, match?.[1] || '')
  const snapshot = database.snapshots.find((item) => item.id === match?.[2] && item.workspaceId === match?.[1])
  if (!workspace || !snapshot) throw new ApiError(404, 'SNAPSHOT_NOT_FOUND', '快照不存在')
  Object.assign(workspace, { status: 'ready', updatedAt: '刚刚', agentTask: undefined })
  return clone(workspace)
}

/**
 * 获取 Coding 工作区数据。
 * @param request Coding 请求
 * @param database Mock 数据库
 * @return Coding 工作区数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleCoding(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, CODING_PATH)?.[1] || 'workspace-main'
  ensureWorkspaceWritable(database, workspaceId)
  return { files: clone(database.codingFilesByWorkspace[workspaceId] || codingFilesByWorkspace['workspace-main']), terminalLines: clone(terminalFixtures), diffLines: clone(diffFixtures) }
}

/**
 * 执行终端命令并返回输出。
 * @param request 终端请求
 * @return 终端输出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleTerminal(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, TERMINAL_PATH)?.[1] || 'workspace-main'
  ensureWorkspaceWritable(database, workspaceId)
  const command = readBody<{ command?: string }>(request).command?.trim()
  if (!command) throw new ApiError(400, 'INVALID_COMMAND', '命令不能为空')
  return [{ id: createId('terminal'), type: 'output', content: `正在执行 ${command}…` }, { id: createId('terminal'), type: 'success', content: '✓ 命令执行完成，所有检查通过' }] as const
}

// ---------------------------------------------------------------- 工作区终端（虚拟根沙箱 mock）

type MockFsNode = { [name: string]: MockFsNode | string }

const TERMINAL_MOCK_FS: MockFsNode = {
  references: {
    '原始需求-订单重构.md': '# 订单服务重构需求\n## 背景\n单体订单模块耦合严重，拆单与库存回滚边界不清。\n## 目标\n完成订单服务拆分并通过部署验收。\n',
    '现状流程图.png': 'BINARY',
  },
  artifacts: { 'prd-v1.md': '# PRD v1（已驳回）\n' },
  git: { src: { 'App.vue': '<template><div>order</div></template>\n' }, 'README.md': '# order-service\n' },
}

const TERMINAL_HELP = '可用命令（仅在当前工作区内执行）：\n  ls [-l] [路径]  cd [路径]  pwd  cat <文件>\n  head/tail [-n N] <文件>  tree [路径]  find [路径] -name <模式>\n  clear  help\n'

function terminalResolve(cwd: string, arg?: string | null): string {
  const segments: string[] = []
  const push = (path: string) => {
    for (const segment of path.split('/')) {
      if (!segment || segment === '.') continue
      if (segment === '..') segments.pop()
      else segments.push(segment)
    }
  }
  if (!arg || !arg.startsWith('/')) push(cwd)
  if (arg) push(arg)
  return segments.length ? `/${segments.join('/')}` : '/'
}

function terminalNode(virtual: string): MockFsNode | string | null {
  if (virtual === '/') return TERMINAL_MOCK_FS
  let node: MockFsNode | string = TERMINAL_MOCK_FS
  for (const segment of virtual.slice(1).split('/')) {
    if (typeof node === 'string') return null
    const next: MockFsNode | string | undefined = node[segment]
    if (next === undefined) return null
    node = next
  }
  return node
}

function terminalList(virtual: string, node: MockFsNode): string {
  const names = Object.entries(node).map(([name, value]) => (typeof value === 'string' ? name : `${name}/`))
  return names.length ? `${names.join('  ')}\n` : '（空目录）\n'
}

function terminalTree(virtual: string, node: MockFsNode, prefix = '', depth = 3): string {
  if (depth <= 0) return ''
  const entries = Object.entries(node)
  return entries.map(([name, value], index) => {
    const last = index === entries.length - 1
    const line = `${prefix}${last ? '└── ' : '├── '}${typeof value === 'string' ? name : `${name}/`}\n`
    return typeof value === 'string' ? line : line + terminalTree(virtual, value, `${prefix}${last ? '    ' : '│   '}`, depth - 1)
  }).join('')
}

/**
 * 执行工作区终端命令（白名单 + 虚拟根沙箱）。
 * @param request 终端执行请求
 * @return 终端执行结果
 */
function handleTerminalExec(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, TERMINAL_EXEC_PATH)?.[1] || 'workspace-main'
  ensureWorkspaceWritable(database, workspaceId)
  const body = readBody<{ command?: string; cwd?: string }>(request)
  const command = body.command?.trim()
  if (!command) throw new ApiError(400, 'VALIDATION_ERROR', '命令不能为空')
  const cwd = terminalResolve('/', body.cwd || '/')
  const tokens = command.split(/\s+/)
  const [name, ...args] = tokens
  const pathArg = args.find((arg) => !arg.startsWith('-'))
  const target = terminalResolve(cwd, pathArg)
  const node = terminalNode(target)
  const fail = (message: string, exitCode = 1) => ({ output: `✗ ${message}\n`, cwd, exitCode, truncated: false })

  switch (name) {
    case 'help': return { output: TERMINAL_HELP, cwd, exitCode: 0, truncated: false }
    case 'pwd': return { output: `${cwd}\n`, cwd, exitCode: 0, truncated: false }
    case 'clear': return { output: '', cwd, exitCode: 0, truncated: false }
    case 'cd': {
      const next = terminalResolve(cwd, args[0] || '/')
      const nextNode = terminalNode(next)
      if (nextNode === null || typeof nextNode === 'string') return fail(`目录不存在：${next}`)
      return { output: '', cwd: next, exitCode: 0, truncated: false }
    }
    case 'ls': {
      if (node === null) return fail(`路径不存在：${target}`)
      if (typeof node === 'string') return { output: `${target.split('/').pop()}\n`, cwd, exitCode: 0, truncated: false }
      return { output: terminalList(target, node), cwd, exitCode: 0, truncated: false }
    }
    case 'cat':
    case 'head':
    case 'tail': {
      if (typeof node !== 'string') return fail(`文件不存在：${target}`)
      if (node === 'BINARY') return fail('二进制文件不支持在终端查看，可用 download 下载。')
      const lines = node.split('\n')
      const nFlag = args.findIndex((arg) => arg === '-n')
      const count = nFlag >= 0 ? Math.min(Number(args[nFlag + 1]) || 10, 500) : name === 'cat' ? lines.length : 10
      const selected = name === 'tail' ? lines.slice(-count) : lines.slice(0, count)
      return { output: `${selected.join('\n')}\n`, cwd, exitCode: 0, truncated: false }
    }
    case 'tree': {
      if (node === null || typeof node === 'string') return fail(`目录不存在：${target}`)
      return { output: `${target}\n${terminalTree(target, node)}`, cwd, exitCode: 0, truncated: false }
    }
    case 'find': {
      const pattern = args[args.indexOf('-name') + 1] || '*'
      const regex = new RegExp(`^${pattern.replace(/\./g, '\\.').replace(/\*/g, '.*')}$`)
      const hits: string[] = []
      const walk = (base: string, dir: MockFsNode) => {
        for (const [childName, value] of Object.entries(dir)) {
          const childPath = `${base === '/' ? '' : base}/${childName}`
          if (regex.test(childName)) hits.push(childPath)
          if (typeof value !== 'string') walk(childPath, value)
        }
      }
      if (node === null || typeof node === 'string') return fail(`路径不存在：${target}`)
      walk(target, node)
      return { output: hits.length ? `${hits.join('\n')}\n` : '（无匹配结果）\n', cwd, exitCode: 0, truncated: false }
    }
    default:
      return { output: `✗ 命令不在白名单内：${name}\n输入 help 查看可用命令。\n`, cwd, exitCode: 127, truncated: false }
  }
}

/**
 * 保存工作区文件。
 * @param request 保存请求
 * @param database Mock 数据库
 * @return 保存后的文件
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleSaveFile(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, FILE_PATH)
  const body = readBody<CodingFile>(request)
  if (body.content?.includes('SAVE_FAILED')) throw new ApiError(422, 'SAVE_FAILED', '模拟保存失败')
  const workspaceId = match?.[1] || 'workspace-main'
  ensureWorkspaceWritable(database, workspaceId)
  const files = database.codingFilesByWorkspace[workspaceId] || []
  const savedFile = { ...body, saveStatus: 'saved' as const }
  const exists = files.some((file) => file.id === savedFile.id || file.path === savedFile.path)
  database.codingFilesByWorkspace[workspaceId] = exists
    ? files.map((file) => (file.id === match?.[2] || file.path === savedFile.path) ? savedFile : file)
    : [...files, savedFile]
  return clone(savedFile)
}

/**
 * 删除工作区文件或目录（目录递归移除）。
 * @param request 删除请求
 * @param database Mock 数据库
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function handleDeleteFile(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, FILE_PATH)
  const workspaceId = match?.[1] || 'workspace-main'
  const fileId = match?.[2] || ''
  ensureWorkspaceWritable(database, workspaceId)
  const files = database.codingFilesByWorkspace[workspaceId] || []
  const target = files.find((file) => file.id === fileId)
  if (!target) throw new ApiError(404, 'NOT_FOUND', '文件不存在或已被删除')
  if (target.path.split('/').includes('.git')) throw new ApiError(400, 'FORBIDDEN_PATH', '不允许删除 .git 元数据')
  database.codingFilesByWorkspace[workspaceId] = files.filter((file) => file.id !== fileId && !(target.kind === 'folder' && (file.path === target.path || file.path.startsWith(`${target.path}/`))))
  return null
}

/**
 * 返回快速会话分页数据，模拟后端的零基页码契约。
 * @param request 会话列表请求
 * @param database Mock 数据库
 * @return 会话分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleListQuickSessions(request: ApiRequest, database: MockDatabase) {
  const query = String(request.query?.q ?? '').trim().toLowerCase()
  const tagId = String(request.query?.tagId ?? '')
  const status = String(request.query?.status ?? 'ACTIVE')
  const page = Math.max(QUICK_SESSION_DEFAULT_PAGE, Number(request.query?.page ?? QUICK_SESSION_DEFAULT_PAGE))
  const size = Math.min(QUICK_SESSION_MAX_SIZE, Math.max(QUICK_SESSION_MIN_SIZE, Number(request.query?.size ?? QUICK_SESSION_DEFAULT_SIZE)))
  const filtered = filterQuickSessions(database.quickSessions, { query, tagId, status })
  return paginateQuickSessions(filtered, page, size)
}

/**
 * 按查询条件筛选快速会话。
 * @param sessions 快速会话列表
 * @param filters 查询条件
 * @return 筛选后的会话列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function filterQuickSessions(sessions: MockQuickSession[], filters: { query: string; tagId: string; status: string }) {
  return sessions.filter((session) => {
    const matchesStatus = session.status === filters.status
    const matchesQuery = !filters.query || [session.title, session.messageSummary].some((value) => value.toLowerCase().includes(filters.query))
    const matchesTag = !filters.tagId || session.tags.some((tag) => tag.id === filters.tagId)
    return matchesStatus && matchesQuery && matchesTag
  })
}

/**
 * 将快速会话列表裁剪为后端分页结构。
 * @param sessions 筛选后的会话列表
 * @param page 零基页码
 * @param size 分页大小
 * @return 后端分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function paginateQuickSessions(sessions: MockQuickSession[], page: number, size: number) {
  const start = page * size
  return {
    items: clone(sessions.slice(start, start + size)).map(({ messageSummary: _messageSummary, ...card }) => card),
    page,
    size,
    totalElements: sessions.length,
    totalPages: sessions.length ? Math.ceil(sessions.length / size) : 0,
    hasNext: start + size < sessions.length,
  }
}

/**
 * 获取可变的快速会话记录。
 * @param database Mock 数据库
 * @param id 会话标识
 * @return 可变会话记录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function ensureQuickSession(database: MockDatabase, id: string): MockQuickSession {
  const session = database.quickSessions.find((item) => item.id === id)
  if (!session) throw new ApiError(404, 'SESSION_NOT_FOUND', '会话不存在')
  return session
}

/**
 * 创建默认标题的快速会话 Mock 记录。
 * @param request 创建请求
 * @param database Mock 数据库
 * @return 新会话记录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleCreateQuickSession(request: ApiRequest, database: MockDatabase) {
  const input = readBody<{ name?: string; type?: string }>(request)
  const now = new Date().toISOString()
  const session: MockQuickSession = {
    id: createId('quick-session'),
    title: input.name?.trim() || '新会话',
    titleSource: input.name?.trim() ? 'MANUAL' : 'DEFAULT',
    status: 'ACTIVE',
    workspaceId: createId(`quick-workspace-${input.type || 'blank'}`),
    forkedFromId: null,
    lastMessageAt: null,
    updatedAt: now,
    messageSummary: '',
    tags: [],
  }
  database.quickSessions.unshift(session)
  return clone(session)
}

/**
 * 返回快速会话详情。
 * @param request 详情请求
 * @param database Mock 数据库
 * @return 会话记录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleGetQuickSession(request: ApiRequest, database: MockDatabase) {
  const id = getPathMatch(request.path, QUICK_SESSION_ID_PATH)?.[1] ?? ''
  return clone(ensureQuickSession(database, id))
}

/**
 * 保存快速会话手动名称。
 * @param request 更新请求
 * @param database Mock 数据库
 * @return 更新后的会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleRenameQuickSession(request: ApiRequest, database: MockDatabase) {
  const id = getPathMatch(request.path, QUICK_SESSION_ID_PATH)?.[1] ?? ''
  const session = ensureQuickSession(database, id)
  const title = String(readBody<{ title?: string }>(request).title ?? '').trim()
  if (!title) throw new ApiError(400, 'VALIDATION_ERROR', '会话名称不能为空')
  session.title = title
  session.titleSource = 'MANUAL'
  session.updatedAt = new Date().toISOString()
  return clone(session)
}

/**
 * 更新快速会话的归档状态。
 * @param request 状态请求
 * @param database Mock 数据库
 * @param status 目标状态
 * @return 更新后的会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleQuickSessionStatus(request: ApiRequest, database: MockDatabase, status: 'ACTIVE' | 'ARCHIVED') {
  const pattern = status === 'ARCHIVED' ? QUICK_SESSION_ARCHIVE_PATH : QUICK_SESSION_RESTORE_PATH
  const id = getPathMatch(request.path, pattern)?.[1] ?? ''
  const session = ensureQuickSession(database, id)
  session.status = status
  session.updatedAt = new Date().toISOString()
  return clone(session)
}

/**
 * 删除已归档的快速会话 Mock 记录。
 * @param request 删除请求
 * @param database Mock 数据库
 * @return 空响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
function handleDeleteQuickSession(request: ApiRequest, database: MockDatabase) {
  const id = getPathMatch(request.path, QUICK_SESSION_ID_PATH)?.[1] ?? ''
  const session = ensureQuickSession(database, id)
  if (session.status !== 'ARCHIVED') throw new ApiError(409, 'CONFLICT', '仅归档会话允许永久删除')
  database.quickSessions = database.quickSessions.filter((item) => item.id !== id)
  return null
}

/**
 * Fork 快速会话并保留原会话的完整展示上下文。
 * @param request Fork 请求
 * @param database Mock 数据库
 * @return Fork 后的会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleForkQuickSession(request: ApiRequest, database: MockDatabase) {
  const id = getPathMatch(request.path, QUICK_SESSION_FORK_PATH)?.[1] ?? ''
  const source = ensureQuickSession(database, id)
  const forked: MockQuickSession = {
    ...clone(source),
    id: createId('quick-session'),
    workspaceId: createId('quick-workspace-fork'),
    forkedFromId: source.id,
    status: 'ACTIVE',
    updatedAt: new Date().toISOString(),
    tags: clone(source.tags),
  }
  database.quickSessions.unshift(forked)
  return clone(forked)
}

function personalSkillFingerprint(database: MockDatabase): string {
  return database.personalSkills
    .map((skill) => `${skill.id}:${skill.version}:${skill.sha256}`)
    .sort()
    .join('|') || 'empty'
}

function handleSyncPersonalSkills(request: ApiRequest, database: MockDatabase) {
  const sessionId = getPathMatch(request.path, PERSONAL_SKILL_SYNC_PATH)?.[1] ?? ''
  const fingerprint = personalSkillFingerprint(database)
  const changed = database.personalSkillFingerprints[sessionId] !== fingerprint
  database.personalSkillFingerprints[sessionId] = fingerprint
  return { sessionId, fingerprint, changed, skillVersion: database.personalSkillVersion }
}

function handleListPersonalSkills(_request: ApiRequest, database: MockDatabase) {
  return clone(database.personalSkills)
}

function handleUploadPersonalSkill(request: ApiRequest, database: MockDatabase) {
  const file = request.body instanceof FormData ? request.body.get('file') : null
  const filename = file instanceof File ? file.name : 'personal-skill.zip'
  const skill: SkillResource = {
    id: createId('personal-skill'),
    name: filename.replace(/\.zip$/i, '') || '个人 Skill',
    description: 'Mock 个人 Skill（已直接可用）',
    tags: [],
    originalFilename: filename,
    contentType: file instanceof File && file.type ? file.type : 'application/zip',
    fileSize: file instanceof File ? file.size : 0,
    sha256: `mock-${filename}`,
    version: 1,
    lockVersion: 1,
    reviewStatus: 'APPROVED',
    reviewComment: null,
    reviewedBy: 'mock',
    reviewedAt: new Date().toISOString(),
    enabled: true,
    publicationStatus: 'OFFLINE',
    current: true,
    resourceLockVersion: 1,
    globalReferenced: false,
    personal: true,
  }
  database.personalSkills = [skill, ...database.personalSkills.filter((item) => item.name !== skill.name)]
  database.personalSkillVersion += 1
  return { skills: [clone(skill)] }
}

function handleRemovePersonalSkill(request: ApiRequest, database: MockDatabase) {
  const id = getPathMatch(request.path, PERSONAL_SKILL_ID_PATH)?.[1] ?? ''
  const skill = database.personalSkills.find((item) => item.id === id)
  if (!skill) throw new ApiError(404, 'NOT_FOUND', '个人 Skill 不存在')
  if (skill.personal) throw new ApiError(409, 'INVALID_STATE', '上传的个人 Skill 不支持移除')
  database.personalSkills = database.personalSkills.filter((item) => item.id !== id)
  database.personalSkillVersion += 1
  return null
}

/**
 * 返回用户会话标签。
 * @param _request 标签列表请求
 * @param database Mock 数据库
 * @return 标签列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleListSessionTags(_request: ApiRequest, database: MockDatabase) {
  return clone(database.sessionTags)
}

/**
 * 创建会话标签。
 * @param request 创建请求
 * @param database Mock 数据库
 * @return 新标签
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleCreateSessionTag(request: ApiRequest, database: MockDatabase) {
  const input = readBody<MockSessionTag>(request)
  const tag = { id: createId('tag'), name: String(input.name ?? '').trim(), color: input.color || '#18a058' }
  if (!tag.name) throw new ApiError(400, 'VALIDATION_ERROR', '标签名称不能为空')
  database.sessionTags.push(tag)
  return clone(tag)
}

/**
 * 更新会话标签。
 * @param request 更新请求
 * @param database Mock 数据库
 * @return 更新后的标签
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleUpdateSessionTag(request: ApiRequest, database: MockDatabase) {
  const id = getPathMatch(request.path, SESSION_TAG_ID_PATH)?.[1] ?? ''
  const tag = database.sessionTags.find((item) => item.id === id)
  if (!tag) throw new ApiError(404, 'TAG_NOT_FOUND', '标签不存在')
  const input = readBody<MockSessionTag>(request)
  tag.name = String(input.name ?? tag.name).trim()
  tag.color = input.color || tag.color
  database.quickSessions.forEach((session) => {
    session.tags = session.tags.map((item) => item.id === id ? clone(tag) : item)
  })
  return clone(tag)
}

/**
 * 删除会话标签并解除所有绑定。
 * @param request 删除请求
 * @param database Mock 数据库
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleDeleteSessionTag(request: ApiRequest, database: MockDatabase) {
  const id = getPathMatch(request.path, SESSION_TAG_ID_PATH)?.[1] ?? ''
  database.sessionTags = database.sessionTags.filter((tag) => tag.id !== id)
  database.quickSessions.forEach((session) => {
    session.tags = session.tags.filter((tag) => tag.id !== id)
  })
  return null
}

/**
 * 绑定或解除会话标签。
 * @param request 绑定请求
 * @param database Mock 数据库
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleSessionTagBinding(request: ApiRequest, database: MockDatabase) {
  const match = getPathMatch(request.path, SESSION_TAG_ATTACH_PATH)
  const session = ensureQuickSession(database, match?.[1] ?? '')
  const tag = database.sessionTags.find((item) => item.id === match?.[2])
  if (!tag) throw new ApiError(404, 'TAG_NOT_FOUND', '标签不存在')
  if (request.method === 'PUT' && !session.tags.some((item) => item.id === tag.id)) session.tags.push(clone(tag))
  if (request.method === 'DELETE') session.tags = session.tags.filter((item) => item.id !== tag.id)
  return null
}

/**
 * 创建核心页面使用的 Mock 路由处理器集合。
 * @return Mock 路由处理器集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createCoreHandlers(): MockRoute[] {
  return [
    ...createAuditHandlers(),
    ...createDashboardHandlers(),
    ...createOrganizationHandlers(),
    ...createAuthHandlers(),
    ...createSessionMonitorHandlers(),
    { method: 'GET', pattern: MODEL_PATH, handler: handleListModels },
    { method: 'POST', pattern: MODEL_PATH, handler: handleCreateModel },
    { method: 'PUT', pattern: MODEL_ID_PATH, handler: handleUpdateModel },
    { method: 'DELETE', pattern: MODEL_ID_PATH, handler: handleDeleteModel },
    { method: 'POST', pattern: MODEL_ENABLED_PATH, handler: handleSetModelEnabled },
    { method: 'POST', pattern: MODEL_PROBE_PATH, handler: handleProbeModel },
    { method: 'GET', pattern: MCP_PATH, handler: handleListMcps },
    { method: 'POST', pattern: MCP_PATH, handler: handleUploadMcp },
    { method: 'POST', pattern: MCP_REVIEW_PATH, handler: handleReviewMcp },
    { method: 'POST', pattern: MCP_ENABLED_PATH, handler: handleSetMcpEnabled },
    { method: 'DELETE', pattern: MCP_ID_PATH, handler: handleDeleteMcp },
    { method: 'GET', pattern: PLATFORM_ROOT_STATUS_PATH, handler: getPlatformRootStatus },
    { method: 'GET', pattern: PLATFORM_SETTINGS_PATH, handler: getPlatformSettings },
    { method: 'PUT', pattern: PLATFORM_SETTINGS_PATH, handler: updatePlatformSettings },
    { method: 'GET', pattern: QUICK_SESSION_PATH, handler: handleListQuickSessions },
    { method: 'POST', pattern: QUICK_SESSION_PATH, handler: handleCreateQuickSession },
    { method: 'GET', pattern: QUICK_SESSION_ID_PATH, handler: handleGetQuickSession },
    { method: 'PATCH', pattern: QUICK_SESSION_ID_PATH, handler: handleRenameQuickSession },
    { method: 'DELETE', pattern: QUICK_SESSION_ID_PATH, handler: handleDeleteQuickSession },
    { method: 'POST', pattern: QUICK_SESSION_ARCHIVE_PATH, handler: (request, database) => handleQuickSessionStatus(request, database, 'ARCHIVED') },
    { method: 'POST', pattern: QUICK_SESSION_RESTORE_PATH, handler: (request, database) => handleQuickSessionStatus(request, database, 'ACTIVE') },
    { method: 'POST', pattern: QUICK_SESSION_FORK_PATH, handler: handleForkQuickSession },
    { method: 'POST', pattern: PERSONAL_SKILL_SYNC_PATH, handler: handleSyncPersonalSkills },
    { method: 'GET', pattern: PERSONAL_SKILLS_PATH, handler: handleListPersonalSkills },
    { method: 'POST', pattern: PERSONAL_SKILLS_PATH, handler: handleUploadPersonalSkill },
    { method: 'DELETE', pattern: PERSONAL_SKILL_ID_PATH, handler: handleRemovePersonalSkill },
    { method: 'GET', pattern: SESSION_TAG_PATH, handler: handleListSessionTags },
    { method: 'POST', pattern: SESSION_TAG_PATH, handler: handleCreateSessionTag },
    { method: 'PATCH', pattern: SESSION_TAG_ID_PATH, handler: handleUpdateSessionTag },
    { method: 'DELETE', pattern: SESSION_TAG_ID_PATH, handler: handleDeleteSessionTag },
    { method: 'PUT', pattern: SESSION_TAG_ATTACH_PATH, handler: handleSessionTagBinding },
    { method: 'DELETE', pattern: SESSION_TAG_ATTACH_PATH, handler: handleSessionTagBinding },
    { method: 'GET', pattern: PROJECT_PATH, handler: handleListProjects },
    { method: 'GET', pattern: PROJECT_OPTIONS_PATH, handler: handleProjectOptions },
    { method: 'GET', pattern: PROJECT_SUMMARY_PATH, handler: handleProjectSummary },
    { method: 'GET', pattern: PROJECT_ID_PATH, handler: handleProjectDetail },
    { method: 'PATCH', pattern: PROJECT_METADATA_PATH, handler: handleProjectMetadataUpdate },
    { method: 'PUT', pattern: PROJECT_ID_PATH, handler: handleProjectUpdate },
    { method: 'DELETE', pattern: PROJECT_ID_PATH, handler: handleDeleteProject },
    { method: 'POST', pattern: PROJECT_PROVISION_PATH, handler: provisionProject },
    { method: 'POST', pattern: PROJECT_PATH, handler: createProject },
    { method: 'POST', pattern: PROJECT_ARCHIVE_PATH, handler: handleProjectArchive },
    { method: 'GET', pattern: PROJECT_MATERIALS_PATH, handler: handleListProjectMaterials },
    { method: 'POST', pattern: PROJECT_MATERIALS_PATH, handler: handleCreateProjectMaterial },
    { method: 'GET', pattern: PROJECT_MATERIAL_ID_PATH, handler: handleGetProjectMaterial },
    { method: 'PUT', pattern: PROJECT_MATERIAL_ID_PATH, handler: handleUpdateProjectMaterial },
    { method: 'POST', pattern: PROJECT_MATERIAL_LIFECYCLE_PATH, handler: handleProjectMaterialLifecycle },
    { method: 'GET', pattern: WORKSPACE_PATH, handler: handleListWorkspaces },
    { method: 'GET', pattern: WORKSPACE_ID_PATH, handler: handleWorkspaceDetail },
    { method: 'PATCH', pattern: RENAME_PATH, handler: handleWorkspaceRename },
    { method: 'GET', pattern: BRANCHES_PATH, handler: handleWorkspaceBranches },
    { method: 'GET', pattern: SESSION_PATH, handler: getSessionBinding },
    { method: 'POST', pattern: SESSION_ARCHIVE_PATH, handler: archiveSession },
    { method: 'POST', pattern: WORKSPACE_PERSONAL_SKILL_SYNC_PATH, handler: handleSyncWorkspacePersonalSkills },
    { method: 'POST', pattern: WORKSPACE_PATH, handler: createWorkspace },
    { method: 'POST', pattern: CLONE_PATH, handler: handleClone },
    { method: 'POST', pattern: ARCHIVE_PATH, handler: handleArchive },
    { method: 'POST', pattern: TASK_ACTION_PATH, handler: handleTaskAction },
    { method: 'DELETE', pattern: WORKSPACE_ID_PATH, handler: handleDelete },
    { method: 'GET', pattern: SNAPSHOT_PATH, handler: handleListSnapshots },
    { method: 'POST', pattern: SNAPSHOT_PATH, handler: handleCreateSnapshot },
    { method: 'POST', pattern: RESTORE_PATH, handler: handleRestore },
    { method: 'GET', pattern: SYNC_STATUS_PATH, handler: handleSyncStatus },
    { method: 'POST', pattern: SYNC_RETRY_PATH, handler: handleSyncRetry },
    { method: 'GET', pattern: MATERIALS_PATH, handler: handleListWorkspaceMaterials },
    { method: 'POST', pattern: MATERIALS_PATH, handler: handleUploadWorkspaceMaterials },
    { method: 'GET', pattern: VERSION_PATH, handler: handleListVersions },
    { method: 'POST', pattern: VERSION_PATH, handler: handleCreateVersion },
    { method: 'GET', pattern: VERSION_DETAIL_PATH, handler: handleVersionDetail },
    { method: 'DELETE', pattern: VERSION_DETAIL_PATH, handler: handleDeleteVersion },
    { method: 'POST', pattern: VERSION_RESTORE_PATH, handler: handleRestoreVersion },
    { method: 'GET', pattern: DIFF_FILE_PATH, handler: handleDiffFile },
    { method: 'GET', pattern: DIFF_PATH, handler: handleDiff },
    { method: 'GET', pattern: CODING_PATH, handler: handleCoding },
    { method: 'POST', pattern: TERMINAL_PATH, handler: handleTerminal },
    { method: 'POST', pattern: TERMINAL_EXEC_PATH, handler: handleTerminalExec },
    { method: 'PUT', pattern: FILE_PATH, handler: handleSaveFile },
    { method: 'DELETE', pattern: FILE_PATH, handler: handleDeleteFile },
  ]
}
