import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import ProjectCreatePage from './ProjectCreatePage.vue'

describe('ProjectCreatePage', () => {
  it('switches project source fields by project type', async () => {
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.text()).toContain('远程 Git 仓库地址')

    await wrapper.get('button[data-type="folder"]').trigger('click')

    expect(wrapper.text()).not.toContain('远程 Git 仓库地址')
    expect(wrapper.text()).toContain('项目目录名称')
  })
})
