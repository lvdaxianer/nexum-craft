import type { ModelRecord } from '@/modules/marketplace/stores/marketplace.store'

export const modelFixtures: ModelRecord[] = [
  { id: 'model-nexum', name: 'Nexum Code Pro', provider: 'company-gateway', model: 'nexum-code-pro', type: 'text-generation', contextWindow: 131072, capabilities: ['code-generation', 'reasoning'], description: '面向线上 Coding 的公司统一模型。', enabled: true, isDefault: true },
  { id: 'model-reason', name: 'Reasoning Large', provider: 'company-gateway', model: 'reasoning-large', type: 'text-generation', contextWindow: 262144, capabilities: ['reasoning', 'code-analysis'], description: '适合复杂分析和长上下文任务。', enabled: true, isDefault: false },
  { id: 'model-local', name: '本地快速模型', provider: 'private-inference-node', model: 'craft-small', type: 'multimodal', contextWindow: 32768, capabilities: ['text-input', 'image-input'], description: '部署在私有化推理节点的快速多模态模型。', enabled: false, isDefault: false },
]
