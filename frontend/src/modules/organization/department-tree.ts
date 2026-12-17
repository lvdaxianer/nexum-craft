import type { Department } from './stores/organization.store'

export interface DepartmentTreeNode {
  id: string
  name: string
  parentId?: string | null
  leadName: string
  memberCount: number
  children: DepartmentTreeNode[]
}

function hasCycle(node: DepartmentTreeNode, parentByChild: Map<string, string>): boolean {
  const visited = new Set<string>([node.id])
  let currentId = parentByChild.get(node.id)
  while (currentId) {
    if (visited.has(currentId)) return true
    visited.add(currentId)
    currentId = parentByChild.get(currentId)
  }
  return false
}

export function buildDepartmentTree(departments: Department[]): DepartmentTreeNode[] {
  const nodes = new Map<string, DepartmentTreeNode>()
  const parentByChild = new Map<string, string>()
  departments.forEach((department) => {
    nodes.set(department.id, {
      id: department.id,
      name: department.name,
      parentId: department.parentId,
      leadName: department.leadName,
      memberCount: department.memberCount,
      children: [],
    })
  })
  departments.forEach((department) => {
    if (department.parentId && nodes.has(department.parentId)) {
      parentByChild.set(department.id, department.parentId)
      return
    }
    department.children.forEach((childId) => {
      if (nodes.has(childId) && !parentByChild.has(childId)) {
        parentByChild.set(childId, department.id)
      }
    })
  })
  const roots: DepartmentTreeNode[] = []
  nodes.forEach((node) => {
    const parentId = parentByChild.get(node.id)
    const parent = parentId ? nodes.get(parentId) : undefined
    if (parent && parent.id !== node.id && !hasCycle(node, parentByChild)) {
      parent.children.push(node)
    } else {
      roots.push(node)
    }
  })
  return roots
}

export function collectDepartmentSubtreeIds(rootId: string, nodes: DepartmentTreeNode[]): Set<string> {
  const result = new Set<string>()
  const stack = [...nodes]
  while (stack.length) {
    const current = stack.pop()!
    if (current.id === rootId) {
      const collect = (target: DepartmentTreeNode) => {
        result.add(target.id)
        target.children.forEach(collect)
      }
      collect(current)
      break
    }
    stack.push(...current.children)
  }
  return result
}
