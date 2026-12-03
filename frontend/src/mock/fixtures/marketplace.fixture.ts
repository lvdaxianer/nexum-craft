import type { ModelRecord } from '@/modules/marketplace/stores/marketplace.store'

export const modelFixtures: ModelRecord[] = [
  { id: 'model-nexum', name: 'Nexum Code Pro', provider: '公司统一模型网关', model: 'nexum-code-pro', type: 'text-generation', contextWindow: 131072, capabilities: ['代码生成', '推理'], description: '面向线上 Coding 的公司统一模型。', enabled: true, isDefault: true },
  { id: 'model-reason', name: 'Reasoning Large', provider: '公司统一模型网关', model: 'reasoning-large', type: 'text-generation', contextWindow: 262144, capabilities: ['复杂推理', '代码分析'], description: '适合复杂分析和长上下文任务。', enabled: true, isDefault: false },
  { id: 'model-local', name: '本地快速模型', provider: '私有化推理节点', model: 'craft-small', type: 'multimodal', contextWindow: 32768, capabilities: ['文本输入', '图片输入'], description: '部署在私有化推理节点的快速多模态模型。', enabled: false, isDefault: false },
]
