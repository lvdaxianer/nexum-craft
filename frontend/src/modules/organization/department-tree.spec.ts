import { describe, expect, it } from 'vitest'
import { organizationDepartmentFixtures } from '@/mock/fixtures/organization.fixture'
import { buildDepartmentTree, collectDepartmentSubtreeIds } from './department-tree'

describe('buildDepartmentTree', () => {
  it('recursively builds all department levels including third-level teams', () => {
    const tree = buildDepartmentTree(organizationDepartmentFixtures)
    expect(tree.map((node) => node.name)).toEqual(['研发中心', '产品中心'])
    const rd = tree[0]
    expect(rd.children.map((node) => node.name)).toEqual(['前端组', '后端组', '测试组'])
    expect(rd.children[1].children.map((node) => node.name)).toEqual(['支付小组'])
  })

  it('collects the subtree ids for parent selection exclusion', () => {
    const tree = buildDepartmentTree(organizationDepartmentFixtures)
    expect(Array.from(collectDepartmentSubtreeIds('dept-backend', tree))).toEqual(['dept-backend', 'dept-payment'])
  })

  it('treats cyclic references as roots without infinite recursion', () => {
    const tree = buildDepartmentTree([
      { id: 'a', name: 'A', parentId: 'b', leadName: '', memberCount: 0, children: ['b'] },
      { id: 'b', name: 'B', parentId: 'a', leadName: '', memberCount: 0, children: ['a'] },
    ])
    expect(tree).toHaveLength(2)
  })
})
