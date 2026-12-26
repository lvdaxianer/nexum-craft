import type { ProjectRecord } from '@/modules/project/stores/project.store'

export const projectFixtures: ProjectRecord[] = [
  { id: 'project-nexum', name: 'Nexum Craft 平台', description: '企业私有化 AI Coding 平台原型', context: '', scenario: 'delivery', type: 'git', source: 'github.com/lvdaxianer/nexum-craft', textModelId: 'model-nexum', multimodalModelId: 'model-local', workspaceCount: 4, memberCount: 12, updatedAt: '12 分钟前', accent: '#6ee7b7', members: [{ id: 'u-admin', name: '林墨', role: '负责人' }, { id: 'u-chen', name: '陈叙', role: '开发' }, { id: 'u-wen', name: '文岚', role: '测试' }] },
  { id: 'project-payment', name: '支付流程探索', description: '用于快速验证支付流程的探索型项目', context: '', scenario: 'delivery', type: 'folder', source: '/data/nexum/projects/payment', textModelId: 'model-reason', multimodalModelId: 'model-local', workspaceCount: 2, memberCount: 6, updatedAt: '昨天', accent: '#93c5fd' },
  { id: 'project-template', name: '研发模板实验室', description: '不绑定 Git 的空白实验项目', context: '', scenario: 'delivery', type: 'blank', source: '空白目录', textModelId: 'model-nexum', multimodalModelId: 'model-local', workspaceCount: 1, memberCount: 3, updatedAt: '3 天前', accent: '#f9a8d4' },
]
