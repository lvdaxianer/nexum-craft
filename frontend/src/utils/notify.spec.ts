import { afterEach, describe, expect, it } from 'vitest'
import { ElMessage } from 'element-plus'
import { notifyError } from './notify'

describe('notifyError', () => {
  afterEach(() => {
    ElMessage.closeAll()
    document.body.innerHTML = ''
  })

  it('renders an error toast with the given message', () => {
    notifyError('加载失败，请检查网络后重试')
    const toast = document.querySelector('.el-message--error')
    expect(toast).not.toBeNull()
    expect(toast?.textContent).toContain('加载失败，请检查网络后重试')
  })
})
