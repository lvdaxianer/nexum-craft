import { computed, nextTick, onBeforeUnmount, onMounted, shallowRef, type ComputedRef, type Ref } from 'vue'
import {
  clampDockPosition,
  clearStoredDockPosition,
  readStoredDockPosition,
  writeStoredDockPosition,
  type DockPosition,
  type DockPositionStorage,
} from './dock-position'
import { CARD_DRAG_THRESHOLD_PX } from './constants'

interface ActiveDragSession {
  pointerId: number
  startClientX: number
  startClientY: number
  originX: number
  originY: number
  cardWidth: number
  cardHeight: number
  previousPosition: DockPosition | undefined
  moved: boolean
}

export interface DockDragController {
  isDragging: Ref<boolean>
  dockStyle: ComputedRef<Record<string, string>>
  handleDockPointerDown: (event: PointerEvent) => void
  resetDockPosition: () => void
}

function browserStorage(): DockPositionStorage {
  return window.localStorage
}

/**
 * 管理会话进度浮层的指针拖拽、键盘取消、双击复位、视口缩放收敛与位置持久化。
 *
 * @param dockRef 固定定位容器元素引用
 * @param storage 位置持久化存储适配器
 * @returns 拖拽状态、容器内联样式与事件入口
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
export function useDockDrag(
  dockRef: Ref<HTMLElement | null>,
  storage: DockPositionStorage = browserStorage(),
): DockDragController {
  const position = shallowRef<DockPosition | undefined>(readStoredDockPosition(storage))
  const isDragging = shallowRef(false)
  let activeDrag: ActiveDragSession | null = null

  const dockStyle = computed((): Record<string, string> => {
    if (!position.value) return {}
    return {
      left: `${position.value.x}px`,
      top: `${position.value.y}px`,
      right: 'auto',
      bottom: 'auto',
    }
  })

  /**
   * 判断按下目标是否来自标题栏拖拽区，且不是收起按钮。
   *
   * @param target 事件目标
   * @returns 是否允许发起拖拽
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function isDragHandleTarget(target: EventTarget | null): boolean {
    if (!(target instanceof Element)) return false
    if (target.closest('.session-mini-card__toggle')) return false
    return Boolean(target.closest('.session-mini-card__head'))
  }

  /**
   * 绑定拖拽期间的窗口级移动、抬起与键盘监听。
   *
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function attachDragListeners(): void {
    window.addEventListener('pointermove', handleWindowPointerMove)
    window.addEventListener('pointerup', handleWindowPointerUp)
    window.addEventListener('pointercancel', handleWindowPointerCancel)
    window.addEventListener('keydown', handleWindowKeydown)
    window.addEventListener('blur', handleWindowBlur)
  }

  /**
   * 解绑拖拽期间的窗口级监听，确保组件卸载或异常结束时无残留。
   *
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function detachDragListeners(): void {
    window.removeEventListener('pointermove', handleWindowPointerMove)
    window.removeEventListener('pointerup', handleWindowPointerUp)
    window.removeEventListener('pointercancel', handleWindowPointerCancel)
    window.removeEventListener('keydown', handleWindowKeydown)
    window.removeEventListener('blur', handleWindowBlur)
  }

  /**
   * 构造一次拖拽会话快照，未自定义位置时以当前渲染位置作为起点避免跳动。
   *
   * @param event 指针按下事件
   * @param rect 浮层当前边界矩形
   * @returns 拖拽会话快照
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function createDragSession(event: PointerEvent, rect: DOMRect): ActiveDragSession {
    return {
      pointerId: event.pointerId,
      startClientX: event.clientX,
      startClientY: event.clientY,
      originX: position.value?.x ?? rect.left,
      originY: position.value?.y ?? rect.top,
      cardWidth: rect.width,
      cardHeight: rect.height,
      previousPosition: position.value ? { ...position.value } : undefined,
      moved: false,
    }
  }

  /**
   * 标题栏按下后进入待拖拽状态，移动超过阈值才正式拖动。
   *
   * @param event 指针按下事件
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function handleDockPointerDown(event: PointerEvent): void {
    if (event.button !== 0 || activeDrag || !isDragHandleTarget(event.target)) return
    const dockEl = dockRef.value
    if (!dockEl) return
    activeDrag = createDragSession(event, dockEl.getBoundingClientRect())
    attachDragListeners()
  }

  /**
   * 按指针位移更新浮层坐标并限制在视口内，同时避免拖动时选中文本。
   *
   * @param event 指针移动事件
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function handleWindowPointerMove(event: PointerEvent): void {
    if (!activeDrag || event.pointerId !== activeDrag.pointerId) return
    const deltaX = event.clientX - activeDrag.startClientX
    const deltaY = event.clientY - activeDrag.startClientY
    if (!activeDrag.moved && Math.hypot(deltaX, deltaY) < CARD_DRAG_THRESHOLD_PX) return
    activeDrag.moved = true
    isDragging.value = true
    position.value = clampDockPosition(
      { x: activeDrag.originX + deltaX, y: activeDrag.originY + deltaY },
      activeDrag.cardWidth,
      activeDrag.cardHeight,
      window.innerWidth,
      window.innerHeight,
    )
    event.preventDefault()
  }

  /**
   * 结束一次拖拽：提交时写入本地存储，取消时回滚到拖拽前的位置。
   *
   * @param commit 是否确认落点（false 表示取消并还原）
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function finishDrag(commit: boolean): void {
    if (!activeDrag) return
    const session = activeDrag
    activeDrag = null
    detachDragListeners()
    isDragging.value = false
    if (!commit) {
      position.value = session.previousPosition
      return
    }
    // 仅发生真实位移才持久化，纯点击标题栏不产生自定义坐标
    if (session.moved && position.value) writeStoredDockPosition(storage, position.value)
  }

  /**
   * 指针抬起时确认拖拽落点。
   *
   * @param event 指针抬起事件
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function handleWindowPointerUp(event: PointerEvent): void {
    if (activeDrag && event.pointerId !== activeDrag.pointerId) return
    finishDrag(true)
  }

  /**
   * 浏览器原生取消指针（如来电或系统手势）时回滚位置。
   *
   * @param event 指针取消事件
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function handleWindowPointerCancel(event: PointerEvent): void {
    if (activeDrag && event.pointerId !== activeDrag.pointerId) return
    finishDrag(false)
  }

  /**
   * 拖拽过程中按 Escape 取消移动并还原原位置。
   *
   * @param event 键盘事件
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function handleWindowKeydown(event: KeyboardEvent): void {
    if (event.key !== 'Escape' || !activeDrag) return
    event.preventDefault()
    finishDrag(false)
  }

  /**
   * 窗口失焦（如拖拽中切换应用）时取消未完成的拖拽并还原原位置。
   *
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function handleWindowBlur(): void {
    finishDrag(false)
  }

  /**
   * 清除自定义坐标并恢复默认右下角固定位置。
   *
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function resetDockPosition(): void {
    finishDrag(false)
    clearStoredDockPosition(storage)
    position.value = undefined
  }

  /**
   * 窗口尺寸变化或初始恢复坐标时收敛坐标，防止浮层超出当前屏幕。
   *
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function clampPositionToViewport(): void {
    const dockEl = dockRef.value
    if (!position.value || !dockEl) return
    const rect = dockEl.getBoundingClientRect()
    position.value = clampDockPosition(
      position.value,
      rect.width,
      rect.height,
      window.innerWidth,
      window.innerHeight,
    )
    writeStoredDockPosition(storage, position.value)
  }

  onMounted(() => {
    window.addEventListener('resize', clampPositionToViewport)
    void nextTick(clampPositionToViewport)
  })

  onBeforeUnmount(() => {
    window.removeEventListener('resize', clampPositionToViewport)
    finishDrag(false)
  })

  return { isDragging, dockStyle, handleDockPointerDown, resetDockPosition }
}
