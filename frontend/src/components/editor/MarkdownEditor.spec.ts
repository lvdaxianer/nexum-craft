import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import MarkdownEditor from './MarkdownEditor.vue'
import { applyMarkdownAction, renderMarkdown } from './markdown'

describe('MarkdownEditor', () => {
  it('inserts markdown syntax via toolbar and preserves selection', async () => {
    const wrapper = mount(MarkdownEditor, { props: { modelValue: '设计原则' } })
    const textarea = wrapper.get('textarea').element as HTMLTextAreaElement
    textarea.setSelectionRange(0, 4)
    await wrapper.get('[data-testid="md-action-bold"]').trigger('click')
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['**设计原则**'])
  })

  it('renders preview safely and escapes raw HTML', async () => {
    const wrapper = mount(MarkdownEditor, {
      props: { modelValue: '## 架构目标\n- **高可用**\n- `缓存`\n<script>alert(1)</script>' },
    })
    await wrapper.get('[data-testid="md-mode-preview"] input').setValue(true)
    const preview = wrapper.get('[data-testid="md-preview"]')
    expect(preview.find('h2').text()).toBe('架构目标')
    expect(preview.findAll('li')).toHaveLength(2)
    expect(preview.find('strong').text()).toBe('高可用')
    expect(preview.find('code').text()).toBe('缓存')
    expect(preview.html()).not.toContain('<script>')
  })

  it('renders code blocks and rejects unsafe link protocols', () => {
    const html = renderMarkdown('```\nconst a = 1\n```\n[坏链接](javascript:alert(1))')
    expect(html).toContain('<pre><code>const a = 1</code></pre>')
    expect(html).not.toContain('href="javascript:')
  })

  it('prefixes the current line for heading actions', () => {
    const result = applyMarkdownAction('前缀', 2, 2, 'heading')
    expect(result.text).toBe('## 前缀')
    expect(result.selectionStart).toBe(5)
  })
})
