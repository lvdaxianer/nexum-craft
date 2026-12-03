import { reactive } from 'vue'

const splashState = reactive({ visible: false, message: '正在进入工作台' })

/**
 * 全屏品牌转场：登录成功等关键跳转时显示，覆盖路由切换瞬间。
 *
 * @returns 转场状态与控制方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function useSplash() {
  function showSplash(message = '正在进入工作台') {
    splashState.message = message
    splashState.visible = true
  }

  function hideSplash() {
    splashState.visible = false
  }

  return { splashState, showSplash, hideSplash }
}
