import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import * as shareApi from '@/modules/session/public-article-share-api'
import PublicArticleSharePage from './PublicArticleSharePage.vue'

describe('PublicArticleSharePage', () => {
  beforeEach(() => vi.restoreAllMocks())
  afterEach(() => vi.unstubAllGlobals())

  async function mountPage(token = 'token-1') {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/share/articles/:token', component: PublicArticleSharePage }],
    })
    await router.push(`/share/articles/${encodeURIComponent(token)}`)
    await router.isReady()
    return { router, wrapper: mount(PublicArticleSharePage, { global: { plugins: [router] } }) }
  }

  it('loads an anonymous snapshot and safely renders Markdown structures', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '公开技术方案',
      content: '# 标题\n\n正文 [安全链接](https://example.com)\n\n[危险链接](javascript:alert(1))\n\n<script>alert(1)</script>\n\n```ts\nconst value = 1\n```\n\n| 字段 | 值 |\n| --- | --- |\n| A | B |',
      expiresAt: '2027-01-01T00:00:00Z',
      fileName: 'article.md', contentType: 'text/markdown', previewKind: 'MARKDOWN', fileSize: 180,
      downloadUrl: 'https://example.com/download/article',
    })
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-article"]').text()).toContain('公开技术方案')
    const content = wrapper.get('[data-testid="public-article-content"]')
    expect(content.find('h1').text()).toBe('标题')
    expect(content.find('pre code').text()).toContain('const value = 1')
    expect(content.find('table').exists()).toBe(true)
    expect(content.findAll('a')).toHaveLength(1)
    expect(content.html()).toContain('&lt;script&gt;alert(1)&lt;/script&gt;')
    expect(content.html()).not.toContain('javascript:')
    expect(content.html()).not.toContain('onerror')
  })

  it('shows invalid/expired/revoked link errors and supports retry', async () => {
    const load = vi.spyOn(shareApi, 'getPublicArticleShareRequest')
      .mockRejectedValueOnce(new Error('共享地址已失效'))
      .mockResolvedValue({ title: '重试成功', content: '正文', expiresAt: 'later', fileName: 'a.txt', contentType: 'text/plain', previewKind: 'TEXT', fileSize: 6, downloadUrl: 'https://example.com/download/a' })
    const { wrapper } = await mountPage('revoked-token')
    await flushPromises()

    expect(wrapper.get('[data-testid="public-share-error"]').text()).toContain('共享地址已失效')
    await wrapper.get('[data-testid="public-share-retry"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="public-article"]').text()).toContain('重试成功')
    expect(load).toHaveBeenCalledTimes(2)
  })

  it('renders plain text and keeps a download link for every published file', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '配置文件', content: 'port=11112\nmode=dev', expiresAt: 'later', fileName: 'application.properties',
      contentType: 'text/plain', previewKind: 'TEXT', fileSize: 19, downloadUrl: 'https://example.com/download/properties',
    })
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-text-content"]').text()).toContain('port=11112')
    expect(wrapper.get('[data-testid="public-share-download"]').attributes('href')).toBe('https://example.com/download/properties')
    expect(wrapper.get('[data-testid="public-share-file-meta"]').text()).toContain('application.properties')
  })

  it('previews PDF inline through a same-origin fetched Blob URL and exposes new-tab access', async () => {
    const createObjectURL = vi.fn().mockReturnValue('blob:pdf-preview')
    const revokeObjectURL = vi.fn()
    vi.stubGlobal('URL', { createObjectURL, revokeObjectURL })
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: 'PDF', content: null, expiresAt: 'later', fileName: 'report.pdf',
      contentType: 'application/pdf', previewKind: 'PDF', fileSize: 3,
      downloadUrl: 'http://127.0.0.1:11112/api/v1/public/article-shares/token-1/download',
    })
    const download = vi.spyOn(shareApi, 'downloadPublicArticleShareRequest')
      .mockResolvedValue(new Blob(['%PDF'], { type: 'application/octet-stream' }))
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(download).toHaveBeenCalledWith('/api/v1/public/article-shares/token-1/download')
    expect(wrapper.get('[data-testid="public-pdf-preview"]').attributes('src')).toBe('blob:pdf-preview')
    expect(wrapper.get('[data-testid="public-pdf-open-external"]').attributes()).toMatchObject({
      href: 'blob:pdf-preview', target: '_blank', rel: 'noopener noreferrer',
    })
    expect(wrapper.get('[data-testid="public-share-download"]').attributes('href'))
      .toBe('http://127.0.0.1:11112/api/v1/public/article-shares/token-1/download')
    wrapper.unmount()
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:pdf-preview')
  })

  it('renders pom.xml as highlighted code lines with wrap and copy tools', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: 'Maven 配置', content: '<project version="1">\n  <artifactId>demo</artifactId>\n</project>', expiresAt: 'later',
      fileName: 'pom.xml', contentType: 'application/xml', previewKind: 'TEXT', fileSize: 48,
      downloadUrl: 'https://example.com/download/pom',
    })
    const { wrapper } = await mountPage()
    await flushPromises()

    const viewer = wrapper.get('[data-testid="public-text-content"]')
    expect(viewer.text()).toContain('POM XML')
    expect(viewer.findAll('.share-code__line')).toHaveLength(3)
    expect(viewer.html()).toContain('tok-tag')
    expect(viewer.html()).toContain('tok-attr')

    await wrapper.get('[data-testid="share-code-wrap"]').trigger('click')
    expect(wrapper.get('[data-testid="share-code-scroll"]').classes()).toContain('is-nowrap')
  })

  it('previews CSV as a table and can switch back to raw text', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '数据表', content: '名称,数量\n苹果,12\n香蕉,8', expiresAt: 'later',
      fileName: 'fruits.csv', contentType: 'text/csv', previewKind: 'TEXT', fileSize: 32,
      downloadUrl: 'https://example.com/download/csv',
    })
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-csv-preview"]').findAll('tbody tr')).toHaveLength(2)
    expect(wrapper.get('[data-testid="public-csv-preview"]').text()).toContain('苹果')

    await wrapper.get('[data-testid="public-csv-mode-raw"]').trigger('click')
    expect(wrapper.find('[data-testid="public-csv-preview"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('名称,数量')
  })

  it('switches Markdown into source mode', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '说明', content: '# 标题\n正文', expiresAt: 'later', fileName: 'README.md',
      contentType: 'text/markdown', previewKind: 'MARKDOWN', fileSize: 12,
      downloadUrl: 'https://example.com/download/md',
    })
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-article-content"]').find('h1').exists()).toBe(true)
    await wrapper.get('[data-testid="public-md-mode-source"]').trigger('click')
    expect(wrapper.get('[data-testid="public-markdown-source"]').text()).toContain('# 标题')
  })

  it('shows a legacy .doc hint when a binary doc cannot be previewed inline', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '旧文档', content: null, expiresAt: 'later', fileName: 'legacy.doc',
      contentType: 'application/msword', previewKind: 'BINARY', fileSize: 1024,
      downloadUrl: 'https://example.com/download/doc',
    })
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-binary-preview"]').text()).toContain('.doc')
    expect(wrapper.get('[data-testid="public-share-download"]').attributes('href')).toBe('https://example.com/download/doc')
  })

  it('switches workbook sheets using cached bytes without re-downloading', async () => {
    const xlsxMod = await import('xlsx')
    const XLSX = (xlsxMod as unknown as { default?: typeof xlsxMod }).default ?? xlsxMod
    const sheetBook = XLSX.utils.book_new()
    XLSX.utils.book_append_sheet(sheetBook, XLSX.utils.aoa_to_sheet([['A1 内容', 10], ['第二行', 20]]), '汇总')
    XLSX.utils.book_append_sheet(sheetBook, XLSX.utils.aoa_to_sheet([['明细表头'], ['明细值']]), '明细')
    const bytes = XLSX.write(sheetBook, { type: 'array', bookType: 'xlsx' }) as ArrayBuffer

    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '工作簿', content: null, expiresAt: 'later', fileName: 'report.xlsx',
      contentType: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      previewKind: 'XLSX', fileSize: bytes.byteLength, downloadUrl: 'https://example.com/download/xlsx',
    })
    const download = vi.spyOn(shareApi, 'downloadPublicArticleShareRequest').mockResolvedValue(new Blob([bytes]))
    const { wrapper } = await mountPage()
    await flushPromises()

    const preview = wrapper.get('[data-testid="public-xlsx-preview"]')
    expect(preview.text()).toContain('汇总')
    expect(preview.text()).toContain('A1 内容')

    await wrapper.get('[data-testid="public-xlsx-tab-1"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="public-xlsx-preview"]').text()).toContain('明细值')
    expect(download).toHaveBeenCalledTimes(1)
  })

  it('shows binary metadata and download without trying to parse the file', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '压缩包', content: null, expiresAt: 'later', fileName: 'source.zip',
      contentType: 'application/zip', previewKind: 'BINARY', fileSize: 2048, downloadUrl: 'https://example.com/download/source',
    })
    const download = vi.spyOn(shareApi, 'downloadPublicArticleShareRequest')
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-share-file-meta"]').text()).toContain('source.zip')
    expect(wrapper.get('[data-testid="public-share-download"]').attributes('href')).toBe('https://example.com/download/source')
    expect(download).not.toHaveBeenCalled()
  })

  it('keeps the download action when an Office preview cannot be parsed', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '会议纪要', content: null, expiresAt: 'later', fileName: 'minutes.docx',
      contentType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document', previewKind: 'DOCX', fileSize: 2048, downloadUrl: 'https://example.com/download/minutes',
    })
    vi.spyOn(shareApi, 'downloadPublicArticleShareRequest').mockRejectedValue(new Error('预览文件损坏'))
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-share-preview-error"]').text()).toContain('预览文件损坏')
    expect(wrapper.get('[data-testid="public-share-download"]').attributes('href')).toBe('https://example.com/download/minutes')
  })

  it('releases the image Blob URL when the public page is unmounted', async () => {
    const createObjectURL = vi.fn().mockReturnValue('blob:image-preview')
    const revokeObjectURL = vi.fn()
    vi.stubGlobal('URL', { createObjectURL, revokeObjectURL })
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '架构图', content: null, expiresAt: 'later', fileName: 'diagram.png',
      contentType: 'image/png', previewKind: 'IMAGE', fileSize: 10, downloadUrl: 'https://example.com/download/diagram',
    })
    vi.spyOn(shareApi, 'downloadPublicArticleShareRequest').mockResolvedValue(new Blob(['image']))
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-image-preview"] img').attributes('src')).toBe('blob:image-preview')
    wrapper.unmount()
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:image-preview')
  })
})
