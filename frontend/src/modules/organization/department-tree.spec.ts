import { describe, expect, it } from 'vitest'
import { organizationDepartmentFixtures } from '@/mock/fixtures/organization.fixture'
import { buildDepartmentTree, collectDepartmentSubtreeIds } from './department-tree'

describe('buildDepartmentTree', () => {
  it('builds the configured root department', () => {
    const tree = buildDepartmentTree(organizationDepartmentFixtures)
    expect(tree.map((node) => node.name)).toEqual(['lvdaxianer'])
    expect(tree[0].children).toEqual([])
  })

  it('collects the root subtree ids for parent selection exclusion', () => {
    const tree = buildDepartmentTree(organizationDepartmentFixtures)
    expect(Array.from(collectDepartmentSubtreeIds('dept-lvdaxianer', tree))).toEqual(['dept-lvdaxianer'])
  })

  it('treats cyclic references as roots without infinite recursion', () => {
    const tree = buildDepartmentTree([
      { id: 'a', name: 'A', parentId: 'b', leadName: '', memberCount: 0, children: ['b'] },
      { id: 'b', name: 'B', parentId: 'a', leadName: '', memberCount: 0, children: ['a'] },
    ])
    expect(tree).toHaveLength(2)
  })
})
