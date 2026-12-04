import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import DeliveryWorkbenchPage from './DeliveryWorkbenchPage.vue'
import { useDeliveryStore } from '../stores/delivery.store'

async function mountPage() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/workspaces/:id/delivery', component: DeliveryWorkbenchPage }],
  })
  await router.push('/workspaces/workspace-main/delivery')
  await router.isReady()

  const wrapper = mount(DeliveryWorkbenchPage, {
    global: {
      plugins: [createPinia(), router],
      stubs: {
        AgentChatSurface: true,
        RouterLink: { template: '<a><slot /></a>' },
      },
    },
  })
  return wrapper
}

describe('DeliveryWorkbenchPage', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('shows the pipeline, rounds rail, archive tabs and empty artifact state', async () => {
    const wrapper = await mountPage()

    expect(wrapper.get('h1').text()).toBe('需求交付工作台')
    for (const label of ['需求分析', 'PRD', 'OpenSpec', '研发', '测试', '部署与验收']) {
      expect(wrapper.text()).toContain(label)
    }
    expect(wrapper.text()).toContain('交付轮次')
    expect(wrapper.text()).toContain('轮次 1')
    expect(wrapper.text()).toContain('材料')
    expect(wrapper.text()).toContain('证据链')
    expect(wrapper.text()).toContain('还没有需求理解纪要')
  })

  it('generates an artifact and moves to the next stage after approval', async () => {
    const wrapper = await mountPage()
    const store = useDeliveryStore()

    await wrapper.get('[data-testid="generate-artifact"]').trigger('click')
    expect(store.artifactStatus).toBe('生成中')

    await vi.waitFor(() => expect(store.artifactStatus).toBe('待人工审核'), { timeout: 2000 })
    await flushPromises()
    expect(wrapper.text()).toContain('需求理解纪要 v1')
    expect(wrapper.text()).toContain('等待你审核')

    await wrapper.get('[data-testid="approve-artifact"]').trigger('click')
    expect(store.activeRound.activeStage).toBe(1)
    expect(wrapper.text()).toContain('PRD · PRD')
  })

  it('rejects an artifact so it can be regenerated with a version bump', async () => {
    const wrapper = await mountPage()
    const store = useDeliveryStore()

    await wrapper.get('[data-testid="generate-artifact"]').trigger('click')
    await vi.waitFor(() => expect(store.artifactStatus).toBe('待人工审核'), { timeout: 2000 })

    await wrapper.get('[data-testid="reject-artifact"]').trigger('click')
    expect(store.artifactStatus).toBe('未生成')

    await wrapper.get('[data-testid="generate-artifact"]').trigger('click')
    await vi.waitFor(() => expect(store.artifactStatus).toBe('待人工审核'), { timeout: 2000 })
    expect(store.artifactVersion).toBe(2)
    expect(wrapper.find('[data-testid="open-version-compare"]').exists()).toBe(true)
  })

  it('starts a new round and archives the previous one', async () => {
    const wrapper = await mountPage()
    const store = useDeliveryStore()

    await wrapper.get('[data-testid="new-round"]').trigger('click')

    expect(store.rounds).toHaveLength(2)
    expect(store.activeRound.index).toBe(2)
    expect(store.activeRound.activeStage).toBe(0)
    expect(store.rounds.find((round) => round.index === 1)?.status).toBe('已完成')
    expect(wrapper.text()).toContain('轮次 2 / 共 2 轮')
  })

  it('completes the whole round after the deployment acceptance', async () => {
    await mountPage()
    const store = useDeliveryStore()

    for (let stage = 0; stage < 6; stage += 1) {
      await store.generateCurrentArtifact()
      store.approveCurrentArtifact()
    }

    expect(store.activeRound.status).toBe('已完成')
    expect(store.artifactLibrary.length).toBe(6)
  }, 10000)
})
