import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ListEmpty from './ListEmpty.vue'

describe('ListEmpty', () => {
  it('renders the title, description and status semantics', () => {
    const wrapper = mount(ListEmpty, {
      props: { title: '暂无项目', description: '先创建一个项目。' },
    })

    expect(wrapper.attributes('role')).toBe('status')
    expect(wrapper.get('strong').text()).toBe('暂无项目')
    expect(wrapper.text()).toContain('先创建一个项目。')
  })

  it('renders the action slot when provided', () => {
    const wrapper = mount(ListEmpty, {
      props: { title: '暂无工作区' },
      slots: { default: '<a href="/workspaces/new">新建工作区</a>' },
    })

    expect(wrapper.get('.list-empty__action a').text()).toBe('新建工作区')
  })

  it('omits the action container when no slot is provided', () => {
    const wrapper = mount(ListEmpty, { props: { title: '暂无数据' } })

    expect(wrapper.find('.list-empty__action').exists()).toBe(false)
    expect(wrapper.find('.list-empty__description').exists()).toBe(false)
  })
})
