import { mount } from '@vue/test-utils'
import { ElInputNumber } from 'element-plus'
import { beforeEach, describe, expect, it } from 'vitest'
import { useSessionCachePreference } from '../cache-preference'
import SessionCachePreferenceControl from './SessionCachePreferenceControl.vue'

describe('SessionCachePreferenceControl', () => {
  beforeEach(() => {
    window.localStorage.clear()
  })

  it('renders ElInputNumber 2-20 and persists changed cache limit locally', async () => {
    const wrapper = mount(SessionCachePreferenceControl)
    const inputNumber = wrapper.findComponent(ElInputNumber)
    expect(inputNumber.exists()).toBe(true)
    expect(inputNumber.props('min')).toBe(2)
    expect(inputNumber.props('max')).toBe(20)

    inputNumber.vm.$emit('change', 6)
    await wrapper.vm.$nextTick()
    expect(useSessionCachePreference().cacheLimit.value).toBe(6)
    expect(window.localStorage.getItem('nexum.sessionFocus.cacheLimit')).toBe('6')
    wrapper.unmount()
  })
})
