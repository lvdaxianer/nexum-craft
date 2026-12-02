export type CodingFileKind = 'file' | 'folder'
export type FileSaveStatus = 'saved' | 'unsaved' | 'saving' | 'failed'

export interface CodingFile {
  id: string
  name: string
  path: string
  kind: CodingFileKind
  language?: string
  content?: string
  saveStatus?: FileSaveStatus
}

export interface TerminalLine {
  id: string
  type: 'command' | 'output' | 'success' | 'error'
  content: string
}

export interface DiffLine {
  type: 'context' | 'addition' | 'deletion'
  oldLine?: number
  newLine?: number
  content: string
}

const SAVE_DELAY_MS = 260

const filesByWorkspace: Record<string, CodingFile[]> = {
  'workspace-main': [
    { id: 'folder-src', name: 'src', path: 'src', kind: 'folder' },
    { id: 'folder-components', name: 'components', path: 'src/components', kind: 'folder' },
    { id: 'file-app', name: 'App.vue', path: 'src/App.vue', kind: 'file', language: 'vue', content: '<script setup lang="ts">\n\nconst workspaceName = \'NexumCraftApp\'\n</script>\n\n<template>\n  <main class="app-shell">\n    <h1>{{ workspaceName }}</h1>\n  </main>\n</template>\n', saveStatus: 'saved' },
    { id: 'file-router', name: 'router.ts', path: 'src/router.ts', kind: 'file', language: 'typescript', content: 'export const routes = [\n  { path: \'/\', name: \'home\' },\n]\n', saveStatus: 'saved' },
    { id: 'file-package', name: 'package.json', path: 'package.json', kind: 'file', language: 'json', content: '{\n  "name": "nexum-craft-demo",\n  "private": true\n}\n', saveStatus: 'saved' },
    { id: 'file-readme', name: 'README.md', path: 'README.md', kind: 'file', language: 'markdown', content: '# Nexum Craft\n\n在线 Coding 工作区。\n', saveStatus: 'saved' },
  ],
}

const terminalSeed: TerminalLine[] = [
  { id: 'terminal-1', type: 'command', content: '$ pnpm lint' },
  { id: 'terminal-2', type: 'output', content: '正在检查 src/ 下的 18 个文件…' },
  { id: 'terminal-3', type: 'success', content: '✓ lint 通过，0 个问题' },
]

const diffSeed: DiffLine[] = [
  { type: 'context', oldLine: 1, newLine: 1, content: '<script setup lang="ts">' },
  { type: 'deletion', oldLine: 3, content: "const workspaceName = 'CodingApp'" },
  { type: 'addition', newLine: 3, content: "const workspaceName = 'NexumCraftApp'" },
  { type: 'context', oldLine: 4, newLine: 4, content: '</script>' },
]

/**
 * 返回指定工作区的 Mock 文件副本。
 * @param workspaceId 工作区标识
 * @return 文件列表副本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getMockFiles(workspaceId: string) {
  return (filesByWorkspace[workspaceId] || filesByWorkspace['workspace-main']).map((file) => ({ ...file }))
}

/**
 * 返回终端初始输出副本。
 * @return 终端输出列表副本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getMockTerminalLines() {
  return terminalSeed.map((line) => ({ ...line }))
}

/**
 * 返回变更预览初始数据副本。
 * @return Diff 行列表副本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getMockDiffLines() {
  return diffSeed.map((line) => ({ ...line }))
}

/**
 * 模拟保存工作区文件。
 * @param _workspaceId 工作区标识
 * @param file 待保存文件
 * @return 保存后的文件
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export async function saveWorkspaceFile(_workspaceId: string, file: CodingFile) {
  await new Promise((resolve) => window.setTimeout(resolve, SAVE_DELAY_MS))
  if (file.content?.includes('SAVE_FAILED')) {
    throw new Error('模拟保存失败')
  }
  return { ...file, saveStatus: 'saved' as const }
}
