import { describe, expect, it } from 'vitest'
import { formatFileSize, getMaterialKind, isTextEditableMaterial, matchesMaterialKind } from './material-kind'

describe('material kind helpers', () => {
  it('classifies office, pdf, image and text formats by filename and content type', () => {
    expect(getMaterialKind({ originalFilename: '报销.PDF', contentType: 'application/pdf' })).toBe('pdf')
    expect(getMaterialKind({ originalFilename: '需求.docx', contentType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' })).toBe('word')
    expect(getMaterialKind({ originalFilename: '旧表.xls', contentType: 'application/vnd.ms-excel' })).toBe('excel')
    expect(getMaterialKind({ originalFilename: '数据.csv', contentType: 'text/csv' })).toBe('excel')
    expect(getMaterialKind({ originalFilename: '架构.png', contentType: 'image/png' })).toBe('image')
    expect(getMaterialKind({ originalFilename: null, contentType: null })).toBe('markdown')
    expect(getMaterialKind({ originalFilename: '说明.txt', contentType: 'text/plain' })).toBe('markdown')
    expect(getMaterialKind({ originalFilename: '归档.zip', contentType: 'application/zip' })).toBe('other')
  })

  it('only treats text-like materials as online editable', () => {
    expect(isTextEditableMaterial({ originalFilename: null, contentType: null })).toBe(true)
    expect(isTextEditableMaterial({ originalFilename: 'a.md', contentType: 'text/markdown' })).toBe(true)
    expect(isTextEditableMaterial({ originalFilename: 'a.pdf', contentType: 'application/pdf' })).toBe(false)
    expect(isTextEditableMaterial({ originalFilename: 'a.zip', contentType: 'application/zip' })).toBe(false)
    expect(isTextEditableMaterial({ originalFilename: 'a.docx', contentType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' })).toBe(false)
  })

  it('matches server-aligned kind filters and formats byte sizes', () => {
    const csv = { originalFilename: '数据.csv', contentType: 'text/csv' }
    expect(matchesMaterialKind(csv, 'excel')).toBe(true)
    expect(matchesMaterialKind(csv, 'markdown')).toBe(false)
    expect(matchesMaterialKind(csv, 'all')).toBe(true)
    expect(formatFileSize(null)).toBe('—')
    expect(formatFileSize(1536)).toBe('1.5 KB')
    expect(formatFileSize(2516582)).toBe('2.4 MB')
  })
})
