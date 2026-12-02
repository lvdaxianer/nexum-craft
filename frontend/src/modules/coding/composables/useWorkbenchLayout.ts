import { shallowRef } from 'vue'

export type WorkbenchPanel = 'files' | 'editor' | 'agent' | 'terminal' | 'diff'

export const workbenchPanels: Array<{ id: WorkbenchPanel; label: string }> = [
  { id: 'files', label: '文件树' },
  { id: 'editor', label: '编辑器' },
  { id: 'agent', label: 'Agent' },
  { id: 'terminal', label: '终端' },
  { id: 'diff', label: '变更预览' },
]

/**
 * 创建响应式工作台面板布局状态。
 * @return 面板状态和切换方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function useWorkbenchLayout() {
  const activePanel = shallowRef<WorkbenchPanel>('editor')

  /**
   * 切换移动端当前面板。
   * @param panel 目标面板
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function selectPanel(panel: WorkbenchPanel) {
    activePanel.value = panel
  }

  /**
   * 切换平板布局中的右侧工具面板。
   * @param panel Agent 或终端面板
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function selectRightPanel(panel: 'agent' | 'terminal') {
    activePanel.value = panel
  }

  return { activePanel, selectPanel, selectRightPanel }
}
