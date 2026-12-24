import { describe, expect, it } from 'vitest'
import { buildSampleDocxBlob, buildSampleWorkbookBytes, buildSamplePdfBytes } from '@/mock/material-binaries'
import { parseWordPreviewHtml, parseWorkbookPreview, sanitizePreviewHtml } from './material-preview'

describe('material preview parsers', () => {
  it('builds a real multi-page PDF fixture header and trailer', () => {
    const bytes = buildSamplePdfBytes()
    const text = new TextDecoder('latin1').decode(bytes)
    expect(text.startsWith('%PDF-1.4')).toBe(true)
    expect(text).toContain('/Type /Page')
    expect(text.trimEnd().endsWith('%%EOF')).toBe(true)
  })

  it('parses a real docx binary into html', async () => {
    const blob = await buildSampleDocxBlob()
    const html = await parseWordPreviewHtml(await blob.arrayBuffer())
    expect(html).toContain('项目需求说明书')
    expect(html).toContain('核心目标')
  })

  it('sanitizes preview html by removing scripts, event handlers and unsafe links', () => {
    const clean = sanitizePreviewHtml('<p onclick="alert(1)">正文</p><script>alert(2)</script><a href="javascript:alert(3)">坏链接</a><a href="https://example.com">好链接</a><img src="data:image/png;base64,AAAA">')
    expect(clean).toContain('正文')
    expect(clean).not.toContain('<script')
    expect(clean).not.toContain('onclick')
    expect(clean).not.toContain('javascript:')
    expect(clean).toContain('rel="noopener noreferrer"')
    expect(clean).toContain('data:image/png')
  })

  it('parses real xlsx sheets, formulas and bounded row counts', async () => {
    const bytes = await buildSampleWorkbookBytes()
    const first = await parseWorkbookPreview(bytes, 0)
    expect(first.sheets).toHaveLength(2)
    expect(first.sheets[0]).toBe('部门预算')
    expect(first.activeSheet.rows.flat()).toContain('人力成本')
    expect(Object.values(first.activeSheet.formulas)).toContain('=SUM(B4:D4)')

    const second = await parseWorkbookPreview(bytes, 1)
    expect(second.activeSheet.name).toBe('季度现金流')
  })
})
