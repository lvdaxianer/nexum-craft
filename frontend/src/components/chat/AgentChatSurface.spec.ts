import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import AgentChatSurface from './AgentChatSurface.vue'

describe('AgentChatSurface', () => {
  it('registers the nexum-chat element and forwards host attributes', () => {
    const wrapper = mount(AgentChatSurface, {
      props: {
        sessionId: 'session-1',
        apiBaseUrl: 'http://localhost:4096',
        title: '需求会话',
      },
    })

    const element = wrapper.get('nexum-chat')
    expect(element.attributes('session-id')).toBe('session-1')
    expect(element.attributes('api-base-url')).toBe('http://localhost:4096')
    expect(element.attributes('title')).toBe('需求会话')
    expect(element.attributes('theme')).toBe('light')
    expect(element.attributes('show-header')).toBe('false')
    expect(customElements.get('nexum-chat')).toBeDefined()
  })
})
