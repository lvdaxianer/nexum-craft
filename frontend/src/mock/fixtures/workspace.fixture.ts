import type { WorkspaceRecord, WorkspaceSnapshot } from '@/modules/workspace/stores/workspace.store'

export const workspaceFixtures: WorkspaceRecord[] = [
  { id: 'workspace-main', name: '主线开发', projectId: 'project-nexum', projectName: 'Nexum Craft 平台', type: 'git', branch: 'develop', path: '/data/nexum/projects/nexum/workspaces/main', status: 'ready', tags: ['开发', '主线'], updatedAt: '12 分钟前' },
  { id: 'workspace-auth', name: '登录流程探索', projectId: 'project-nexum', projectName: 'Nexum Craft 平台', type: 'git', branch: 'feat/auth-prototype', path: '/data/nexum/projects/nexum/workspaces/auth', status: 'running', tags: ['探索', 'Agent 运行中'], updatedAt: '28 分钟前', agentTask: '整理登录和权限交互' },
  { id: 'workspace-payment', name: 'API 重构', projectId: 'project-payment', projectName: '支付流程探索', type: 'folder', branch: '无 Git 分支', path: '/data/nexum/projects/payment/workspaces/api', status: 'paused', tags: ['重构', '待继续'], updatedAt: '昨天' },
  { id: 'workspace-lab', name: '空白实验', projectId: 'project-template', projectName: '研发模板实验室', type: 'blank', branch: '无 Git 分支', path: '/data/nexum/projects/lab/workspaces/blank', status: 'ready', tags: ['实验', '模板'], updatedAt: '3 天前' },
]

export const workspaceSnapshotFixtures: WorkspaceSnapshot[] = [
  { id: 'snapshot-main-1', workspaceId: 'workspace-main', name: '初始工作区', createdAt: '今天 09:40', size: '18.4 MB' },
  { id: 'snapshot-main-2', workspaceId: 'workspace-main', name: '完成导航原型', createdAt: '今天 14:20', size: '24.8 MB' },
  { id: 'snapshot-auth-1', workspaceId: 'workspace-auth', name: '登录流程基线', createdAt: '昨天 18:12', size: '21.2 MB' },
]
