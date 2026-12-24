export const PREVIEW_MAX_ROWS = 100
export const PREVIEW_MAX_COLS = 20

export interface WorkbookSheetPreview {
  name: string
  rows: string[][]
  formulas: Record<string, string>
  truncated: boolean
}

export interface WorkbookPreviewData {
  sheets: string[]
  activeIndex: number
  activeSheet: WorkbookSheetPreview
}

export function sanitizePreviewHtml(html: string): string {
  const doc = new DOMParser().parseFromString(html, 'text/html')
  doc.querySelectorAll('script, style, iframe, object, embed, link, meta, base').forEach((element) => element.remove())
  const allowedTags = new Set(['P', 'H1', 'H2', 'H3', 'H4', 'H5', 'H6', 'UL', 'OL', 'LI', 'TABLE', 'THEAD', 'TBODY', 'TR', 'TH', 'TD', 'STRONG', 'EM', 'B', 'I', 'U', 'S', 'BLOCKQUOTE', 'CODE', 'PRE', 'BR', 'HR', 'IMG', 'SPAN', 'DIV', 'A'])

  const clean = (element: Element) => {
    for (const child of [...element.children]) clean(child)
    if (!allowedTags.has(element.tagName)) {
      element.replaceWith(...Array.from(element.childNodes))
      return
    }
    for (const attr of [...element.attributes]) {
      const name = attr.name.toLowerCase()
      const allowed = ['colspan', 'rowspan', 'alt', 'title'].includes(name)
        || (element.tagName === 'A' && name === 'href')
        || (element.tagName === 'IMG' && name === 'src')
      if (!allowed) element.removeAttribute(attr.name)
    }
    if (element.tagName === 'A') {
      const href = element.getAttribute('href') ?? ''
      if (!/^(https?:\/\/|mailto:)/i.test(href.trim())) element.removeAttribute('href')
      else {
        element.setAttribute('target', '_blank')
        element.setAttribute('rel', 'noopener noreferrer')
      }
    }
    if (element.tagName === 'IMG') {
      const src = element.getAttribute('src') ?? ''
      if (!/^data:image\/(png|jpe?g|gif|webp);base64,/i.test(src)) element.remove()
    }
  }
  for (const child of [...doc.body.children]) clean(child)
  return doc.body.innerHTML
}

export async function parseWordPreviewHtml(arrayBuffer: ArrayBuffer): Promise<string> {
  const mod = await import('mammoth')
  const mammoth = (mod as unknown as { default?: typeof mod }).default ?? mod
  const BufferCtor = (globalThis as unknown as { Buffer?: { from: (buffer: ArrayBuffer) => unknown } }).Buffer
  const result = BufferCtor
    ? await mammoth.convertToHtml({ buffer: BufferCtor.from(arrayBuffer) } as Parameters<typeof mammoth.convertToHtml>[0])
    : await mammoth.convertToHtml({ arrayBuffer })
  return sanitizePreviewHtml(result.value)
}

export async function parseWorkbookPreview(arrayBuffer: ArrayBuffer, sheetIndex = 0): Promise<WorkbookPreviewData> {
  const mod = await import('xlsx')
  const XLSX = (mod as unknown as { default?: typeof mod }).default ?? mod
  const workbook = XLSX.read(arrayBuffer, { type: 'array' })
  const sheets = workbook.SheetNames
  const activeIndex = Math.min(Math.max(0, sheetIndex), Math.max(0, sheets.length - 1))
  const name = sheets[activeIndex] ?? ''
  const worksheet = name ? workbook.Sheets[name] : undefined
  if (!worksheet) return { sheets, activeIndex, activeSheet: { name: '', rows: [], formulas: {}, truncated: false } }

  const allRows = XLSX.utils.sheet_to_json<unknown[]>(worksheet, { header: 1, defval: '', raw: false })
  const maxColumns = allRows.reduce((max, row) => Math.max(max, row.length), 0)
  const rows = allRows.slice(0, PREVIEW_MAX_ROWS).map((row) => Array.from({ length: Math.min(row.length, PREVIEW_MAX_COLS) }, (_, c) => String(row[c] ?? '')))
  const formulas: Record<string, string> = {}
  if (worksheet['!ref']) {
    const range = XLSX.utils.decode_range(worksheet['!ref'])
    const endRow = Math.min(range.e.r, PREVIEW_MAX_ROWS - 1)
    const endCol = Math.min(range.e.c, PREVIEW_MAX_COLS - 1)
    for (let r = range.s.r; r <= endRow; r += 1) {
      for (let c = range.s.c; c <= endCol; c += 1) {
        const address = XLSX.utils.encode_cell({ r, c })
        const formula = worksheet[address]?.f
        if (formula) formulas[address] = `=${formula}`
      }
    }
  }
  return { sheets, activeIndex, activeSheet: { name, rows, formulas, truncated: allRows.length > PREVIEW_MAX_ROWS || maxColumns > PREVIEW_MAX_COLS } }
}
