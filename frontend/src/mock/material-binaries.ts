import type JSZipType from 'jszip'
import type * as XLSXTypes from 'xlsx'
import { getMaterialKind } from '@/modules/project-material/utils/material-kind'

function bytesToArrayBuffer(bytes: Uint8Array): ArrayBuffer {
  const buffer = new ArrayBuffer(bytes.byteLength)
  new Uint8Array(buffer).set(bytes)
  return buffer
}

const PDF_MIME = 'application/pdf'
const DOCX_MIME = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
const XLSX_MIME = 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'

function pdfText(text: string): string {
  return text.replace(/\\/g, '\\\\').replace(/\(/g, '\\(').replace(/\)/g, '\\)')
}

export function buildSamplePdfBytes(): Uint8Array {
  const pageOne = [
    'BT /F1 20 Tf 56 780 Td (' + pdfText('Expense Report - December 2026') + ') Tj',
    '0 -34 Td /F1 12 Tf (' + pdfText('Department: R&D  |  Applicant: Chen Mo  |  Currency: CNY') + ') Tj',
    '0 -30 Td (' + pdfText('1. Cloud AI Service       2400.00 USD      17184.00 CNY') + ') Tj',
    '0 -20 Td (' + pdfText('2. API Token Credits       1850.00 USD      13246.00 CNY') + ') Tj',
    '0 -20 Td (' + pdfText('3. Vector Index Storage     420.00 USD       3007.20 CNY') + ') Tj',
    '0 -30 Td /F1 14 Tf (' + pdfText('Total: 42816.80 CNY   Status: Approved') + ') Tj ET',
  ].join('\n')
  const pageTwo = [
    'BT /F1 18 Tf 56 780 Td (' + pdfText('Approval Records - Page 2') + ') Tj',
    '0 -32 Td /F1 12 Tf (' + pdfText('2026-12-22  Submitted by Chen Mo') + ') Tj',
    '0 -22 Td (' + pdfText('2026-12-22  Department review approved by Zhou Yuan') + ') Tj',
    '0 -22 Td (' + pdfText('2026-12-24  Finance verified by Lin Lan') + ') Tj ET',
  ].join('\n')

  const stream = (content: string) => `<< /Length ${content.length} >>\nstream\n${content}\nendstream`
  const objects = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 7 0 R >> >> /Contents 4 0 R >>',
    stream(pageOne),
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 7 0 R >> >> /Contents 6 0 R >>',
    stream(pageTwo),
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
  ]

  const encoder = new TextEncoder()
  let body = '%PDF-1.4\n'
  const offsets: number[] = []
  objects.forEach((object, index) => {
    offsets.push(encoder.encode(body).length)
    body += `${index + 1} 0 obj\n${object}\nendobj\n`
  })
  const xrefOffset = encoder.encode(body).length
  const xref = [`xref\n0 ${objects.length + 1}\n0000000000 65535 f \n`]
  offsets.forEach((offset) => xref.push(`${String(offset).padStart(10, '0')} 00000 n \n`))
  body += `${xref.join('')}trailer\n<< /Size ${objects.length + 1} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`
  return encoder.encode(body)
}

export async function buildSampleDocxBlob(): Promise<Blob> {
  const mod = await import('jszip')
  const JSZipClass = ((mod as unknown as { default?: new () => JSZipType }).default ?? mod) as unknown as new () => JSZipType
  const zip = new JSZipClass()
  zip.file('[Content_Types].xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="${DOCX_MIME}"/>
</Types>`)
  zip.folder('_rels')?.file('.rels', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>`)
  zip.folder('word')?.file('document.xml', `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>
  <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>项目需求说明书</w:t></w:r></w:p>
  <w:p><w:r><w:t>本文档说明项目资料库改版的核心目标与交付边界。</w:t></w:r></w:p>
  <w:p><w:pPr><w:pStyle w:val="Heading2"/></w:pPr><w:r><w:t>核心目标</w:t></w:r></w:p>
  <w:p><w:r><w:t>采用全宽资料列表与右侧大抽屉预览，支持 PDF、Word 与 Excel 在线阅读。</w:t></w:r></w:p>
  <w:tbl><w:tr><w:tc><w:p><w:r><w:t>能力</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>优先级</w:t></w:r></w:p></w:tc></w:tr>
  <w:tr><w:tc><w:p><w:r><w:t>在线预览</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>P0</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
</w:body></w:document>`)
  return zip.generateAsync({ type: 'blob', mimeType: DOCX_MIME })
}

export async function buildSampleWorkbookBytes(): Promise<ArrayBuffer> {
  const mod = await import('xlsx')
  const XLSX = ((mod as unknown as { default?: typeof XLSXTypes }).default ?? mod) as unknown as typeof XLSXTypes
  const workbook = XLSX.utils.book_new()
  const budget = XLSX.utils.aoa_to_sheet([
    ['2027 年度预算测算（单位：万元）'],
    [],
    ['费用科目', 'Q1 预算', 'Q2 预算', 'Q3 预算', '全年合计'],
    ['人力成本', 480, 516, 528],
    ['云资源与算力', 128, 146, 152],
    ['AI 模型调用', 96, 112, 126],
    ['软件与工具授权', 32, 34, 34],
  ])
  for (const row of [4, 5, 6, 7]) {
    budget[`E${row}`] = { t: 'n', f: `SUM(B${row}:D${row})`, v: 0 } as never
  }
  budget['!cols'] = [{ wch: 20 }, { wch: 12 }, { wch: 12 }, { wch: 12 }, { wch: 14 }]
  XLSX.utils.book_append_sheet(workbook, budget, '部门预算')

  const cashflow = XLSX.utils.aoa_to_sheet([
    ['季度现金流'],
    ['项目', 'Q1', 'Q2', 'Q3'],
    ['订阅回款', 320, 380, 410],
    ['私有化交付', 260, 310, 360],
  ])
  XLSX.utils.book_append_sheet(workbook, cashflow, '季度现金流')
  return XLSX.write(workbook, { type: 'array', bookType: 'xlsx' }) as ArrayBuffer
}

function samplePngBlob(): Blob {
  const binary = Uint8Array.from(atob('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII='), (ch) => ch.charCodeAt(0))
  return new Blob([bytesToArrayBuffer(binary)], { type: 'image/png' })
}

export async function buildMockMaterialDownload(
  meta: { title: string; content?: string; originalFilename?: string | null; contentType?: string | null },
  uploadedFile?: Blob | null,
): Promise<{ blob: Blob; filename: string }> {
  if (uploadedFile) {
    const filename = 'name' in uploadedFile && typeof uploadedFile.name === 'string'
      ? uploadedFile.name : meta.originalFilename || meta.title
    return { blob: uploadedFile, filename }
  }
  const kind = getMaterialKind(meta)
  if (kind === 'pdf') return { blob: new Blob([bytesToArrayBuffer(buildSamplePdfBytes())], { type: PDF_MIME }), filename: meta.originalFilename || `${meta.title}.pdf` }
  if (kind === 'word') return { blob: await buildSampleDocxBlob(), filename: meta.originalFilename || `${meta.title}.docx` }
  if (kind === 'excel') return { blob: new Blob([await buildSampleWorkbookBytes()], { type: XLSX_MIME }), filename: meta.originalFilename || `${meta.title}.xlsx` }
  if (kind === 'image') return { blob: samplePngBlob(), filename: meta.originalFilename || `${meta.title}.png` }
  const filename = meta.originalFilename || `${meta.title}.md`
  return { blob: new Blob([meta.content ?? ''], { type: meta.contentType || 'text/markdown;charset=UTF-8' }), filename }
}
