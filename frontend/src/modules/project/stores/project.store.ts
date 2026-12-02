import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'

export type ProjectType = 'git' | 'folder' | 'blank'

export interface ProjectRecord {
  id: string
  name: string
  description: string
  type: ProjectType
  source: string
  workspaceCount: number
  memberCount: number
  updatedAt: string
  accent: string
}

const seedProjects: ProjectRecord[] = [
  { id: 'project-nexum', name: 'Nexum Craft 平台', description: '企业私有化 AI Coding 平台原型', type: 'git', source: 'github.com/lvdaxianer/nexum-craft', workspaceCount: 4, memberCount: 12, updatedAt: '12 分钟前', accent: '#6ee7b7' },
  { id: 'project-payment', name: '支付流程探索', description: '用于快速验证支付流程的探索型项目', type: 'folder', source: '/data/nexum/projects/payment', workspaceCount: 2, memberCount: 6, updatedAt: '昨天', accent: '#93c5fd' },
  { id: 'project-template', name: '研发模板实验室', description: '不绑定 Git 的空白实验项目', type: 'blank', source: '空白目录', workspaceCount: 1, memberCount: 3, updatedAt: '3 天前', accent: '#f9a8d4' },
]

export const projectTypeLabels: Record<ProjectType, string> = {
  git: 'Git 仓库',
  folder: '普通文件夹',
  blank: '空白探索',
}

export const useProjectStore = defineStore('project', () => {
  const projectState = shallowRef([...seedProjects])
  const projectCount = computed(() => projectState.value.length)

  function getProjectById(id: string) {
    return projectState.value.find((project) => project.id === id)
  }

  function createProject(input: Pick<ProjectRecord, 'name' | 'description' | 'type' | 'source'>) {
    const project: ProjectRecord = {
      ...input,
      id: `project-${Date.now()}`,
      workspaceCount: 0,
      memberCount: 1,
      updatedAt: '刚刚',
      accent: input.type === 'git' ? '#6ee7b7' : input.type === 'folder' ? '#93c5fd' : '#f9a8d4',
    }

    projectState.value = [project, ...projectState.value]
    return project
  }

  return { createProject, getProjectById, projectCount, projectState }
})
