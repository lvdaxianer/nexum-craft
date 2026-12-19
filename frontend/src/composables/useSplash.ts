import { reactive } from 'vue'
import { translate } from '@/i18n'

const splashState = reactive({ visible: false, message: translate('splash.entering') })

/**
 * 全屏品牌转场：登录成功等关键跳转时显示，覆盖路由切换瞬间。
 *
 * @returns 转场状态与控制方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
export function useSplash() {
  function showSplash(message = translate('splash.entering')) {
    splashState.message = message
    splashState.visible = true
  }

  function hideSplash() {
    splashState.visible = false
  }

  return { splashState, showSplash, hideSplash }
}
