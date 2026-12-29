import { describe, expect, it } from 'vitest'
import {
  columnLabel,
  decodePreviewBytes,
  highlightCodeLines,
  languageBadge,
  parseDelimitedText,
  resolveCodeLanguage,
  tryFormatJson,
} from './share-preview'

describe('share-preview utils', () => {
  it('detects code languages and badges for common project files', () => {
    expect(resolveCodeLanguage('pom.xml', 'application/xml')).toBe('xml')
    expect(languageBadge('pom.xml', 'application/xml')).toBe('POM XML')
    expect(resolveCodeLanguage('package.json', 'application/json')).toBe('json')
    expect(resolveCodeLanguage('Dockerfile', 'application/octet-stream')).toBe('text')
    expect(resolveCodeLanguage('Main.java', 'text/plain')).toBe('code')
  })

  it('highlights XML tags, attributes and multi-line comments while escaping raw markup', () => {
    const lines = highlightCodeLines('<!-- note\n<script> -->\n<project><groupId>com.demo</groupId></project>', 'xml')
    expect(lines).toHaveLength(3)
    expect(lines[0]).toContain('tok-com')
    expect(lines[1]).toContain('tok-com')
    expect(lines[1]).not.toContain('<script>')
    expect(highlightCodeLines('<script>alert(1)</script>', 'xml').join('')).not.toContain('<script>')
    expect(highlightCodeLines('<a href="x">y</a>', 'xml').join('')).toContain('tok-attr')
  })

  it('highlights JSON keys and formats valid JSON safely', () => {
    const html = highlightCodeLines('{"name": "nexum", "count": 2}', 'json').join('')
    expect(html).toContain('tok-key')
    expect(html).toContain('tok-str')
    expect(html).toContain('tok-num')
    expect(tryFormatJson('{"a":1}')).toBe('{\n  "a": 1\n}')
    expect(tryFormatJson('{broken')).toBeNull()
  })

  it('parses quoted CSV cells with embedded commas and newlines and reports truncation', () => {
    const parsed = parseDelimitedText('name,note\n"alpha, beta","line1\nline2"\nlast,ok\n', 'demo.csv', 2, 5)
    expect(parsed.totalRows).toBe(3)
    expect(parsed.rows).toHaveLength(2)
    expect(parsed.rows[1][0]).toBe('alpha, beta')
    expect(parsed.rows[1][1]).toContain('line1')
    expect(parsed.truncated).toBe(true)
  })

  it('supports TSV and column labels and decodes UTF-16 text bytes', () => {
    expect(parseDelimitedText('a\tb\n1\t2\n', 'demo.tsv').rows[0]).toEqual(['a', 'b'])
    expect(columnLabel(0)).toBe('A')
    expect(columnLabel(25)).toBe('Z')
    expect(columnLabel(26)).toBe('AA')
    const bytes = new Uint8Array([0xff, 0xfe, 0x41, 0x00])
    expect(decodePreviewBytes(bytes.buffer)).toBe('A')
  })
})
