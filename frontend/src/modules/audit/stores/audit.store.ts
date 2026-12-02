import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'

export type AuditResult = 'success' | 'failed'

export interface AuditRecord {
  id: string
  time: string
  actor: string
  action: string
  target: string
  scope: string
  result: AuditResult
  details: string
  ip: string
}

const seedAudits: AuditRecord[] = [
  { id: 'audit-001', time: '2026-12-02 15:42:10', actor: '林墨', action: '创建工作区', target: '主线开发', scope: 'Nexum Craft 平台', result: 'success', details: '创建 Git 工作区并绑定 develop 分支。', ip: '10.20.4.18' },
  { id: 'audit-002', time: '2026-12-02 15:35:48', actor: '陈曦', action: '引用 Skill', target: 'Spring 服务开发', scope: '支付流程探索', result: 'success', details: '将平台公共 Skill 引用到项目。', ip: '10.20.4.26' },
  { id: 'audit-003', time: '2026-12-02 15:18:21', actor: '唐宁', action: '授权 MCP', target: 'CI 检查服务', scope: '研发模板实验室', result: 'failed', details: '项目权限不足，授权请求被拒绝。', ip: '10.20.4.31' },
  { id: 'audit-004', time: '2026-12-02 14:56:02', actor: '林墨', action: '修改平台设置', target: '运行环境', scope: '平台', result: 'success', details: '将工作区运行时设置为 Docker。', ip: '10.20.4.18' },
  { id: 'audit-005', time: '2026-12-02 14:23:17', actor: '叶青', action: '克隆工作区', target: '登录流程探索', scope: 'Nexum Craft 平台', result: 'success', details: '创建工作区副本并生成独立路径。', ip: '10.20.4.42' },
  { id: 'audit-006', time: '2026-12-02 13:48:36', actor: '陈曦', action: '更新角色权限', target: '开发成员', scope: '研发中心', result: 'success', details: '新增工作区资源上传权限。', ip: '10.20.4.26' },
  { id: 'audit-007', time: '2026-12-02 13:16:04', actor: '唐宁', action: '保存文件', target: 'src/App.vue', scope: '主线开发', result: 'success', details: '通过 Coding 工作台保存文件。', ip: '10.20.4.31' },
  { id: 'audit-008', time: '2026-12-02 12:40:22', actor: '林墨', action: '发布 Skill', target: '代码审查助手', scope: '平台', result: 'success', details: '将项目 Skill 设置为公共 Skill。', ip: '10.20.4.18' },
]

export const useAuditStore = defineStore('audit', () => {
  const auditState = shallowRef([...seedAudits])
  const pageSize = 5
  const selectedAuditId = shallowRef<string | null>(null)
  const selectedAudit = computed(() => auditState.value.find((audit) => audit.id === selectedAuditId.value))

  function getAuditPage(keyword: string, result: '' | AuditResult, page: number) {
    const normalizedKeyword = keyword.trim().toLowerCase()
    const filtered = auditState.value.filter((audit) => {
      const matchesKeyword = !normalizedKeyword || [audit.actor, audit.action, audit.target, audit.scope].some((value) => value.toLowerCase().includes(normalizedKeyword))
      const matchesResult = !result || audit.result === result
      return matchesKeyword && matchesResult
    })
    const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize))
    const safePage = Math.min(Math.max(1, page), totalPages)
    const start = (safePage - 1) * pageSize
    return { entries: filtered.slice(start, start + pageSize), safePage, total: filtered.length, totalPages }
  }

  function selectAudit(id: string | null) {
    selectedAuditId.value = id
  }

  return { auditState, getAuditPage, pageSize, selectAudit, selectedAudit }
})
