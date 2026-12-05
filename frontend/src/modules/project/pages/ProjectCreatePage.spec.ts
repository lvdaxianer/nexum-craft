import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { flushPromises } from '@vue/test-utils'
import { ElOption, ElSelect } from 'element-plus'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import ProjectCreatePage from './ProjectCreatePage.vue'

describe('ProjectCreatePage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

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

  it('switches to a reference-only QA project and keeps the first-session action', async () => {
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('button[data-scenario="qa"]').trigger('click')

    expect(wrapper.text()).toContain('问答项目只需要参考资料')
    expect(wrapper.text()).not.toContain('远程 Git 仓库地址')
    expect(wrapper.get('[data-testid="project-submit"]').text()).toContain('创建项目并进入会话')
  })

  it('loads enabled models and requires both model types', async () => {
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    const [textSelect, multimodalSelect] = wrapper.findAllComponents(ElSelect)
    const optionLabels = (select: (typeof textSelect)) => select.findAllComponents(ElOption).map((option) => option.props('label')).join(' ')

    await vi.waitFor(() => expect(optionLabels(textSelect)).toContain('Nexum Code Pro'))

    expect(optionLabels(multimodalSelect)).toContain('本地快速模型')
    expect(wrapper.get('[data-testid="project-submit"]').attributes('disabled')).toBeDefined()

    await wrapper.get('[data-testid="project-name-input"]').setValue('双模型项目')
    await wrapper.get('[data-testid="project-source-input"]').setValue('空白目录')
    textSelect.vm.$emit('update:modelValue', 'model-nexum')
    multimodalSelect.vm.$emit('update:modelValue', 'model-local')
    await wrapper.vm.$nextTick()

    expect(wrapper.get('[data-testid="project-submit"]').attributes('disabled')).toBeUndefined()
  })

  it('keeps entered project data visible when model loading fails', async () => {
    mockApiControl.failNext('/models', new ApiError(503, 'MODEL_UNAVAILABLE', '模型服务暂不可用'))
    const wrapper = mount(ProjectCreatePage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('input').setValue('保留输入的项目')
    await vi.waitFor(() => expect(wrapper.text()).toContain('模型服务暂不可用'))

    expect(wrapper.get('input').element.value).toBe('保留输入的项目')
    expect(wrapper.text()).toContain('模型服务暂不可用')
  })
})
