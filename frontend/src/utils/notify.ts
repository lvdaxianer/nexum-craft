import { ElMessage, type MessageParams } from 'element-plus'

export function notifyError(message: string): void {
  const options: MessageParams = {
    type: 'error',
    message,
    duration: 5000,
    showClose: true,
  }
  ElMessage(options)
}
