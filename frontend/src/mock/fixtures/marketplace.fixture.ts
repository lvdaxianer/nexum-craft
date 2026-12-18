import type { ModelRecord } from '@/modules/marketplace/stores/marketplace.store'

export const modelFixtures: ModelRecord[] = [
  { id: 'model-nexum', name: 'Nexum Code Pro', provider: 'company-gateway', accessUrl: 'http://localhost:9000/v1', apiKeyConfigured: true, apiKeyMasked: '••••••••-key', model: 'nexum-code-pro', type: 'text-generation', contextWindow: 131072, maxOutputTokens: 65536, capabilities: ['code-generation', 'reasoning'], description: '面向线上 Coding 的公司统一模型。', enabled: true },
  { id: 'model-reason', name: 'Reasoning Large', provider: 'company-gateway', accessUrl: 'http://localhost:9000/v1', apiKeyConfigured: true, apiKeyMasked: '••••••••-key', model: 'reasoning-large', type: 'text-generation', contextWindow: 262144, maxOutputTokens: 65536, capabilities: ['reasoning', 'code-analysis'], description: '适合复杂分析和长上下文任务。', enabled: true },
  { id: 'model-local', name: '本地快速模型', provider: 'private-inference-node', accessUrl: 'http://localhost:9001/v1', apiKeyConfigured: false, apiKeyMasked: '', model: 'craft-small', type: 'multimodal', contextWindow: 32768, maxOutputTokens: 32768, capabilities: ['text-input', 'image-input'], description: '部署在私有化推理节点的快速多模态模型。', enabled: true },
]
