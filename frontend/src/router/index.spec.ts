import { createMemoryHistory, createRouter } from 'vue-router'
import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import AppSidebar from '@/components/navigation/AppSidebar.vue'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import router from './index'

describe('scenario template navigation', () => {
  beforeEach(() => {
    const pinia = createPinia()
    setActivePinia(pinia)
    const authStore = useAuthStore(pinia)
    authStore.currentUser = {
      id: 'user-router',
      name: '路由测试用户',
      username: 'router-user',
      roleName: '测试角色',
      departmentName: '',
      permissionCodes: [
        'menu:projects',
        'menu:marketplace:scenario-template',
      ],
    }
  })

  it('resolves the independent session mode routes', () => {
    expect(router.resolve('/sessions').name).toBe('sessions')
    expect(router.resolve('/sessions/archive').name).toBe('session-archive')
  })

  it('resolves the project material route without losing project context', () => {
    const route = router.resolve('/projects/project-nexum/materials')
    expect(route.name).toBe('project-materials')
    expect(route.params.id).toBe('project-nexum')
    expect(route.meta.menuPermission).toBe('menu:projects')
  })

  it('resolves the scenario template management route', () => {
    expect(router.resolve('/marketplace/scenario-template').name).toBe('marketplace-scenario-template')
    expect(router.resolve('/marketplace/scenario-template').meta.menuPermission).toBe('menu:marketplace:scenario-template')
  })

  it('redirects a direct URL to the forbidden page without the leaf menu permission', async () => {
    const pinia = createPinia()
    setActivePinia(pinia)
    const authStore = useAuthStore(pinia)
    authStore.currentUser = {
      id: 'user-router',
      name: '路由测试用户',
      username: 'router-user',
      roleName: '测试角色',
      departmentName: '',
      permissionCodes: ['menu:projects'],
    }

    await router.push('/organization/users')

    expect(router.currentRoute.value.name).toBe('forbidden')
  })

  it('shows the scenario template item under the resource marketplace menu', async () => {
    const pinia = createPinia()
    setActivePinia(pinia)
    const authStore = useAuthStore(pinia)
    authStore.currentUser = {
      id: 'user-router',
      name: '路由测试用户',
      username: 'router-user',
      roleName: '测试角色',
      departmentName: '',
      permissionCodes: ['menu:marketplace:scenario-template'],
    }
    const testRouter = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/marketplace/scenario-template', component: { template: '<div />' } }],
    })
    await testRouter.push('/marketplace/scenario-template')
    await testRouter.isReady()
    const wrapper = mount(AppSidebar, { props: { open: true }, global: { plugins: [pinia, testRouter] } })

    expect(wrapper.text()).toContain('资源广场')
    await wrapper.get('[aria-label="资源广场菜单"]').trigger('click')
    expect(document.querySelector('.nav-flyout')?.textContent).toContain('场景模板')
    expect(document.querySelector('a[href="/marketplace/scenario-template"]')).not.toBeNull()
  })
})
