import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import type { SessionMonitorItem } from '../types'
import { useSessionMonitorStore } from '../monitor.store'
import SessionFocusMiniCard from './SessionFocusMiniCard.vue'

function item(index: number, status: SessionMonitorItem['status'] = 'RUNNING'): SessionMonitorItem {
  return {
    key: `quick:item-${index}`, kind: 'QUICK', projectId: null, workspaceId: null, conversationSessionId: `item-${index}`,
    title: `会话标题 ${index}`, status, progressText: `进展 ${index}`, pendingCount: status === 'WAITING_APPROVAL' ? 1 : 0,
    taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false,
  }
}

function seedStore(items: SessionMonitorItem[]) {
  const pinia = createPinia()
  setActivePinia(pinia)
  const store = useSessionMonitorStore(pinia)
  store.items = items
  return { pinia, store }
}

describe('SessionFocusMiniCard', () => {
  beforeEach(() => {
    window.localStorage.clear()
  })

  it('renders at most 10 rows with title, text status and progress and emits selected key on click', async () => {
    const items = Array.from({ length: 12 }, (_, i) => item(i + 1, i === 0 ? 'WAITING_APPROVAL' : 'RUNNING'))
    const { pinia, store } = seedStore(items)
    const wrapper = mount(SessionFocusMiniCard, { global: { plugins: [pinia] } })

    const rows = wrapper.findAll('.mini-session')
    expect(rows).toHaveLength(10)
    expect(rows[0]?.text()).toContain('待审批')
    expect(rows[0]?.text()).toContain('会话标题 1')
    expect(rows[0]?.text()).toContain('进展 1')

    await rows[2]?.trigger('click')
    expect(wrapper.emitted('select')?.[0]).toEqual([store.items[2]?.key])
    wrapper.unmount()
  })

  it('hides completely when monitor list is empty and toggles collapsed state via header', async () => {
    const { pinia } = seedStore([])
    const wrapper = mount(SessionFocusMiniCard, { global: { plugins: [pinia] } })
    expect(wrapper.find('[data-testid="session-mini-card"]').exists()).toBe(false)
    wrapper.unmount()

    const seeded = seedStore([item(1)])
    const mounted = mount(SessionFocusMiniCard, { global: { plugins: [seeded.pinia] } })
    expect(mounted.get('[data-testid="session-mini-card"]').classes()).not.toContain('is-collapsed')
    await mounted.get('[data-testid="mini-card-toggle"]').trigger('click')
    expect(mounted.get('[data-testid="session-mini-card"]').classes()).toContain('is-collapsed')
    await flushPromises()
    mounted.unmount()
  })
})
