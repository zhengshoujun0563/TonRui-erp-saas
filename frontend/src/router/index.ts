import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import LoginView from '../views/LoginView.vue'
import AppLayout from '../views/AppLayout.vue'
import DashboardView from '../views/DashboardView.vue'
import SkuListView from '../views/SkuListView.vue'
import PartnersView from '../views/PartnersView.vue'
import MasterAuxView from '../views/MasterAuxView.vue'
import OtherStockInView from '../views/OtherStockInView.vue'
import OpeningInitView from '../views/OpeningInitView.vue'
import SystemSettingsView from '../views/SystemSettingsView.vue'
import RolesPermissionsView from '../views/RolesPermissionsView.vue'
import AuditRecycleView from '../views/AuditRecycleView.vue'
import PlatformTenantsView from '../views/PlatformTenantsView.vue'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: LoginView, meta: { title: '登录 · 生意通' } },
    {
      path: '/',
      component: AppLayout,
      redirect: '/dashboard',
      children: [
        { path: 'dashboard', name: 'dashboard', component: DashboardView, meta: { title: '经营工作台', subtitle: '实时掌握库存结存、单据动态与经营全貌' } },
        { path: 'skus', name: 'skus', component: SkuListView, meta: { title: '商品档案', subtitle: '统一维护商品编码、规格、单位及参考进售价' } },
        { path: 'partners', name: 'partners', component: PartnersView, meta: { title: '客户与供应商', subtitle: '客商往来档案、信用额度与敏感字段脱敏管理' } },
        { path: 'master-aux', name: 'master-aux', component: MasterAuxView, meta: { title: '仓库 · 账户 · 组织', subtitle: '仓库、现金银行结算账户、计量单位与部门员工管理' } },
        { path: 'other-stock-ins', name: 'other-stock-ins', component: OtherStockInView, meta: { title: '其他入库单', subtitle: '极速表格录单 · 审核开关联动 · 实时移动加权成本核算' } },
        { path: 'opening-init', name: 'opening-init', component: OpeningInitView, meta: { title: '期初建账向导', subtitle: '库存 / 往来 / 资金三类期初 · Excel 预校验导入 · 单事务正式启用' } },
        { path: 'system-settings', name: 'system-settings', component: SystemSettingsView, meta: { title: '系统设置中心', subtitle: '业务选项、审核流程、单据模板、编码规则、枚举字典与安全登录' } },
        { path: 'roles-permissions', name: 'roles-permissions', component: RolesPermissionsView, meta: { title: '角色与权限管理', subtitle: '预置与自定义角色、成员席位配额、强踢下线与权限反查' } },
        { path: 'audit-recycle', name: 'audit-recycle', component: AuditRecycleView, meta: { title: '回收站与审计日志', subtitle: '草稿单据恢复/彻底清理 · Append-Only 系统操作追溯' } },
        { path: 'platform-tenants', name: 'platform-tenants', component: PlatformTenantsView, meta: { title: '平台租户运营', subtitle: 'SaaS 多租户一键开通、席位扩容与租户启停治理' } }
      ]
    }
  ]
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (!auth.initialized) {
    await auth.fetchMe()
  }
  if (to.path !== '/login' && !auth.user) {
    return '/login'
  }
  if (to.path === '/login' && auth.user) {
    return '/dashboard'
  }
  return true
})
