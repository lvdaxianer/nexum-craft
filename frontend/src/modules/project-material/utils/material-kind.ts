export type MaterialKind = 'markdown' | 'pdf' | 'word' | 'excel' | 'image' | 'other'
export type MaterialKindFilter = 'all' | Exclude<MaterialKind, 'other'>

interface MaterialTypeLike {
  originalFilename?: string | null
  contentType?: string | null
}

function extensionOf(filename?: string | null): string {
  const name = filename?.trim().toLowerCase() ?? ''
  const index = name.lastIndexOf('.')
  return index >= 0 ? name.slice(index + 1) : ''
}

export function getMaterialKind(input: MaterialTypeLike): MaterialKind {
  const ext = extensionOf(input.originalFilename)
  const contentType = (input.contentType ?? '').toLowerCase().split(';')[0].trim()

  if (contentType.includes('excel') || contentType.includes('spreadsheet') || contentType === 'text/csv' || ext === 'xls' || ext === 'xlsx' || ext === 'csv') return 'excel'
  if (contentType === 'application/pdf' || contentType.includes('pdf') || ext === 'pdf') return 'pdf'
  if (contentType.includes('word') || ext === 'doc' || ext === 'docx') return 'word'
  if (contentType.startsWith('image/') || ['png', 'jpg', 'jpeg', 'gif', 'webp', 'svg', 'bmp'].includes(ext)) return 'image'
  if (!input.originalFilename || contentType.startsWith('text/') || contentType.includes('markdown') || ['md', 'markdown', 'txt'].includes(ext)) return 'markdown'
  return 'other'
}

export function isTextEditableMaterial(input: MaterialTypeLike): boolean {
  return getMaterialKind(input) === 'markdown'
}

export function matchesMaterialKind(input: MaterialTypeLike, kind?: string | null): boolean {
  const normalized = (kind ?? '').trim().toLowerCase()
  if (!normalized || normalized === 'all') return true
  return getMaterialKind(input) === normalized
}

export function formatFileSize(size?: number | null): string {
  if (size === null || size === undefined || !Number.isFinite(size) || size < 0) return '—'
  if (size < 1024) return `${size} B`
  const units = ['KB', 'MB', 'GB']
  let value = size / 1024
  let unitIndex = 0
  while (value >= 1024 && unitIndex < units.length - 1) {
    value /= 1024
    unitIndex += 1
  }
  const rounded = Math.round(value * 10) / 10
  return `${rounded} ${units[unitIndex]}`
}

export function materialBadgeText(input: MaterialTypeLike): string {
  const kind = getMaterialKind(input)
  if (kind === 'markdown' && extensionOf(input.originalFilename) === 'txt') return 'TXT'
  return { markdown: 'MD', pdf: 'PDF', word: 'DOC', excel: 'XLS', image: 'IMG', other: 'FILE' }[kind]
}
