import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { useServiceWorker } from '@/composables/useServiceWorker'
import './styles/global.scss'

useServiceWorker()

const pinia = createPinia()
const authStore = useAuthStore(pinia)
authStore.setAuthenticationLossNavigation(() => {
  if (router.currentRoute.value.name !== 'login') void router.replace({ name: 'login' })
})

createApp(App)
  .use(pinia)
  .use(ElementPlus)
  .use(router)
  .mount('#app')
