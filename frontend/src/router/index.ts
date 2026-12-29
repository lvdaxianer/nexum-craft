import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import AuthLayout from '@/layouts/AuthLayout.vue'
import PlatformLayout from '@/layouts/PlatformLayout.vue'
import LoginPage from '@/modules/auth/pages/LoginPage.vue'
import SessionModePage from '@/modules/session/pages/SessionModePage.vue'

// 非会话核心页面懒加载，避免把广场、组织、审计、资料库、编辑器工作台代码塞进 /sessions 首屏包。
const DashboardPage = () => import('@/modules/dashboard/pages/DashboardPage.vue')
const FeaturePlaceholderPage = () => import('@/pages/FeaturePlaceholderPage.vue')
const ForbiddenPage = () => import('@/pages/ForbiddenPage.vue')
const DepartmentManagePage = () => import('@/modules/organization/pages/DepartmentManagePage.vue')
const UserManagePage = () => import('@/modules/organization/pages/UserManagePage.vue')
const RoleManagePage = () => import('@/modules/organization/pages/RoleManagePage.vue')
const ProjectListPage = () => import('@/modules/project/pages/ProjectListPage.vue')
const ProjectCreatePage = () => import('@/modules/project/pages/ProjectCreatePage.vue')
const WorkspaceListPage = () => import('@/modules/workspace/pages/WorkspaceListPage.vue')
const WorkspaceCreatePage = () => import('@/modules/workspace/pages/WorkspaceCreatePage.vue')
const WorkspaceVersionPage = () => import('@/modules/workspace/pages/WorkspaceVersionPage.vue')
const SessionWorkbenchPage = () => import('@/modules/session/pages/SessionWorkbenchPage.vue')
const DeliveryWorkbenchPage = () => import('@/modules/delivery/pages/DeliveryWorkbenchPage.vue')
const SkillMarketplacePage = () => import('@/modules/marketplace/pages/SkillMarketplacePage.vue')
const MySkillsPage = () => import('@/modules/marketplace/pages/MySkillsPage.vue')
const McpMarketplacePage = () => import('@/modules/marketplace/pages/McpMarketplacePage.vue')
const ModelMarketplacePage = () => import('@/modules/marketplace/pages/ModelMarketplacePage.vue')
const PromptMarketplacePage = () => import('@/modules/marketplace/pages/PromptMarketplacePage.vue')
const ScenarioTemplateMarketplacePage = () => import('@/modules/scenario-template/pages/ScenarioTemplateMarketplacePage.vue')
const PlatformSettingsPage = () => import('@/modules/settings/pages/PlatformSettingsPage.vue')
const GitCredentialsPage = () => import('@/modules/account/git-credentials/pages/GitCredentialsPage.vue')
const AuditLogPage = () => import('@/modules/audit/pages/AuditLogPage.vue')
const TokenUsagePage = () => import('@/modules/audit/pages/TokenUsagePage.vue')
const PublicArticleSharePage = () => import('@/pages/PublicArticleSharePage.vue')
const ProjectMaterialLibraryPage = () => import('@/modules/project-material/pages/ProjectMaterialLibraryPage.vue')
import { MENU_PERMISSION, type MenuPermissionCode } from '@/modules/auth/menu-permissions'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    menuPermission?: MenuPermissionCode
  }
}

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
          meta: { title: '工作台', menuPermission: MENU_PERMISSION.DASHBOARD },
        },
        { path: 'projects', name: 'projects', component: ProjectListPage, meta: { title: '项目', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'projects/new', name: 'project-create', component: ProjectCreatePage, meta: { title: '新建项目', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'projects/:id/materials', name: 'project-materials', component: ProjectMaterialLibraryPage, meta: { title: '项目资料库', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'projects/:id', redirect: (to) => ({ path: '/projects', query: { drawer: String(to.params.id) } }), meta: { menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'sessions', name: 'sessions', component: SessionModePage, meta: { title: '会话模式', menuPermission: MENU_PERMISSION.SESSIONS } },
        { path: 'sessions/archive', name: 'session-archive', component: SessionModePage, meta: { title: '归档会话', menuPermission: MENU_PERMISSION.SESSIONS } },
        { path: 'projects/:projectId/workspaces/:id/session', name: 'project-session-workbench', component: SessionWorkbenchPage, meta: { title: '云端会话', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'workspaces', name: 'workspaces', component: WorkspaceListPage, meta: { title: '工作区', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'workspaces/new', name: 'workspace-create', component: WorkspaceCreatePage, meta: { title: '新建工作区', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'workspaces/:id', redirect: (to) => `/workspaces/${String(to.params.id)}/session`, meta: { menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'workspaces/:id/session', name: 'session-workbench', component: SessionWorkbenchPage, meta: { title: '云端会话', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'workspaces/:id/versions', name: 'workspace-versions', component: WorkspaceVersionPage, meta: { title: '工作区版本', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'workspaces/:id/coding', name: 'coding-workbench', redirect: (to) => ({ path: `/workspaces/${String(to.params.id)}/session`, query: { editor: '1' } }), meta: { title: '工作区编辑器', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'workspaces/:id/delivery', name: 'delivery-workbench', component: DeliveryWorkbenchPage, meta: { title: '需求交付工作台', menuPermission: MENU_PERMISSION.PROJECTS } },
        { path: 'organization', redirect: '/organization/departments' },
        { path: 'organization/departments', name: 'organization-departments', component: DepartmentManagePage, meta: { title: '组织管理', menuPermission: MENU_PERMISSION.DEPARTMENTS } },
        { path: 'organization/users', name: 'organization-users', component: UserManagePage, meta: { title: '人员管理', menuPermission: MENU_PERMISSION.USERS } },
        { path: 'organization/roles', name: 'organization-roles', component: RoleManagePage, meta: { title: '角色管理', menuPermission: MENU_PERMISSION.ROLES } },
        { path: 'marketplace', redirect: '/marketplace/skill' },
        { path: 'marketplace/skill', name: 'marketplace-skill', component: SkillMarketplacePage, meta: { title: 'Skill 广场', menuPermission: MENU_PERMISSION.SKILLS } },
        { path: 'marketplace/my-skills', name: 'marketplace-my-skills', component: MySkillsPage, meta: { title: '我的 Skill', menuPermission: MENU_PERMISSION.SKILLS } },
        { path: 'marketplace/mcp', name: 'marketplace-mcp', component: McpMarketplacePage, meta: { title: 'MCP 广场', menuPermission: MENU_PERMISSION.MCP } },
        { path: 'marketplace/model', name: 'marketplace-model', component: ModelMarketplacePage, meta: { title: '模型广场', menuPermission: MENU_PERMISSION.MODELS } },
        { path: 'marketplace/prompt', name: 'marketplace-prompt', component: PromptMarketplacePage, meta: { title: 'Prompt 广场', menuPermission: MENU_PERMISSION.PROMPTS } },
        { path: 'marketplace/scenario-template', name: 'marketplace-scenario-template', component: ScenarioTemplateMarketplacePage, meta: { title: '场景模板', menuPermission: MENU_PERMISSION.SCENARIO_TEMPLATES } },
        { path: 'audit', name: 'audit', component: AuditLogPage, meta: { title: '审计记录', menuPermission: MENU_PERMISSION.AUDIT_LOGS } },
        { path: 'audit/token-usage', name: 'audit-token-usage', component: TokenUsagePage, meta: { title: 'Token 排行榜', menuPermission: MENU_PERMISSION.TOKEN_USAGE } },
        { path: 'settings', name: 'settings', component: PlatformSettingsPage, meta: { title: '平台设置', menuPermission: MENU_PERMISSION.SETTINGS } },
        { path: 'account/git-credentials', name: 'account-git-credentials', component: GitCredentialsPage, meta: { title: 'Git 凭据' } },
      ],
    },
    { path: '/forbidden', name: 'forbidden', component: ForbiddenPage, meta: { requiresAuth: true, title: '没有访问权限' } },
    { path: '/share/articles/:token', name: 'public-article-share', component: PublicArticleSharePage, meta: { title: '文章预览' } },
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

  if (to.meta.menuPermission && !authStore.hasMenuPermission(to.meta.menuPermission)) {
    return { name: 'forbidden', query: { from: to.fullPath } }
  }

  return true
})

export default router
