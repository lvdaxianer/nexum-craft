import type { WorkspaceRecord, WorkspaceSnapshot } from '@/modules/workspace/stores/workspace.store'

export const workspaceFixtures: WorkspaceRecord[] = [
  { id: 'workspace-main', name: '主线开发', projectId: 'project-nexum', projectName: 'Nexum Craft 平台', type: 'git', branch: 'develop', path: '/data/nexum/projects/nexum/workspaces/main', status: 'ready', tags: ['开发', '主线'], updatedAt: '12 分钟前', agentTask: { id: 'task-main', title: '初始化工作区检查', status: 'completed', progress: 100, message: '工作区检查已完成。', canCancel: false } },
  { id: 'workspace-auth', name: '登录流程探索', projectId: 'project-nexum', projectName: 'Nexum Craft 平台', type: 'git', branch: 'feat/auth-prototype', path: '/data/nexum/projects/nexum/workspaces/auth', status: 'running', tags: ['探索', 'Agent 运行中'], updatedAt: '28 分钟前', agentTask: { id: 'task-auth', title: '整理登录和权限交互', status: 'processing', progress: 64, message: '正在分析页面与权限边界。', canCancel: true } },
  { id: 'workspace-payment', name: 'API 重构', projectId: 'project-payment', projectName: '支付流程探索', type: 'folder', branch: '无 Git 分支', path: '/data/nexum/projects/payment/workspaces/api', status: 'paused', tags: ['重构', '待继续'], updatedAt: '昨天', agentTask: { id: 'task-payment', title: '检查支付接口契约', status: 'failed', progress: 42, message: '依赖服务响应超时，可以重新提交。', canCancel: false } },
  { id: 'workspace-lab', name: '空白实验', projectId: 'project-template', projectName: '研发模板实验室', type: 'blank', branch: '无 Git 分支', path: '/data/nexum/projects/lab/workspaces/blank', status: 'ready', archived: true, tags: ['实验', '模板'], updatedAt: '3 天前', agentTask: { id: 'task-lab', title: '生成探索目录', status: 'cancelled', progress: 18, message: '任务已取消，工作区内容未改变。', canCancel: false } },
  { id: 'workspace-payment-retry', name: '对账补偿演练', projectId: 'project-payment', projectName: '支付流程探索', type: 'folder', branch: '无 Git 分支', path: '/data/nexum/projects/payment/workspaces/retry', status: 'paused', tags: ['补偿', '演练'], updatedAt: '2 天前', agentTask: { id: 'task-payment-retry', title: '对账补偿演练任务', status: 'cancelled', progress: 12, message: '任务已取消，可随时重新提交。', canCancel: false } },
  { id: 'workspace-queue', name: '队列演练', projectId: 'project-nexum', projectName: 'Nexum Craft 平台', type: 'git', branch: 'feat/task-queue', path: '/data/nexum/projects/nexum/workspaces/queue', status: 'ready', tags: ['任务队列', '演练'], updatedAt: '刚刚', agentTask: { id: 'task-queue', title: '运行质量检查', status: 'queued', progress: 0, message: '等待 Agent 调度资源。', canCancel: true } },
]

export const workspaceSnapshotFixtures: WorkspaceSnapshot[] = [
  { id: 'snapshot-main-1', workspaceId: 'workspace-main', name: '初始工作区', createdAt: '今天 09:40', size: '18.4 MB' },
  { id: 'snapshot-main-2', workspaceId: 'workspace-main', name: '完成导航原型', createdAt: '今天 14:20', size: '24.8 MB' },
  { id: 'snapshot-auth-1', workspaceId: 'workspace-auth', name: '登录流程基线', createdAt: '昨天 18:12', size: '21.2 MB' },
]
