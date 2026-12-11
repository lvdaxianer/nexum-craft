import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import IconPicker from './IconPicker.vue'

describe('IconPicker', () => {
  it('renders preset swatches and emits the chosen emoji without manual typing', async () => {
    const wrapper = mount(IconPicker, { props: { modelValue: '✦' } })
    expect(wrapper.find('[data-testid="icon-option-通用模板"]').attributes('aria-pressed')).toBe('true')
    await wrapper.get('[data-testid="icon-option-架构设计"]').trigger('click')
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['🏗️'])
  })

  it('keeps an existing non-preset icon visible when editing', () => {
    const wrapper = mount(IconPicker, { props: { modelValue: '🤖' } })
    expect(wrapper.get('[data-testid="icon-option-custom"]').text()).toBe('🤖')
    expect(wrapper.text()).toContain('已有自定义图标')
  })
})
