import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'

export type MarketplaceTab = 'skill' | 'mcp' | 'model'

export interface SkillRecord {
  id: string
  name: string
  description: string
  version: string
  publisher: string
  public: boolean
  referencedProjectIds: string[]
  installs: number
  tags: string[]
}

export interface McpRecord {
  id: string
  name: string
  description: string
  endpoint: string
  authorized: boolean
  scope: string
  tools: number
}

export interface ModelRecord {
  id: string
  name: string
  provider: string
  model: string
  context: string
  enabled: boolean
  isDefault: boolean
}

const seedSkills: SkillRecord[] = [
  { id: 'skill-review', name: '代码审查助手', description: '按团队规范检查代码质量、风险和可维护性。', version: 'v1.4.0', publisher: '平台工程组', public: true, referencedProjectIds: ['project-nexum'], installs: 18, tags: ['审查', '质量'] },
  { id: 'skill-spring', name: 'Spring 服务开发', description: '生成 Spring Boot 服务骨架、接口和测试建议。', version: 'v0.9.2', publisher: '后端小组', public: true, referencedProjectIds: ['project-nexum', 'project-payment'], installs: 12, tags: ['Spring', '后端'] },
  { id: 'skill-payment', name: '支付流程探索', description: '面向支付领域探索项目的内部 Skill。', version: 'v0.3.0', publisher: '支付小组', public: false, referencedProjectIds: ['project-payment'], installs: 4, tags: ['内部', '支付'] },
]

const seedMcps: McpRecord[] = [
  { id: 'mcp-git', name: 'Git 仓库服务', description: '读取仓库、分支和提交信息。', endpoint: 'mcp://git.internal', authorized: true, scope: '平台公共', tools: 8 },
  { id: 'mcp-files', name: '工作区文件服务', description: '在分配路径范围内读写文件和资源。', endpoint: 'mcp://workspace-files', authorized: true, scope: '工作区', tools: 12 },
  { id: 'mcp-ci', name: 'CI 检查服务', description: '触发并读取项目质量检查结果。', endpoint: 'mcp://ci.internal', authorized: false, scope: '项目授权', tools: 6 },
]

const seedModels: ModelRecord[] = [
  { id: 'model-nexum', name: 'Nexum Code Pro', provider: '公司统一模型网关', model: 'nexum-code-pro', context: '128K', enabled: true, isDefault: true },
  { id: 'model-reason', name: 'Reasoning Large', provider: '公司统一模型网关', model: 'reasoning-large', context: '256K', enabled: true, isDefault: false },
  { id: 'model-local', name: '本地快速模型', provider: '私有化推理节点', model: 'craft-small', context: '32K', enabled: false, isDefault: false },
]

export const useMarketplaceStore = defineStore('marketplace', () => {
  const skillState = shallowRef([...seedSkills])
  const mcpState = shallowRef([...seedMcps])
  const modelState = shallowRef([...seedModels])
  const publicSkillCount = computed(() => skillState.value.filter((skill) => skill.public).length)

  function setSkillPublic(id: string, publicValue: boolean) {
    skillState.value = skillState.value.map((skill) => skill.id === id ? { ...skill, public: publicValue } : skill)
  }

  function referenceSkill(id: string, projectId: string) {
    skillState.value = skillState.value.map((skill) => skill.id === id && !skill.referencedProjectIds.includes(projectId)
      ? { ...skill, referencedProjectIds: [...skill.referencedProjectIds, projectId], installs: skill.installs + 1 }
      : skill)
  }

  function setMcpAuthorized(id: string, authorized: boolean) {
    mcpState.value = mcpState.value.map((mcp) => mcp.id === id ? { ...mcp, authorized } : mcp)
  }

  function setModelDefault(id: string) {
    modelState.value = modelState.value.map((model) => ({ ...model, isDefault: model.id === id, enabled: model.id === id ? true : model.enabled }))
  }

  function setModelEnabled(id: string, enabled: boolean) {
    modelState.value = modelState.value.map((model) => model.id === id ? { ...model, enabled } : model)
  }

  return { mcpState, modelState, publicSkillCount, referenceSkill, setMcpAuthorized, setModelDefault, setModelEnabled, setSkillPublic, skillState }
})
