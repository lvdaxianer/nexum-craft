export type MarkdownAction = 'bold' | 'italic' | 'heading' | 'quote' | 'ul' | 'ol' | 'code' | 'codeBlock' | 'link'
import { translate } from '@/i18n'

export interface MarkdownEditResult {
  text: string
  selectionStart: number
  selectionEnd: number
}

const INLINE_WRAPPERS: Record<string, { prefix: string; suffix: string; placeholder: string }> = {
  bold: { prefix: '**', suffix: '**', placeholder: translate('cp.phBold') },
  italic: { prefix: '*', suffix: '*', placeholder: translate('cp.phItalic') },
  code: { prefix: '`', suffix: '`', placeholder: translate('cp.phCode') },
  link: { prefix: '[', suffix: '](https://)', placeholder: translate('cp.phLink') },
}

const LINE_PREFIXES: Record<string, string> = {
  heading: '## ',
  quote: '> ',
  ul: '- ',
  ol: '1. ',
}

function escapeHtml(value: string): string {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function renderInline(escaped: string): string {
  return escaped
    .replace(/`([^`\n]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*\n]+)\*\*/g, '<strong>$1</strong>')
    .replace(/(^|[^*])\*([^*\n]+)\*/g, '$1<em>$2</em>')
    .replace(/\[([^\]]+)\]\(([^\s)]+)\)/g, (_match, label: string, href: string) => (
      /^(https?:\/\/|mailto:)/i.test(href)
        ? `<a href="${href}" target="_blank" rel="noopener noreferrer">${label}</a>`
        : label
    ))
}

export function applyMarkdownAction(
  source: string,
  selectionStart: number,
  selectionEnd: number,
  action: MarkdownAction,
): MarkdownEditResult {
  const start = Math.max(0, Math.min(selectionStart, source.length))
  const end = Math.max(start, Math.min(selectionEnd, source.length))
  const selected = source.slice(start, end)

  if (action === 'codeBlock') {
    const body = selected || translate('cp.phCodeBody')
    const block = `\`\`\`\n${body}\n\`\`\``
    const text = source.slice(0, start) + block + source.slice(end)
    return { text, selectionStart: start + 4, selectionEnd: start + 4 + body.length }
  }

  if (action in LINE_PREFIXES) {
    const prefix = LINE_PREFIXES[action]
    const lineStart = source.lastIndexOf('\n', start - 1) + 1
    const text = source.slice(0, lineStart) + prefix + source.slice(lineStart)
    return { text, selectionStart: start + prefix.length, selectionEnd: end + prefix.length }
  }

  const wrapper = INLINE_WRAPPERS[action]
  const content = selected || wrapper.placeholder
  const text = source.slice(0, start) + wrapper.prefix + content + wrapper.suffix + source.slice(end)
  const selectionOffset = start + wrapper.prefix.length
  return { text, selectionStart: selectionOffset, selectionEnd: selectionOffset + content.length }
}

function isTableSeparator(line?: string): boolean {
  return Boolean(line && line.includes('-') && /^\s*\|?(?:\s*:?-{3,}:?\s*\|)+\s*$/.test(line))
}

function splitTableRow(line: string): string[] {
  return line.trim().replace(/^\|/, '').replace(/\|$/, '').split('|').map((cell) => cell.trim())
}

export function renderMarkdown(source: string): string {
  const lines = source.replace(/\r\n?/g, '\n').split('\n')
  const html: string[] = []
  let inCodeBlock = false
  let listType: 'ul' | 'ol' | null = null
  let paragraph: string[] = []
  let codeLines: string[] = []

  const closeList = () => {
    if (listType) {
      html.push(`</${listType}>`)
      listType = null
    }
  }
  const flushParagraph = () => {
    if (paragraph.length > 0) {
      html.push(`<p>${paragraph.map((line) => renderInline(escapeHtml(line))).join('<br>')}</p>`)
      paragraph = []
    }
  }

  for (let lineIndex = 0; lineIndex < lines.length; lineIndex++) {
    const line = lines[lineIndex]
    const trimmed = line.trim()
    if (trimmed.startsWith('```')) {
      flushParagraph()
      closeList()
      if (inCodeBlock) {
        html.push(`<pre><code>${codeLines.join('\n')}</code></pre>`)
        codeLines = []
        inCodeBlock = false
      } else {
        inCodeBlock = true
      }
      continue
    }
    if (inCodeBlock) {
      codeLines.push(escapeHtml(line))
      continue
    }
    if (trimmed.startsWith('|') && isTableSeparator(lines[lineIndex + 1])) {
      flushParagraph()
      closeList()
      const headers = splitTableRow(trimmed)
      const bodyRows: string[][] = []
      lineIndex += 2
      while (lineIndex < lines.length && lines[lineIndex].trim().startsWith('|') && lines[lineIndex].trim()) {
        bodyRows.push(splitTableRow(lines[lineIndex]))
        lineIndex++
      }
      lineIndex--
      html.push(`<table><thead><tr>${headers.map((cell) => `<th>${renderInline(escapeHtml(cell))}</th>`).join('')}</tr></thead><tbody>${bodyRows.map((row) => `<tr>${headers.map((_, colIndex) => `<td>${renderInline(escapeHtml(row[colIndex] ?? ''))}</td>`).join('')}</tr>`).join('')}</tbody></table>`)
      continue
    }
    if (!trimmed) {
      flushParagraph()
      closeList()
      continue
    }
    const heading = /^(#{1,4})\s+(.+)$/.exec(trimmed)
    if (heading) {
      flushParagraph()
      closeList()
      const level = heading[1].length
      html.push(`<h${level}>${renderInline(escapeHtml(heading[2]))}</h${level}>`)
      continue
    }
    if (/^(-{3,}|\*{3,})$/.test(trimmed)) {
      flushParagraph()
      closeList()
      html.push('<hr>')
      continue
    }
    const quote = /^>\s?(.*)$/.exec(trimmed)
    if (quote) {
      flushParagraph()
      closeList()
      html.push(`<blockquote>${renderInline(escapeHtml(quote[1]))}</blockquote>`)
      continue
    }
    const unordered = /^[-*]\s+(.+)$/.exec(trimmed)
    if (unordered) {
      flushParagraph()
      if (listType !== 'ul') {
        closeList()
        html.push('<ul>')
        listType = 'ul'
      }
      html.push(`<li>${renderInline(escapeHtml(unordered[1]))}</li>`)
      continue
    }
    const ordered = /^\d+\.\s+(.+)$/.exec(trimmed)
    if (ordered) {
      flushParagraph()
      if (listType !== 'ol') {
        closeList()
        html.push('<ol>')
        listType = 'ol'
      }
      html.push(`<li>${renderInline(escapeHtml(ordered[1]))}</li>`)
      continue
    }
    closeList()
    paragraph.push(line)
  }
  if (inCodeBlock) html.push(`<pre><code>${codeLines.join('\n')}</code></pre>`)
  flushParagraph()
  closeList()
  return html.join('')
}
