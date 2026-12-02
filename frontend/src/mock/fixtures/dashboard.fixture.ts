import type { DashboardActivity, DashboardProject, DashboardStats } from '@/modules/dashboard/stores/dashboard.store'

export const dashboardProjectFixtures: DashboardProject[] = [
  { id: 'project-nexum', name: 'Nexum Craft 平台', type: 'git', workspaceCount: 4, updatedAt: '12 分钟前', accent: '#6ee7b7' },
  { id: 'project-explore', name: '支付流程探索', type: 'folder', workspaceCount: 2, updatedAt: '昨天', accent: '#93c5fd' },
  { id: 'project-template', name: '研发模板实验室', type: 'blank', workspaceCount: 1, updatedAt: '3 天前', accent: '#f9a8d4' },
]

export const dashboardActivityFixtures: DashboardActivity[] = [
  { id: 'activity-1', title: '工作区快照已创建', detail: '支付流程探索 / API 重构', timestamp: '12 分钟前', tone: 'accent' },
  { id: 'activity-2', title: 'Agent 任务已完成', detail: 'Nexum Craft 平台 / 登录流程', timestamp: '28 分钟前', tone: 'blue' },
  { id: 'activity-3', title: 'Skill 已被项目引用', detail: '代码审查助手 / Nexum Craft 平台', timestamp: '1 小时前', tone: 'muted' },
]

export const dashboardStatsFixture: DashboardStats = {
  projectCount: dashboardProjectFixtures.length,
  workspaceCount: dashboardProjectFixtures.reduce((total, project) => total + project.workspaceCount, 0),
  activeTaskCount: 2,
}
