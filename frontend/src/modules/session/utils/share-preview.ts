export type CodeLanguage = 'xml' | 'json' | 'yaml' | 'properties' | 'code' | 'text'

export interface DelimitedPreview {
  rows: string[][]
  maxColumns: number
  totalRows: number
  truncated: boolean
}

interface HighlightRule {
  pattern: string
  className: string
}

const JSON_EXTENSIONS = new Set(['json', 'jsonc', 'json5'])
const YAML_EXTENSIONS = new Set(['yaml', 'yml'])
const XML_EXTENSIONS = new Set(['xml', 'xsd', 'xsl', 'xslt', 'wsdl', 'pom'])
const PROPERTIES_EXTENSIONS = new Set(['properties', 'ini', 'conf', 'cfg', 'env', 'editorconfig', 'toml'])
const CODE_EXTENSIONS = new Set([
  'java', 'kt', 'kts', 'py', 'js', 'mjs', 'cjs', 'jsx', 'ts', 'tsx', 'vue', 'svelte', 'go', 'rs',
  'c', 'h', 'cpp', 'cc', 'hpp', 'cs', 'rb', 'php', 'sql', 'sh', 'bash', 'zsh', 'bat', 'ps1',
  'css', 'scss', 'sass', 'less', 'html', 'htm', 'gradle', 'groovy', 'swift', 'lua', 'dart', 'scala',
])

const KEYWORDS = 'abstract|as|async|await|boolean|break|case|catch|class|const|continue|def|default|do|else|enum|export|extends|false|final|finally|fn|for|from|func|function|if|implements|import|in|instanceof|int|interface|is|let|long|new|null|package|private|protected|public|return|static|string|super|switch|this|throw|true|try|type|typeof|val|var|void|while|with|yield'

const JSON_RULES: HighlightRule[] = [
  { pattern: '"(?:\\\\.|[^"\\\\])*"(?=\\s*:)', className: 'tok-key' },
  { pattern: '"(?:\\\\.|[^"\\\\])*"', className: 'tok-str' },
  { pattern: '\\b(?:true|false|null)\\b', className: 'tok-kw' },
  { pattern: '-?\\b\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?\\b', className: 'tok-num' },
]

const YAML_RULES: HighlightRule[] = [
  { pattern: '[\\w.\\-\\u4e00-\\u9fa5]+(?=\\s*:)', className: 'tok-key' },
  { pattern: '"(?:\\\\.|[^"\\\\])*"|\'[^\']*\'', className: 'tok-str' },
  { pattern: '\\b(?:true|false|null|yes|no)\\b', className: 'tok-kw' },
  { pattern: '-?\\b\\d+(?:\\.\\d+)?\\b', className: 'tok-num' },
]

const TAG_RULES: HighlightRule[] = [
  { pattern: '<\\/?[\\w:.-]+|<\\?[\\w:.-]+|\\/?>|\\?>', className: 'tok-tag' },
  { pattern: '[\\w:.-]+(?=\\s*=)', className: 'tok-attr' },
  { pattern: '"[^"]*"|\'[^\']*\'', className: 'tok-str' },
]

const CODE_RULES: HighlightRule[] = [
  { pattern: '"(?:\\\\.|[^"\\\\])*"|\'(?:\\\\.|[^\'\\\\])*\'', className: 'tok-str' },
  { pattern: '//[^\\n]*|#[^\\n]*', className: 'tok-com' },
  { pattern: `\\b(?:${KEYWORDS})\\b`, className: 'tok-kw' },
  { pattern: '\\b\\d+(?:\\.\\d+)?\\b', className: 'tok-num' },
]

export function fileExtension(fileName: string): string {
  const name = (fileName || '').toLowerCase()
  const index = name.lastIndexOf('.')
  return index >= 0 && index < name.length - 1 ? name.slice(index + 1) : name
}

export function escapePreviewHtml(value: string): string {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

export function resolveCodeLanguage(fileName: string, contentType: string): CodeLanguage {
  const ext = fileExtension(fileName)
  const mime = (contentType || '').toLowerCase()
  if (XML_EXTENSIONS.has(ext) || mime.includes('xml')) return 'xml'
  if (JSON_EXTENSIONS.has(ext) || mime.includes('json')) return 'json'
  if (YAML_EXTENSIONS.has(ext) || mime.includes('yaml')) return 'yaml'
  if (PROPERTIES_EXTENSIONS.has(ext)) return 'properties'
  if (CODE_EXTENSIONS.has(ext) || mime.startsWith('text/html') || mime.includes('javascript')) return 'code'
  return 'text'
}

export function languageBadge(fileName: string, contentType: string): string {
  const lower = fileName.toLowerCase()
  const ext = fileExtension(fileName)
  if (lower === 'pom.xml') return 'POM XML'
  if (lower === 'dockerfile') return 'DOCKERFILE'
  if (lower === 'makefile') return 'MAKEFILE'
  const labels: Record<string, string> = {
    md: 'MARKDOWN', markdown: 'MARKDOWN', mdx: 'MARKDOWN',
    xml: 'XML', json: 'JSON', jsonc: 'JSON', yaml: 'YAML', yml: 'YAML',
    properties: 'PROPERTIES', toml: 'TOML', ini: 'INI', sh: 'SHELL', bash: 'SHELL',
    js: 'JAVASCRIPT', ts: 'TYPESCRIPT', tsx: 'TSX', jsx: 'JSX', py: 'PYTHON', java: 'JAVA',
    html: 'HTML', css: 'CSS', scss: 'SCSS', sql: 'SQL', txt: 'TXT', log: 'LOG',
  }
  if (labels[ext]) return labels[ext]
  if (ext && ext.length <= 8) return ext.toUpperCase()
  const lang = resolveCodeLanguage(fileName, contentType)
  return lang === 'text' ? 'TEXT' : lang.toUpperCase()
}

export function formatTextBytes(source: string): string {
  return source.replace(/\r\n?/g, '\n')
}

function highlightWithRules(input: string, rules: HighlightRule[]): string {
  if (!input) return ''
  const regex = new RegExp(rules.map((rule, index) => `(?<r${index}>${rule.pattern})`).join('|'), 'g')
  let output = ''
  let cursor = 0
  for (const match of input.matchAll(regex)) {
    const index = match.index ?? 0
    output += escapePreviewHtml(input.slice(cursor, index))
    const groups = match.groups ?? {}
    const ruleIndex = rules.findIndex((_, i) => groups[`r${i}`] !== undefined)
    const text = escapePreviewHtml(match[0])
    output += ruleIndex >= 0 ? `<span class="${rules[ruleIndex].className}">${text}</span>` : text
    cursor = index + match[0].length
  }
  output += escapePreviewHtml(input.slice(cursor))
  return output
}

function findTagEnd(line: string, start: number): number {
  let quote = ''
  for (let i = start + 1; i < line.length; i += 1) {
    const ch = line[i]
    if (quote) {
      if (ch === quote) quote = ''
    } else if (ch === '"' || ch === "'") {
      quote = ch
    } else if (ch === '>') {
      return i
    }
  }
  return -1
}

function highlightXmlLine(line: string, state: { inComment: boolean }): string {
  let output = ''
  let cursor = 0
  while (cursor < line.length) {
    if (state.inComment) {
      const end = line.indexOf('-->', cursor)
      if (end === -1) {
        output += `<span class="tok-com">${escapePreviewHtml(line.slice(cursor))}</span>`
        return output
      }
      output += `<span class="tok-com">${escapePreviewHtml(line.slice(cursor, end + 3))}</span>`
      state.inComment = false
      cursor = end + 3
      continue
    }
    const nextTag = line.indexOf('<', cursor)
    if (nextTag === -1) {
      output += escapePreviewHtml(line.slice(cursor))
      break
    }
    output += escapePreviewHtml(line.slice(cursor, nextTag))
    if (line.startsWith('<!--', nextTag)) {
      const end = line.indexOf('-->', nextTag + 4)
      if (end === -1) {
        output += `<span class="tok-com">${escapePreviewHtml(line.slice(nextTag))}</span>`
        state.inComment = true
        return output
      }
      output += `<span class="tok-com">${escapePreviewHtml(line.slice(nextTag, end + 3))}</span>`
      cursor = end + 3
      continue
    }
    const tagEnd = findTagEnd(line, nextTag)
    if (tagEnd === -1) {
      output += `<span class="tok-tag">${escapePreviewHtml(line.slice(nextTag))}</span>`
      break
    }
    output += highlightWithRules(line.slice(nextTag, tagEnd + 1), TAG_RULES)
    cursor = tagEnd + 1
  }
  return output
}

function unquotedIndexOf(line: string, target: string): number {
  let quote = ''
  for (let i = 0; i < line.length; i += 1) {
    const ch = line[i]
    if (quote) {
      if (ch === '\\' && quote === '"') i += 1
      else if (ch === quote) quote = ''
    } else if (ch === '"' || ch === "'") {
      quote = ch
    } else if (ch === target && (target !== '#' || i === 0 || /\s/.test(line[i - 1]))) {
      return i
    }
  }
  return -1
}

function highlightYamlLine(line: string): string {
  const hashIndex = unquotedIndexOf(line, '#')
  const codePart = hashIndex >= 0 ? line.slice(0, hashIndex) : line
  const commentPart = hashIndex >= 0 ? `<span class="tok-com">${escapePreviewHtml(line.slice(hashIndex))}</span>` : ''
  return highlightWithRules(codePart, YAML_RULES) + commentPart
}

function highlightPropertiesLine(line: string): string {
  const trimmed = line.trimStart()
  if (trimmed.startsWith('#') || trimmed.startsWith('!')) return `<span class="tok-com">${escapePreviewHtml(line)}</span>`
  if (trimmed.startsWith('[') && trimmed.includes(']')) {
    return `<span class="tok-key">${escapePreviewHtml(line)}</span>`
  }
  const match = /^(\s*)([^=:\s]+)(\s*[=:]\s*)(.*)$/.exec(line)
  if (!match) return escapePreviewHtml(line)
  return `${escapePreviewHtml(match[1])}<span class="tok-key">${escapePreviewHtml(match[2])}</span>${escapePreviewHtml(match[3])}<span class="tok-str">${escapePreviewHtml(match[4])}</span>`
}

function highlightGenericCodeLine(line: string): string {
  return highlightWithRules(line, CODE_RULES)
}

export function highlightCodeLines(source: string, language: CodeLanguage): string[] {
  const lines = formatTextBytes(source).split('\n')
  if (lines.length > 1 && lines[lines.length - 1] === '') lines.pop()
  if (lines.length === 0) return ['']
  const xmlState = { inComment: false }
  return lines.map((line) => {
    switch (language) {
      case 'xml': return highlightXmlLine(line, xmlState)
      case 'json': return highlightWithRules(line, JSON_RULES)
      case 'yaml': return highlightYamlLine(line)
      case 'properties': return highlightPropertiesLine(line)
      case 'code': return highlightGenericCodeLine(line)
      default: return escapePreviewHtml(line)
    }
  })
}

export function tryFormatJson(source: string): string | null {
  try {
    return JSON.stringify(JSON.parse(source), null, 2)
  } catch {
    return null
  }
}

export function parseDelimitedText(text: string, fileName: string, maxRows = 500, maxCols = 60): DelimitedPreview {
  const delimiter = fileExtension(fileName) === 'tsv' || /\t/.test(text.split('\n')[0] ?? '') ? '\t' : ','
  const allRows: string[][] = []
  let row: string[] = []
  let rowColumns = 0
  let field = ''
  let inQuotes = false
  let totalRows = 0
  let maxTotalColumns = 0

  const pushField = () => {
    rowColumns += 1
    if (row.length < maxCols) row.push(field)
    field = ''
  }
  const pushRow = () => {
    if (rowColumns === 0 && field === '') {
      row = []
      rowColumns = 0
      return
    }
    pushField()
    totalRows += 1
    maxTotalColumns = Math.max(maxTotalColumns, rowColumns)
    if (allRows.length < maxRows) allRows.push(row)
    row = []
    rowColumns = 0
  }

  for (let i = 0; i < text.length; i += 1) {
    const ch = text[i]
    if (inQuotes) {
      if (ch === '"') {
        if (text[i + 1] === '"') { field += '"'; i += 1 } else inQuotes = false
      } else {
        field += ch
      }
    } else if (ch === '"') {
      inQuotes = true
    } else if (ch === delimiter) {
      pushField()
    } else if (ch === '\n') {
      pushRow()
    } else if (ch !== '\r') {
      field += ch
    }
  }
  if (field !== '' || row.length > 0 || rowColumns > 0) pushRow()

  const maxColumns = Math.min(maxTotalColumns, maxCols)
  return {
    rows: allRows.map((current) => Array.from({ length: maxColumns }, (_, i) => current[i] ?? '')),
    maxColumns,
    totalRows,
    truncated: totalRows > maxRows || maxTotalColumns > maxCols,
  }
}

export function columnLabel(index: number): string {
  let label = ''
  let value = index + 1
  while (value > 0) {
    const remainder = (value - 1) % 26
    label = String.fromCharCode(65 + remainder) + label
    value = Math.floor((value - 1) / 26)
  }
  return label
}

export function decodePreviewBytes(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer)
  if (bytes.length >= 2 && bytes[0] === 0xff && bytes[1] === 0xfe) {
    return new TextDecoder('utf-16le').decode(bytes.subarray(2))
  }
  if (bytes.length >= 2 && bytes[0] === 0xfe && bytes[1] === 0xff) {
    return new TextDecoder('utf-16be').decode(bytes.subarray(2))
  }
  return new TextDecoder('utf-8').decode(bytes)
}
