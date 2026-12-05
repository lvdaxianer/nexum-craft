import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ListSkeleton from './ListSkeleton.vue'

describe('ListSkeleton', () => {
  it('renders row placeholders by default with status semantics', () => {
    const wrapper = mount(ListSkeleton)

    expect(wrapper.attributes('role')).toBe('status')
    expect(wrapper.attributes('aria-label')).toBe('正在加载')
    expect(wrapper.classes()).toContain('list-skeleton--row')
    expect(wrapper.findAll('.list-skeleton__item')).toHaveLength(4)
    expect(wrapper.findAll('.list-skeleton__block--avatar')).toHaveLength(4)
  })

  it('renders card placeholders when variant is card', () => {
    const wrapper = mount(ListSkeleton, { props: { variant: 'card' } })

    expect(wrapper.classes()).toContain('list-skeleton--card')
    expect(wrapper.findAll('.list-skeleton__item')).toHaveLength(6)
    expect(wrapper.findAll('.list-skeleton__block--icon')).toHaveLength(6)
  })

  it('honours an explicit count', () => {
    const wrapper = mount(ListSkeleton, { props: { variant: 'row', count: 2 } })

    expect(wrapper.findAll('.list-skeleton__item')).toHaveLength(2)
  })
})
