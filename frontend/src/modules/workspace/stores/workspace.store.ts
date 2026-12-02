import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'

export type WorkspaceStatus = 'ready' | 'running' | 'paused'

export interface WorkspaceRecord {
  id: string
  name: string
  projectId: string
  projectName: string
  type: 'git' | 'folder' | 'blank'
  branch: string
  path: string
  status: WorkspaceStatus
  tags: string[]
  updatedAt: string
  agentTask?: string
}

export interface WorkspaceSnapshot {
  id: string
  workspaceId: string
  name: string
  createdAt: string
  size: string
}

const seedWorkspaces: WorkspaceRecord[] = [
  { id: 'workspace-main', name: '主线开发', projectId: 'project-nexum', projectName: 'Nexum Craft 平台', type: 'git', branch: 'develop', path: '/data/nexum/projects/nexum/workspaces/main', status: 'ready', tags: ['开发', '主线'], updatedAt: '12 分钟前' },
  { id: 'workspace-auth', name: '登录流程探索', projectId: 'project-nexum', projectName: 'Nexum Craft 平台', type: 'git', branch: 'feat/auth-prototype', path: '/data/nexum/projects/nexum/workspaces/auth', status: 'running', tags: ['探索', 'Agent 运行中'], updatedAt: '28 分钟前', agentTask: '整理登录和权限交互' },
  { id: 'workspace-payment', name: 'API 重构', projectId: 'project-payment', projectName: '支付流程探索', type: 'folder', branch: '无 Git 分支', path: '/data/nexum/projects/payment/workspaces/api', status: 'paused', tags: ['重构', '待继续'], updatedAt: '昨天' },
  { id: 'workspace-lab', name: '空白实验', projectId: 'project-template', projectName: '研发模板实验室', type: 'blank', branch: '无 Git 分支', path: '/data/nexum/projects/lab/workspaces/blank', status: 'ready', tags: ['实验', '模板'], updatedAt: '3 天前' },
]

const seedSnapshots: WorkspaceSnapshot[] = [
  { id: 'snapshot-main-1', workspaceId: 'workspace-main', name: '初始工作区', createdAt: '今天 09:40', size: '18.4 MB' },
  { id: 'snapshot-main-2', workspaceId: 'workspace-main', name: '完成导航原型', createdAt: '今天 14:20', size: '24.8 MB' },
  { id: 'snapshot-auth-1', workspaceId: 'workspace-auth', name: '登录流程基线', createdAt: '昨天 18:12', size: '21.2 MB' },
]

export const workspaceStatusLabels: Record<WorkspaceStatus, string> = {
  ready: '就绪',
  running: '运行中',
  paused: '已暂停',
}

export const useWorkspaceStore = defineStore('workspace', () => {
  const workspaceState = shallowRef([...seedWorkspaces])
  const snapshotState = shallowRef([...seedSnapshots])
  const workspaceCount = computed(() => workspaceState.value.length)

  function getWorkspaceById(id: string) {
    return workspaceState.value.find((workspace) => workspace.id === id)
  }

  function cloneWorkspace(id: string, name: string) {
    const source = getWorkspaceById(id)
    if (!source) return undefined

    const clone: WorkspaceRecord = {
      ...source,
      id: `workspace-${Date.now()}`,
      name,
      branch: source.type === 'git' ? `workspace/${name.replaceAll(' ', '-').toLowerCase()}` : source.branch,
      path: `${source.path}-clone`,
      status: 'ready',
      tags: ['克隆', ...source.tags.filter((tag) => tag !== 'Agent 运行中')],
      updatedAt: '刚刚',
      agentTask: undefined,
    }

    workspaceState.value = [clone, ...workspaceState.value]
    return clone
  }

  function createWorkspace(input: Pick<WorkspaceRecord, 'name' | 'projectId' | 'projectName' | 'type' | 'branch' | 'path' | 'tags'>) {
    const workspace: WorkspaceRecord = {
      ...input,
      id: `workspace-${Date.now()}`,
      status: 'ready',
      updatedAt: '刚刚',
    }

    workspaceState.value = [workspace, ...workspaceState.value]
    return workspace
  }

  function getSnapshots(workspaceId: string) {
    return snapshotState.value.filter((snapshot) => snapshot.workspaceId === workspaceId)
  }

  function createSnapshot(workspaceId: string, name: string) {
    const snapshot: WorkspaceSnapshot = {
      id: `snapshot-${Date.now()}`,
      workspaceId,
      name,
      createdAt: '刚刚',
      size: '计算中',
    }

    snapshotState.value = [snapshot, ...snapshotState.value]
    return snapshot
  }

  function restoreSnapshot(workspaceId: string, snapshotId: string) {
    const workspace = getWorkspaceById(workspaceId)
    const snapshot = snapshotState.value.find((item) => item.id === snapshotId && item.workspaceId === workspaceId)
    if (!workspace || !snapshot) return false

    workspaceState.value = workspaceState.value.map((item) => item.id === workspaceId
      ? { ...item, status: 'ready', updatedAt: '刚刚', agentTask: undefined }
      : item)
    return true
  }

  function deleteWorkspace(id: string) {
    if (!getWorkspaceById(id)) return false
    workspaceState.value = workspaceState.value.filter((workspace) => workspace.id !== id)
    snapshotState.value = snapshotState.value.filter((snapshot) => snapshot.workspaceId !== id)
    return true
  }

  return { cloneWorkspace, createSnapshot, createWorkspace, deleteWorkspace, getSnapshots, getWorkspaceById, restoreSnapshot, snapshotState, workspaceCount, workspaceState }
})
