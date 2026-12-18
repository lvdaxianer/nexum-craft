import type { CodingFile, DiffLine, TerminalLine } from '@/modules/coding/api'

export const codingFilesByWorkspace: Record<string, CodingFile[]> = {
  'workspace-main': [
    { id: 'folder-git', name: 'git', path: 'git', kind: 'folder' },
    { id: 'folder-ai-test', name: 'nexum-ai-test', path: 'git/nexum-ai-test', kind: 'folder' },
    { id: 'file-ai-readme', name: 'README.md', path: 'git/nexum-ai-test/README.md', kind: 'file', language: 'markdown', content: '# nexum-ai-test\n\nAI 集成测试目录。\n', saveStatus: 'saved' },
    { id: 'file-ai-index', name: 'index.ts', path: 'git/nexum-ai-test/index.ts', kind: 'file', language: 'typescript', content: 'export const answer = 42\n', saveStatus: 'saved' },
    { id: 'file-ai-logo', name: 'logo.png', path: 'git/nexum-ai-test/logo.png', kind: 'file', language: 'plaintext', binary: true, saveStatus: 'saved' },
    { id: 'folder-src', name: 'src', path: 'src', kind: 'folder' },
    { id: 'folder-components', name: 'components', path: 'src/components', kind: 'folder' },
    { id: 'file-app', name: 'App.vue', path: 'src/App.vue', kind: 'file', language: 'vue', content: '<script setup lang="ts">\n\nconst workspaceName = \'NexumCraftApp\'\n</script>\n\n<template>\n  <main class="app-shell">\n    <h1>{{ workspaceName }}</h1>\n  </main>\n</template>\n', saveStatus: 'saved' },
    { id: 'file-router', name: 'router.ts', path: 'src/router.ts', kind: 'file', language: 'typescript', content: 'export const routes = [\n  { path: \'/\', name: \'home\' },\n]\n', saveStatus: 'saved' },
    { id: 'file-package', name: 'package.json', path: 'package.json', kind: 'file', language: 'json', content: '{\n  "name": "nexum-craft-demo",\n  "private": true\n}\n', saveStatus: 'saved' },
    { id: 'file-readme', name: 'README.md', path: 'README.md', kind: 'file', language: 'markdown', content: '# Nexum Craft\n\n在线 Coding 工作区。\n', saveStatus: 'saved' },
  ],
}

export const terminalFixtures: TerminalLine[] = [
  { id: 'terminal-1', type: 'command', content: '$ pnpm lint' },
  { id: 'terminal-2', type: 'output', content: '正在检查 src/ 下的 18 个文件…' },
  { id: 'terminal-3', type: 'success', content: '✓ lint 通过，0 个问题' },
]

export const diffFixtures: DiffLine[] = [
  { type: 'context', oldLine: 1, newLine: 1, content: '<script setup lang="ts">' },
  { type: 'deletion', oldLine: 3, content: "const workspaceName = 'CodingApp'" },
  { type: 'addition', newLine: 3, content: "const workspaceName = 'NexumCraftApp'" },
  { type: 'context', oldLine: 4, newLine: 4, content: '</script>' },
]
