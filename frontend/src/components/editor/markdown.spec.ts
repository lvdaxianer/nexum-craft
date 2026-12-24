import { describe, expect, it } from 'vitest'
import { renderMarkdown } from './markdown'

describe('markdown renderer', () => {
  it('renders pipe tables with inline formatting and escaped cell html', () => {
    const html = renderMarkdown('## 约定\n\n| 模块 | 负责人 |\n| --- | --- |\n| **资料库** | <script>x</script> |\n| 运行时 | 周远 |')

    expect(html).toContain('<table>')
    expect(html).toContain('<th>模块</th>')
    expect(html).toContain('<strong>资料库</strong>')
    expect(html).not.toContain('<script>')
    expect(html).toContain('&lt;script&gt;')
    expect(html).toContain('<td>周远</td>')
  })

  it('does not treat ordinary pipe text without a separator row as a table', () => {
    const html = renderMarkdown('普通说明 a | b\n下一行不是分隔线')
    expect(html).not.toContain('<table>')
  })
})
