import { watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useRegisterSW } from 'virtual:pwa-register/vue'

export function useServiceWorker(): void {
  if (!import.meta.env.PROD) return
  const { needRefresh, updateServiceWorker } = useRegisterSW()
  watch(needRefresh, (value) => {
    if (!value) return
    ElMessage({
      message: '新版本已就绪，点击关闭按钮刷新立即生效',
      type: 'success',
      duration: 0,
      showClose: true,
      onClose: () => updateServiceWorker(true),
    })
  })
}
