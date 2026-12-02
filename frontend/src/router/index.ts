import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import AuthLayout from '@/layouts/AuthLayout.vue'
import PlatformLayout from '@/layouts/PlatformLayout.vue'
import LoginPage from '@/modules/auth/pages/LoginPage.vue'
import DashboardPage from '@/modules/dashboard/pages/DashboardPage.vue'
import FeaturePlaceholderPage from '@/pages/FeaturePlaceholderPage.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      component: AuthLayout,
      children: [{ path: '', name: 'login', component: LoginPage }],
    },
    {
      path: '/',
      component: PlatformLayout,
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'dashboard',
          component: DashboardPage,
          meta: { title: '工作台' },
        },
        { path: 'projects', name: 'projects', component: FeaturePlaceholderPage, meta: { title: '项目' } },
        { path: 'projects/new', name: 'project-create', component: FeaturePlaceholderPage, meta: { title: '新建项目' } },
        { path: 'workspaces', name: 'workspaces', component: FeaturePlaceholderPage, meta: { title: '工作区' } },
        { path: 'workspaces/new', name: 'workspace-create', component: FeaturePlaceholderPage, meta: { title: '新建工作区' } },
        { path: 'organization', name: 'organization', component: FeaturePlaceholderPage, meta: { title: '组织管理' } },
        { path: 'marketplace', name: 'marketplace', component: FeaturePlaceholderPage, meta: { title: '资源广场' } },
        { path: 'audit', name: 'audit', component: FeaturePlaceholderPage, meta: { title: '审计记录' } },
        { path: 'settings', name: 'settings', component: FeaturePlaceholderPage, meta: { title: '平台设置' } },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach((to) => {
  const authStore = useAuthStore()

  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    return { name: 'login' }
  }

  if (to.name === 'login' && authStore.isAuthenticated) {
    return { name: 'dashboard' }
  }

  return true
})

export default router
