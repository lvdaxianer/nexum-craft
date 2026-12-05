import { ApiError, type ApiRequest } from '@/api/client'
import type { CodingFile } from '@/modules/coding/api'
import type { ProjectRecord } from '@/modules/project/stores/project.store'
import type { WorkspaceRecord, WorkspaceSnapshot, WorkspaceTask } from '@/modules/workspace/stores/workspace.store'
import type { DashboardActivity, DashboardProject } from '@/modules/dashboard/stores/dashboard.store'
import type { Department, OrganizationRole, OrganizationUser } from '@/modules/organization/stores/organization.store'
import type { ModelFormValues, ModelRecord, ModelType } from '@/modules/marketplace/stores/marketplace.store'
import type { PlatformSettingsRecord } from '@/modules/settings/api'
import { codingFilesByWorkspace, diffFixtures, terminalFixtures } from '../fixtures/coding.fixture'
import { dashboardActivityFixtures, dashboardProjectFixtures, dashboardStatsFixture } from '../fixtures/dashboard.fixture'
import { organizationDepartmentFixtures, organizationRoleFixtures, organizationUserFixtures } from '../fixtures/organization.fixture'
import { projectFixtures } from '../fixtures/project.fixture'
import { workspaceFixtures, workspaceSnapshotFixtures } from '../fixtures/workspace.fixture'
import { modelFixtures } from '../fixtures/marketplace.fixture'
import { createDashboardHandlers } from './dashboard.handlers'
import { createOrganizationHandlers } from './organization.handlers'
import { createAuthHandlers } from './auth.handlers'
const PROJECT_PATH = /^\/projects$/
const PROJECT_PROVISION_PATH = /^\/projects\/provision$/
const WORKSPACE_PATH = /^\/workspaces$/
const WORKSPACE_ID_PATH = /^\/workspaces\/([^/]+)$/
const SESSION_PATH = /^\/workspaces\/([^/]+)\/session$/
const SESSION_ARCHIVE_PATH = /^\/workspaces\/([^/]+)\/session\/archive$/
const CLONE_PATH = /^\/workspaces\/([^/]+)\/clone$/
const TASK_ACTION_PATH = /^\/workspaces\/([^/]+)\/tasks\/([^/]+)\/(cancel|retry)$/
const SNAPSHOT_PATH = /^\/workspaces\/([^/]+)\/snapshots$/
const RESTORE_PATH = /^\/workspaces\/([^/]+)\/snapshots\/([^/]+)\/restore$/
const CODING_PATH = /^\/workspaces\/([^/]+)\/coding$/
const TERMINAL_PATH = /^\/workspaces\/([^/]+)\/terminal$/
const FILE_PATH = /^\/workspaces\/([^/]+)\/files\/([^/]+)$/
const MODEL_PATH = /^\/models$/
const MODEL_ID_PATH = /^\/models\/([^/]+)$/
const MODEL_ENABLED_PATH = /^\/models\/([^/]+)\/enabled$/
const MODEL_PROBE_PATH = /^\/models\/([^/]+)\/probe$/
const PLATFORM_ROOT_STATUS_PATH = /^\/platform\/root-status$/
const PLATFORM_SETTINGS_PATH = /^\/platform\/settings$/
export interface MockDatabase {
  dashboardProjects: DashboardProject[]
  dashboardActivities: DashboardActivity[]
  dashboardActiveTaskCount: number
  departments: Department[]
  organizationUsers: OrganizationUser[]
  roles: OrganizationRole[]
  projects: ProjectRecord[]
  workspaces: WorkspaceRecord[]
  snapshots: WorkspaceSnapshot[]
  codingFilesByWorkspace: Record<string, CodingFile[]>
  models: ModelRecord[]
  platformSettings: PlatformSettingsRecord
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
): asserts input is ModelFormValues & { contextWindow: number } {
  if (!input.name.trim() || !input.provider || !input.accessUrl.trim() || !input.model.trim()) {
    throw new ApiError(400, 'VALIDATION_ERROR', '模型名称、服务来源、访问 URL 和模型标识不能为空')
  }
  if (typeof input.contextWindow !== 'number' || input.contextWindow < 1) {
    throw new ApiError(400, 'VALIDATION_ERROR', '上下文长度必须大于 0')
  }
  const duplicate = database.models.some((model) => model.id !== currentId && model.model.toLowerCase() === input.model.toLowerCase())
  if (duplicate) throw new ApiError(409, 'CONFLICT', '模型标识已存在')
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
  return {
    dashboardProjects: clone(dashboardProjectFixtures),
    dashboardActivities: clone(dashboardActivityFixtures),
    dashboardActiveTaskCount: dashboardStatsFixture.activeTaskCount,
    departments: clone(organizationDepartmentFixtures),
    organizationUsers: clone(organizationUserFixtures),
    roles: clone(organizationRoleFixtures),
    projects: clone(projectFixtures),
    workspaces: clone(workspaceFixtures),
    snapshots: clone(workspaceSnapshotFixtures),
    codingFilesByWorkspace: clone(codingFilesByWorkspace),
    models: clone(modelFixtures),
    platformSettings: {
      rootDirectory: '/data/nexum',
      runtime: 'docker',
      cpuQuota: 16,
      memoryQuota: 64,
      storageQuota: 500,
    },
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
 * 模拟项目初始化 Saga，并返回首个工作区和会话入口。
 * @param request 初始化请求
 * @param database Mock 数据库
 * @return 初始化结果
 */
function provisionProject(request: ApiRequest, database: MockDatabase) {
  const body = readBody<Pick<ProjectRecord, 'name' | 'description' | 'scenario' | 'type' | 'source' | 'textModelId' | 'multimodalModelId'>>(request)
  const project = createProject({ ...request, body: { ...body, scenario: body.scenario || 'delivery' } }, database)
  const workspaceId = createId('workspace')
  const workspacePath = `/data/nexum/${project.id}/${workspaceId}`
  const workspace: WorkspaceRecord = {
    id: workspaceId,
    name: `${project.name} 主工作区`,
    projectId: project.id,
    projectName: project.name,
    type: project.type,
    branch: project.type === 'git' ? 'main' : '无 Git 分支',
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
  const workspace = database.workspaces.find((item) => item.id === workspaceId)
  if (!workspace) throw new ApiError(404, 'NOT_FOUND', '工作区会话不存在')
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
    status: 'ACTIVE',
    sessionRoute: `/projects/${workspace.projectId}/workspaces/${workspaceId}/session`,
  }
}

function archiveSession(request: ApiRequest, database: MockDatabase) {
  return { ...getSessionBinding({ ...request, path: request.path.replace('/archive', '') }, database), status: 'ARCHIVED' }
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
  const workspace: WorkspaceRecord = { ...body, id: createId('workspace'), status: 'ready', updatedAt: '刚刚' }
  database.workspaces.unshift(workspace)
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
function cloneWorkspace(source: WorkspaceRecord, name: string): WorkspaceRecord {
  return { ...source, id: createId('workspace'), name, branch: source.type === 'git' ? `workspace/${name.replaceAll(' ', '-').toLowerCase()}` : source.branch, path: `${source.path}-clone`, status: 'ready', tags: ['克隆', ...source.tags.filter((tag) => tag !== 'Agent 运行中')], updatedAt: '刚刚', agentTask: undefined }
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
  const source = database.workspaces.find((workspace) => workspace.id === sourceId)
  const name = readBody<{ name?: string }>(request).name?.trim()
  if (!source || !name) throw new ApiError(404, 'WORKSPACE_NOT_FOUND', '工作区不存在')
  const workspace = cloneWorkspace(source, name)
  database.workspaces.unshift(workspace)
  return clone(workspace)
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
  const workspace = database.workspaces.find((item) => item.id === match?.[1])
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
function handleDelete(request: ApiRequest, database: MockDatabase) {
  const workspaceId = getPathMatch(request.path, WORKSPACE_ID_PATH)?.[1]
  if (!database.workspaces.some((workspace) => workspace.id === workspaceId)) throw new ApiError(404, 'WORKSPACE_NOT_FOUND', '工作区不存在')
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
  const workspace = database.workspaces.find((item) => item.id === match?.[1])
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
  return { files: clone(database.codingFilesByWorkspace[workspaceId] || codingFilesByWorkspace['workspace-main']), terminalLines: clone(terminalFixtures), diffLines: clone(diffFixtures) }
}

/**
 * 执行终端命令并返回输出。
 * @param request 终端请求
 * @return 终端输出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleTerminal(request: ApiRequest) {
  const command = readBody<{ command?: string }>(request).command?.trim()
  if (!command) throw new ApiError(400, 'INVALID_COMMAND', '命令不能为空')
  return [{ id: createId('terminal'), type: 'output', content: `正在执行 ${command}…` }, { id: createId('terminal'), type: 'success', content: '✓ 命令执行完成，所有检查通过' }] as const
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
  const files = database.codingFilesByWorkspace[workspaceId] || []
  const savedFile = { ...body, saveStatus: 'saved' as const }
  database.codingFilesByWorkspace[workspaceId] = files.map((file) => file.id === match?.[2] ? savedFile : file)
  return clone(savedFile)
}

/**
 * 创建核心页面使用的 Mock 路由处理器集合。
 * @return Mock 路由处理器集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createCoreHandlers(): MockRoute[] {
  return [
    ...createDashboardHandlers(),
    ...createOrganizationHandlers(),
    ...createAuthHandlers(),
    { method: 'GET', pattern: MODEL_PATH, handler: handleListModels },
    { method: 'POST', pattern: MODEL_PATH, handler: handleCreateModel },
    { method: 'PUT', pattern: MODEL_ID_PATH, handler: handleUpdateModel },
    { method: 'DELETE', pattern: MODEL_ID_PATH, handler: handleDeleteModel },
    { method: 'POST', pattern: MODEL_ENABLED_PATH, handler: handleSetModelEnabled },
    { method: 'POST', pattern: MODEL_PROBE_PATH, handler: handleProbeModel },
    { method: 'GET', pattern: PLATFORM_ROOT_STATUS_PATH, handler: getPlatformRootStatus },
    { method: 'GET', pattern: PLATFORM_SETTINGS_PATH, handler: getPlatformSettings },
    { method: 'PUT', pattern: PLATFORM_SETTINGS_PATH, handler: updatePlatformSettings },
    { method: 'GET', pattern: PROJECT_PATH, handler: (_request, database) => clone(database.projects) },
    { method: 'POST', pattern: PROJECT_PROVISION_PATH, handler: provisionProject },
    { method: 'POST', pattern: PROJECT_PATH, handler: createProject },
    { method: 'GET', pattern: WORKSPACE_PATH, handler: (_request, database) => clone(database.workspaces) },
    { method: 'GET', pattern: SESSION_PATH, handler: getSessionBinding },
    { method: 'POST', pattern: SESSION_ARCHIVE_PATH, handler: archiveSession },
    { method: 'POST', pattern: WORKSPACE_PATH, handler: createWorkspace },
    { method: 'POST', pattern: CLONE_PATH, handler: handleClone },
    { method: 'POST', pattern: TASK_ACTION_PATH, handler: handleTaskAction },
    { method: 'DELETE', pattern: WORKSPACE_ID_PATH, handler: handleDelete },
    { method: 'GET', pattern: SNAPSHOT_PATH, handler: handleListSnapshots },
    { method: 'POST', pattern: SNAPSHOT_PATH, handler: handleCreateSnapshot },
    { method: 'POST', pattern: RESTORE_PATH, handler: handleRestore },
    { method: 'GET', pattern: CODING_PATH, handler: handleCoding },
    { method: 'POST', pattern: TERMINAL_PATH, handler: handleTerminal },
    { method: 'PUT', pattern: FILE_PATH, handler: handleSaveFile },
  ]
}
