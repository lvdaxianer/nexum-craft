import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import AuthLayout from '@/layouts/AuthLayout.vue'
import PlatformLayout from '@/layouts/PlatformLayout.vue'
import LoginPage from '@/modules/auth/pages/LoginPage.vue'
import DashboardPage from '@/modules/dashboard/pages/DashboardPage.vue'
import FeaturePlaceholderPage from '@/pages/FeaturePlaceholderPage.vue'
import DepartmentManagePage from '@/modules/organization/pages/DepartmentManagePage.vue'
import UserManagePage from '@/modules/organization/pages/UserManagePage.vue'
import RoleManagePage from '@/modules/organization/pages/RoleManagePage.vue'
import ProjectListPage from '@/modules/project/pages/ProjectListPage.vue'
import ProjectCreatePage from '@/modules/project/pages/ProjectCreatePage.vue'
import WorkspaceListPage from '@/modules/workspace/pages/WorkspaceListPage.vue'
import WorkspaceCreatePage from '@/modules/workspace/pages/WorkspaceCreatePage.vue'
import WorkspaceVersionPage from '@/modules/workspace/pages/WorkspaceVersionPage.vue'
import SessionWorkbenchPage from '@/modules/session/pages/SessionWorkbenchPage.vue'
import SessionModePage from '@/modules/session/pages/SessionModePage.vue'
import CodingWorkbenchPage from '@/modules/coding/pages/CodingWorkbenchPage.vue'
import DeliveryWorkbenchPage from '@/modules/delivery/pages/DeliveryWorkbenchPage.vue'
import SkillMarketplacePage from '@/modules/marketplace/pages/SkillMarketplacePage.vue'
import McpMarketplacePage from '@/modules/marketplace/pages/McpMarketplacePage.vue'
import ModelMarketplacePage from '@/modules/marketplace/pages/ModelMarketplacePage.vue'
import PromptMarketplacePage from '@/modules/marketplace/pages/PromptMarketplacePage.vue'
import ScenarioTemplateMarketplacePage from '@/modules/scenario-template/pages/ScenarioTemplateMarketplacePage.vue'
import PlatformSettingsPage from '@/modules/settings/pages/PlatformSettingsPage.vue'
import AuditLogPage from '@/modules/audit/pages/AuditLogPage.vue'
import TokenUsagePage from '@/modules/audit/pages/TokenUsagePage.vue'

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
        { path: 'projects', name: 'projects', component: ProjectListPage, meta: { title: '项目' } },
        { path: 'projects/new', name: 'project-create', component: ProjectCreatePage, meta: { title: '新建项目' } },
        { path: 'projects/:id', redirect: (to) => ({ path: '/projects', query: { drawer: String(to.params.id) } }) },
        { path: 'sessions', name: 'sessions', component: SessionModePage, meta: { title: '会话模式' } },
        { path: 'sessions/archive', name: 'session-archive', component: SessionModePage, meta: { title: '归档会话' } },
        { path: 'projects/:projectId/workspaces/:id/session', name: 'project-session-workbench', component: SessionWorkbenchPage, meta: { title: '云端会话' } },
        { path: 'workspaces', name: 'workspaces', component: WorkspaceListPage, meta: { title: '工作区' } },
        { path: 'workspaces/new', name: 'workspace-create', component: WorkspaceCreatePage, meta: { title: '新建工作区' } },
        { path: 'workspaces/:id', redirect: (to) => `/workspaces/${String(to.params.id)}/session` },
        { path: 'workspaces/:id/session', name: 'session-workbench', component: SessionWorkbenchPage, meta: { title: '云端会话' } },
        { path: 'workspaces/:id/versions', name: 'workspace-versions', component: WorkspaceVersionPage, meta: { title: '工作区版本' } },
        { path: 'workspaces/:id/coding', name: 'coding-workbench', component: CodingWorkbenchPage, meta: { title: 'Coding 工作台' } },
        { path: 'workspaces/:id/delivery', name: 'delivery-workbench', component: DeliveryWorkbenchPage, meta: { title: '需求交付工作台' } },
        { path: 'organization', redirect: '/organization/departments' },
        { path: 'organization/departments', name: 'organization-departments', component: DepartmentManagePage, meta: { title: '组织管理' } },
        { path: 'organization/users', name: 'organization-users', component: UserManagePage, meta: { title: '人员管理' } },
        { path: 'organization/roles', name: 'organization-roles', component: RoleManagePage, meta: { title: '角色管理' } },
        { path: 'marketplace', redirect: '/marketplace/skill' },
        { path: 'marketplace/skill', name: 'marketplace-skill', component: SkillMarketplacePage, meta: { title: 'Skill 广场' } },
        { path: 'marketplace/mcp', name: 'marketplace-mcp', component: McpMarketplacePage, meta: { title: 'MCP 广场' } },
        { path: 'marketplace/model', name: 'marketplace-model', component: ModelMarketplacePage, meta: { title: '模型广场' } },
        { path: 'marketplace/prompt', name: 'marketplace-prompt', component: PromptMarketplacePage, meta: { title: 'Prompt 广场' } },
        { path: 'marketplace/scenario-template', name: 'marketplace-scenario-template', component: ScenarioTemplateMarketplacePage, meta: { title: '场景模板' } },
        { path: 'audit', name: 'audit', component: AuditLogPage, meta: { title: '审计记录' } },
        { path: 'audit/token-usage', name: 'audit-token-usage', component: TokenUsagePage, meta: { title: 'Token 排行榜' } },
        { path: 'settings', name: 'settings', component: PlatformSettingsPage, meta: { title: '平台设置' } },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach(async (to) => {
  const authStore = useAuthStore()
  await authStore.initialize()

  if (to.meta.requiresAuth && !authStore.isAuthenticated) {
    return { name: 'login' }
  }

  if (to.name === 'login' && authStore.isAuthenticated) {
    return { name: 'dashboard' }
  }

  return true
})

export default router
