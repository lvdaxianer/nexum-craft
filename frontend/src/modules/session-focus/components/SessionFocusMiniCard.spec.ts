import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import type { SessionMonitorItem, SessionMonitorStatus } from '../types'
import { useSessionMonitorStore } from '../monitor.store'
import SessionFocusMiniCard from './SessionFocusMiniCard.vue'
import cardSource from './SessionFocusMiniCard.vue?raw'

/**
 * 构造测试用监控行。
 *
 * @param index 序号
 * @param status 监控状态
 * @param keyOverride 可选自定义 key（用于构造跨组重叠键）
 * @returns 监控行
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function item(index: number, status: SessionMonitorStatus = 'RUNNING', keyOverride?: string): SessionMonitorItem {
  const key = keyOverride ?? `quick:item-${index}`
  return {
    key, kind: 'QUICK', projectId: null, workspaceId: null, conversationSessionId: `item-${index}`,
    title: `会话标题 ${index}`, status, progressText: `进展 ${index}`, pendingCount: status === 'WAITING_APPROVAL' ? 1 : 0,
    taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false,
  }
}

/**
 * 挂载绑定指定监控列表与最近列表的小卡片测试实例。
 *
 * @param items 主监控列表
 * @param recentItems 最近目标列表
 * @returns Vue Test Utils 包装器与 Pinia Store
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function mountCard(items: SessionMonitorItem[], recentItems: SessionMonitorItem[] = []) {
  const pinia = createPinia()
  setActivePinia(pinia)
  const store = useSessionMonitorStore(pinia)
  store.items = items
  store.recentItems = recentItems
  const wrapper = mount(SessionFocusMiniCard, { global: { plugins: [pinia] } })
  return { wrapper, store }
}

/**
 * 小卡片双分组渲染、去重上限、空态隐藏、滚动样式与折叠交互测试集合。
 *
 * 所有用例均通过独立 Pinia 实例注入 store 状态，不依赖后端网络请求。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
describe('SessionFocusMiniCard active and recent groups', () => {
  // 每个用例前清空 localStorage
  // 避免折叠偏好与最近记录跨用例残留
  beforeEach(() => {
    window.localStorage.clear()
  })

/**
   * 验证「进行中」最多 5 条、「最近打开」最多 5 条、跨组无重复键、计数徽章与点击事件载荷正确。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('renders active max 5 and recent max 5 without overlap and emits selected key on click', async () => {
    const active = Array.from({ length: 8 }, (_, i) => item(i + 1, i === 0 ? 'WAITING_APPROVAL' : 'RUNNING'))
    const recent = [
      item(1, 'RUNNING'), // 已在进行中前 5，应被排除
      item(9, 'COMPLETED'), item(10, 'IDLE'), item(11, 'FAILED'), item(12, 'CANCELLED'), item(13, 'IDLE'), item(14, 'IDLE'),
    ]
    // active 提供 8 条活跃项、recent 提供 7 条（首条与 active 重叠）
    const { wrapper, store } = mountCard(active, recent)

    const activeGroup = wrapper.get('[data-testid="mini-card-group-active"]')
    const recentGroup = wrapper.get('[data-testid="mini-card-group-recent"]')
    // 进行中分组按钮数精确为 5（多出的第 6 条活跃项不显示）
    expect(activeGroup.findAll('.mini-session')).toHaveLength(5)
    // 最近分组在排除重叠 key 后补足 5 条，超出的第 6 条候选不显示
    expect(recentGroup.findAll('.mini-session')).toHaveLength(5)
    expect(activeGroup.text()).toContain('进行中')
    expect(recentGroup.text()).toContain('最近打开')

    // 汇总卡片全部行：两组各 5 条合计 10 条，且任意两行的稳定键不能重复
    const allRows = wrapper.findAll('.mini-session')
    expect(allRows).toHaveLength(10)
    const keys = allRows.map((row) => row.attributes('data-session-key'))
    // Set 去重后大小仍为 10，证明两组之间没有任何重复的会话行
    expect(new Set(keys).size).toBe(10)
    expect(wrapper.get('.session-mini-card__count').text()).toBe('10')
    // 最近组第 1 条应是未被排除的 item-9，其状态文案为已完成
    expect(recentGroup.text()).toContain('会话标题 9')
    expect(recentGroup.text()).toContain('已完成')

    await recentGroup.findAll('.mini-session')[0]?.trigger('click')
    expect(wrapper.emitted('select')?.[0]).toEqual([recent[1]?.key])
    expect(store.recentItems).toHaveLength(7)
    wrapper.unmount()
  })

/**
   * 验证只有最近组时不渲染空进行中组，两组皆空时卡片整体隐藏。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('shows only recent group when active group is empty and hides card when both are empty', () => {
    const empty = mountCard([])
    expect(empty.wrapper.find('[data-testid="session-mini-card"]').exists()).toBe(false)
    empty.wrapper.unmount()

    const recentOnly = mountCard([item(1, 'COMPLETED'), item(2, 'IDLE')], [item(2, 'IDLE'), item(3, 'COMPLETED')])
    // 主列表只有非活跃状态时「进行中」分组整体不渲染
    expect(recentOnly.wrapper.find('[data-testid="mini-card-group-active"]').exists()).toBe(false)
    expect(recentOnly.wrapper.get('[data-testid="mini-card-group-recent"]').findAll('.mini-session')).toHaveLength(2)
    // 标题栏计数徽章取两组实际行数之和，此处为 0+2=2
    expect(recentOnly.wrapper.get('.session-mini-card__count').text()).toBe('2')
    recentOnly.wrapper.unmount()
  })

/**
   * 验证列表挂载结构完整且标题栏收起/展开切换不破坏分组渲染。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('applies bounded max-height and internal vertical scrolling to list container', async () => {
    const active = Array.from({ length: 5 }, (_, i) => item(i + 1, 'RUNNING'))
    const recent = Array.from({ length: 5 }, (_, i) => item(i + 20, 'IDLE'))
    const { wrapper } = mountCard(active, recent)
    const list = wrapper.get('.session-mini-card__list')
    // 列表容器必须存在并携带受限最大高度与内部纵向滚动声明
    expect(list.classes()).toContain('session-mini-card__list')
    // 列表 CSS 必须包含有限 rem 最大高度和内部滚动
    expect(cardSource).toMatch(/\.session-mini-card__list\s*\{[^}]*max-height:\s*\d+(?:\.\d+)?rem/)
    expect(cardSource).toMatch(/\.session-mini-card__list\s*\{[^}]*overflow-y:\s*auto/)
    // 展开态下标题栏 aria-expanded 为 true，表示分组列表当前可见
    expect(wrapper.get('[data-testid="mini-card-toggle"]').attributes('aria-expanded')).toBe('true')

    // 点击标题栏收起后，卡片根节点出现 is-collapsed 类
    await wrapper.get('[data-testid="mini-card-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="session-mini-card"]').classes()).toContain('is-collapsed')
    // 再次点击标题栏恢复展开，移除 is-collapsed 类
    await wrapper.get('[data-testid="mini-card-toggle"]').trigger('click')
    // 恢复展开后标题栏 aria-expanded 同步回到 true
    expect(wrapper.get('[data-testid="mini-card-toggle"]').attributes('aria-expanded')).toBe('true')
    expect(wrapper.get('[data-testid="session-mini-card"]').classes()).not.toContain('is-collapsed')
    wrapper.unmount()
  })

  it('highlights only the row matching currentTargetKey prop', async () => {
    const active = [item(1, 'RUNNING'), item(2, 'RUNNING')]
    const { wrapper } = mountCard(active)
    await wrapper.setProps({ currentTargetKey: active[1]?.key })
    const rows = wrapper.findAll('.mini-session')
    expect(rows[0]?.classes()).not.toContain('is-active')
    expect(rows[1]?.classes()).toContain('is-active')
    expect(rows[1]?.attributes('aria-current')).toBe('true')
    wrapper.unmount()
  })
})
