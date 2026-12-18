const LANGUAGE_BY_EXTENSION: Record<string, string> = {
  ts: 'typescript',
  mts: 'typescript',
  cts: 'typescript',
  tsx: 'typescript',
  js: 'javascript',
  mjs: 'javascript',
  cjs: 'javascript',
  jsx: 'javascript',
  vue: 'html',
  html: 'html',
  htm: 'html',
  java: 'java',
  // monaco 0.58 的 json 语言服务依赖独立 json worker；本项目只注册主 editor worker，
  // 复用 javascript 语法高亮覆盖 JSON 文件。
  json: 'javascript',
  jsonc: 'javascript',
  md: 'markdown',
  markdown: 'markdown',
  yml: 'yaml',
  yaml: 'yaml',
  sh: 'shell',
  bash: 'shell',
  zsh: 'shell',
}

/**
 * 按文件扩展名映射 Monaco 语言 id；未知扩展名归为纯文本。
 * Vue 无官方 grammar，用 html contribution 近似。
 * @param path 工作区相对路径
 * @return Monaco 语言 id
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
export function languageForPath(path: string): string {
  const name = path.split('/').pop() || ''
  const dot = name.lastIndexOf('.')
  if (dot <= 0) return 'plaintext'
  const extension = name.slice(dot + 1).toLowerCase()
  return LANGUAGE_BY_EXTENSION[extension] || 'plaintext'
}
