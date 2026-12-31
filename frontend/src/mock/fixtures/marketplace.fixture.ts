import type { ModelRecord } from '@/modules/marketplace/stores/marketplace.store'
import type { McpResource } from '@/modules/marketplace/mcp.types'

export const modelFixtures: ModelRecord[] = [
  { id: 'model-nexum', name: 'Nexum Code Pro', provider: 'company-gateway', accessUrl: 'http://localhost:9000/v1', apiKeyConfigured: true, apiKeyMasked: '••••••••-key', model: 'nexum-code-pro', type: 'text-generation', contextWindow: 131072, maxOutputTokens: 65536, capabilities: ['code-generation', 'reasoning'], description: '面向线上 Coding 的公司统一模型。', enabled: true },
  { id: 'model-reason', name: 'Reasoning Large', provider: 'company-gateway', accessUrl: 'http://localhost:9000/v1', apiKeyConfigured: true, apiKeyMasked: '••••••••-key', model: 'reasoning-large', type: 'text-generation', contextWindow: 262144, maxOutputTokens: 65536, capabilities: ['reasoning', 'code-analysis'], description: '适合复杂分析和长上下文任务。', enabled: true },
  { id: 'model-local', name: '本地快速模型', provider: 'private-inference-node', accessUrl: 'http://localhost:9001/v1', apiKeyConfigured: false, apiKeyMasked: '', model: 'craft-small', type: 'multimodal', contextWindow: 32768, maxOutputTokens: 32768, capabilities: ['text-input', 'image-input'], description: '部署在私有化推理节点的快速多模态模型。', enabled: true },
]

export const mcpFixtures: McpResource[] = [
  {
    id: 'mcp-weather', name: '天气查询服务', description: '查询城市天气与预警信息。', transport: 'HTTP', status: 'APPROVED',
    currentVersion: 1, resourceLockVersion: 1, enabled: true, reviewComment: '配置符合平台安全策略。',
    createdAt: '2026-12-20T08:00:00Z', updatedAt: '2026-12-20T08:10:00Z',
  },
  {
    id: 'mcp-repo', name: '代码仓库助手', description: '读取仓库、分支与提交信息。', transport: 'STDIO', status: 'PENDING',
    currentVersion: 1, resourceLockVersion: 0, enabled: false, reviewComment: null,
    createdAt: '2026-12-24T08:00:00Z', updatedAt: '2026-12-24T08:00:00Z',
  },
  {
    id: 'mcp-ci', name: 'CI 检查服务', description: '触发并读取项目质量检查结果。', transport: 'HTTP', status: 'DISABLED',
    currentVersion: 2, resourceLockVersion: 2, enabled: false, reviewComment: '暂时停用，等待服务端升级。',
    createdAt: '2026-12-18T08:00:00Z', updatedAt: '2026-12-23T08:00:00Z',
  },
]
