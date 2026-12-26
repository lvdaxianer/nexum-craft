import { defineComponent, h, onActivated, onMounted, onUnmounted } from 'vue'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { useSessionMonitorStore } from '../monitor.store'
import SessionFocusChatHost from './SessionFocusChatHost.vue'

const lifecycle = {
  mounted: new Map<string, number>(),
  activated: new Map<string, number>(),
  unmounted: new Map<string, number>(),
}

function bump(map: Map<string, number>, key: string) {
  map.set(key, (map.get(key) ?? 0) + 1)
}

const FakeChatView = defineComponent({
  name: 'SessionFocusChatView',
  props: { targetKey: { type: String, required: true } },
  setup(props) {
    onMounted(() => bump(lifecycle.mounted, props.targetKey))
    onActivated(() => bump(lifecycle.activated, props.targetKey))
    onUnmounted(() => bump(lifecycle.unmounted, props.targetKey))
    return () => h('div', { class: 'fake-chat-view', 'data-key': props.targetKey }, [
      h('textarea', { class: 'fake-draft' }),
    ])
  },
})

function mountHost() {
  const container = document.createElement('div')
  document.body.appendChild(container)
  const wrapper = mount(SessionFocusChatHost, {
    attachTo: container,
    global: {
      stubs: { SessionFocusChatView: FakeChatView },
    },
  })
  const rawUnmount = wrapper.unmount.bind(wrapper)
  wrapper.unmount = () => { rawUnmount(); container.remove() }
  return wrapper
}

describe('SessionFocusChatHost layered cache', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    lifecycle.mounted.clear()
    lifecycle.activated.clear()
    lifecycle.unmounted.clear()
  })

  it('keeps hot chat DOM and draft connected across switches and drawer close', async () => {
    const store = useSessionMonitorStore()
    const wrapper = mountHost()
    store.openCacheTarget('k1')
    store.openCacheTarget('k2')
    await flushPromises()

    const k1Textarea = wrapper.get('[data-key="k1"] textarea').element as HTMLTextAreaElement
    k1Textarea.value = '未发送草稿 ABC'
    store.openCacheTarget('k3')
    await flushPromises()

    expect(wrapper.find('[data-key="k1"]').element.isConnected).toBe(true)
    expect((wrapper.get('[data-key="k1"] textarea').element as HTMLTextAreaElement).value).toBe('未发送草稿 ABC')
    expect(lifecycle.unmounted.get('k1') ?? 0).toBe(0)

    store.openCacheTarget('k1')
    await flushPromises()
    expect(wrapper.get('[data-key="k1"] textarea').element).toBe(k1Textarea)
    store.closeCacheDrawer()
    await flushPromises()
    expect(k1Textarea.isConnected).toBe(true)
    expect(lifecycle.unmounted.get('k1') ?? 0).toBe(0)
    wrapper.unmount()
  })

  it('KeepAlive caches warm wrapper instances across switches and matches include name', async () => {
    const store = useSessionMonitorStore()
    const wrapper = mountHost()
    // 先填满两个热槽，再打开两个温目标来回切换。
    store.openCacheTarget('h1')
    store.openCacheTarget('h2')
    store.openCacheTarget('w3')
    await flushPromises()
    store.openCacheTarget('w4')
    await flushPromises()
    store.openCacheTarget('w3')
    await flushPromises()

    expect(lifecycle.mounted.get('w3')).toBe(1)
    expect((lifecycle.activated.get('w3') ?? 0)).toBeGreaterThanOrEqual(2)
    expect(lifecycle.unmounted.get('w3') ?? 0).toBe(0)
    wrapper.unmount()
  })

  it('never renders active target simultaneously in hot and warm trees after pin/unpin', async () => {
    const store = useSessionMonitorStore()
    const wrapper = mountHost()
    for (const key of ['h1', 'h2', 'w3']) store.openCacheTarget(key)
    await flushPromises()
    store.pinCacheTarget('w3')
    await flushPromises()

    expect(store.cacheState.hotTargetKeys).toEqual(['w3', 'h1'])
    expect(wrapper.findAll('[data-key="w3"]')).toHaveLength(1)

    store.unpinCacheTarget('w3')
    await flushPromises()
    expect(store.cacheState.hotTargetKeys).toEqual(['h1'])
    expect(wrapper.findAll('[data-key="w3"]')).toHaveLength(1)
    wrapper.unmount()
  })
})
