import { ref } from 'vue'

const detailDrawerOpen = ref(false)
const detailDrawerMaterialId = ref<string | null>(null)
const detailDrawerView = ref<'content' | 'info'>('content')
const justUploadedId = ref<string | null>(null)

export function useMaterialDrawerState() {
  return { detailDrawerOpen, detailDrawerMaterialId, detailDrawerView, justUploadedId }
}
