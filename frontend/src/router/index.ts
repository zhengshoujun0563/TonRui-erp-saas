import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/LoginView.vue'),
      meta: { public: true, title: '登录' }
    },
    {
      path: '/',
      component: () => import('../views/AppLayout.vue'),
      redirect: '/dashboard',
      children: [
        // 首页
        {
          path: 'dashboard',
          name: 'dashboard',
          component: () => import('../views/DashboardView.vue'),
          meta: { title: '首页', componentName: 'DashboardView' }
        },

        // 基础信息（16 个好生意原版独立页面）
        {
          path: 'base/employees',
          name: 'base-employees',
          component: () => import('../views/base/EmployeesView.vue'),
          meta: { title: '部门员工', componentName: 'EmployeesView' }
        },
        {
          path: 'base/customers',
          name: 'base-customers',
          component: () => import('../views/base/CustomersView.vue'),
          meta: { title: '客户', componentName: 'CustomersView' }
        },
        {
          path: 'base/suppliers',
          name: 'base-suppliers',
          component: () => import('../views/base/SuppliersView.vue'),
          meta: { title: '供应商', componentName: 'SuppliersView' }
        },
        {
          path: 'base/warehouses',
          name: 'base-warehouses',
          component: () => import('../views/base/WarehousesView.vue'),
          meta: { title: '仓库', componentName: 'WarehousesView' }
        },
        {
          path: 'base/projects',
          name: 'base-projects',
          component: () => import('../views/base/ProjectsView.vue'),
          meta: { title: '项目', componentName: 'ProjectsView' }
        },
        {
          path: 'base/regions',
          name: 'base-regions',
          component: () => import('../views/base/RegionsView.vue'),
          meta: { title: '地区', componentName: 'RegionsView' }
        },
        {
          path: 'base/skus',
          name: 'base-skus',
          component: () => import('../views/base/SkusView.vue'),
          meta: { title: '商品', componentName: 'SkusView' }
        },
        {
          path: 'base/units',
          name: 'base-units',
          component: () => import('../views/base/UnitsView.vue'),
          meta: { title: '计量单位', componentName: 'UnitsView' }
        },
        {
          path: 'base/brands',
          name: 'base-brands',
          component: () => import('../views/base/BrandsView.vue'),
          meta: { title: '品牌', componentName: 'BrandsView' }
        },
        {
          path: 'base/barcodes',
          name: 'base-barcodes',
          component: () => import('../views/base/BarcodesView.vue'),
          meta: { title: '条码管理', componentName: 'BarcodesView' }
        },
        {
          path: 'base/partner-sku-codes',
          name: 'base-partner-sku-codes',
          component: () => import('../views/base/PartnerSkuCodesView.vue'),
          meta: { title: '往来单位商品编码', componentName: 'PartnerSkuCodesView' }
        },
        {
          path: 'base/settlement-methods',
          name: 'base-settlement-methods',
          component: () => import('../views/base/SettlementMethodsView.vue'),
          meta: { title: '结算方式', componentName: 'SettlementMethodsView' }
        },
        {
          path: 'base/accounts',
          name: 'base-accounts',
          component: () => import('../views/base/AccountsView.vue'),
          meta: { title: '账号', componentName: 'AccountsView' }
        },
        {
          path: 'base/expense-types',
          name: 'base-expense-types',
          component: () => import('../views/base/ExpenseTypesView.vue'),
          meta: { title: '费用类型', componentName: 'ExpenseTypesView' }
        },
        {
          path: 'base/income-types',
          name: 'base-income-types',
          component: () => import('../views/base/IncomeTypesView.vue'),
          meta: { title: '收入类型', componentName: 'IncomeTypesView' }
        },
        {
          path: 'base/logistics',
          name: 'base-logistics',
          component: () => import('../views/base/LogisticsView.vue'),
          meta: { title: '物流快递', componentName: 'LogisticsView' }
        },

        {
          path: 'purchase/orders',
          name: 'purchase-orders',
          component: () => import('../views/purchase/PurchaseOrderView.vue'),
          meta: { title: '采购订单', componentName: 'PurchaseOrderView' }
        },
        {
          path: 'purchase/receipts',
          name: 'purchase-receipts',
          component: () => import('../views/purchase/PurchaseFlowView.vue'),
          meta: { title: '进货单', componentName: 'PurchaseReceiptView', kind: 'receipt' }
        },
        {
          path: 'purchase/returns',
          name: 'purchase-returns',
          component: () => import('../views/purchase/PurchaseFlowView.vue'),
          meta: { title: '进货退货', componentName: 'PurchaseReturnView', kind: 'return' }
        },
        {
          path: 'purchase/execution',
          name: 'purchase-execution',
          component: () => import('../views/purchase/PurchaseReportView.vue'),
          meta: { title: '采购执行表', componentName: 'PurchaseExecutionView', kind: 'execution' }
        },
        {
          path: 'purchase/receipt-summary',
          name: 'purchase-receipt-summary',
          component: () => import('../views/purchase/PurchaseReportView.vue'),
          meta: { title: '进货汇总', componentName: 'PurchaseReceiptSummaryView', kind: 'summary' }
        },
        {
          path: 'finance/payments',
          name: 'finance-payments',
          component: () => import('../views/finance/PaymentView.vue'),
          meta: { title: '付款单', componentName: 'PaymentView' }
        },
        {
          path: 'finance/supplier-statement',
          name: 'finance-supplier-statement',
          component: () => import('../views/finance/SupplierStatementView.vue'),
          meta: { title: '供应商对账单', componentName: 'SupplierStatementView' }
        },

        // 库存核算（2 个独立原版页面）
        {
          path: 'inventory/other-stock-ins',
          name: 'inventory-other-stock-ins',
          component: () => import('../views/OtherStockInView.vue'),
          meta: { title: '其他入库单', componentName: 'OtherStockInView' }
        },
        {
          path: 'inventory/stock-balances',
          name: 'inventory-stock-balances',
          component: () => import('../views/inventory/StockBalancesView.vue'),
          meta: { title: '现存量', componentName: 'StockBalancesView' }
        },

        // 系统管理 - 基本设置（6 个独立原版页面）
        {
          path: 'system/options',
          name: 'system-options',
          component: () => import('../views/system/OptionsView.vue'),
          meta: { title: '选项设置', componentName: 'OptionsView' }
        },
        {
          path: 'system/audit-settings',
          name: 'system-audit-settings',
          component: () => import('../views/system/AuditSettingsView.vue'),
          meta: { title: '审核设置', componentName: 'AuditSettingsView' }
        },
        {
          path: 'system/auth-setting',
          name: 'system-auth-setting',
          component: () => import('../views/system/AuthSettingView.vue'),
          meta: { title: '权限设置', componentName: 'AuthSettingView' }
        },
        {
          path: 'system/auth-query',
          name: 'system-auth-query',
          component: () => import('../views/system/AuthQueryView.vue'),
          meta: { title: '权限查询', componentName: 'AuthQueryView' }
        },
        {
          path: 'system/enterprise-license',
          name: 'system-enterprise-license',
          component: () => import('../views/system/EnterpriseLicenseView.vue'),
          meta: { title: '企业授权管理', componentName: 'EnterpriseLicenseView' }
        },
        {
          path: 'system/security-login',
          name: 'system-security-login',
          component: () => import('../views/system/SecurityLoginView.vue'),
          meta: { title: '安全登录设置', componentName: 'SecurityLoginView' }
        },

        // 系统管理 - 个性化设置（6 个独立原版页面）
        {
          path: 'system/voucher-config',
          name: 'system-voucher-config',
          component: () => import('../views/system/VoucherConfigView.vue'),
          meta: { title: '单据模板设置', componentName: 'VoucherConfigView' }
        },
        {
          path: 'system/print-templates',
          name: 'system-print-templates',
          component: () => import('../views/system/PrintTemplatesView.vue'),
          meta: { title: '打印模板设置', componentName: 'PrintTemplatesView' }
        },
        {
          path: 'system/doc-code-rules',
          name: 'system-doc-code-rules',
          component: () => import('../views/system/DocCodeRulesView.vue'),
          meta: { title: '单据编码设置', componentName: 'DocCodeRulesView' }
        },
        {
          path: 'system/master-code-rules',
          name: 'system-master-code-rules',
          component: () => import('../views/system/MasterCodeRulesView.vue'),
          meta: { title: '档案编码设置', componentName: 'MasterCodeRulesView' }
        },
        {
          path: 'system/custom-fields',
          name: 'system-custom-fields',
          component: () => import('../views/system/CustomFieldsView.vue'),
          meta: { title: '档案自定义项设置', componentName: 'CustomFieldsView' }
        },
        {
          path: 'system/enums',
          name: 'system-enums',
          component: () => import('../views/system/EnumsView.vue'),
          meta: { title: '枚举档案设置', componentName: 'EnumsView' }
        },

        // 系统管理 - 初始化（3 个独立原版页面）
        {
          path: 'system/init-partner',
          name: 'system-init-partner',
          component: () => import('../views/system/InitPartnerView.vue'),
          meta: { title: '往来期初', componentName: 'InitPartnerView' }
        },
        {
          path: 'system/init-inventory',
          name: 'system-init-inventory',
          component: () => import('../views/system/InitInventoryView.vue'),
          meta: { title: '库存期初', componentName: 'InitInventoryView' }
        },
        {
          path: 'system/init-cash',
          name: 'system-init-cash',
          component: () => import('../views/system/InitCashView.vue'),
          meta: { title: '现金银行期初', componentName: 'InitCashView' }
        },

        // 系统管理 - 账套管理（2 个独立原版页面）
        {
          path: 'system/audit-logs',
          name: 'system-audit-logs',
          component: () => import('../views/system/AuditLogsView.vue'),
          meta: { title: '系统操作日志', componentName: 'AuditLogsView' }
        },
        {
          path: 'system/recycle-bin',
          name: 'system-recycle-bin',
          component: () => import('../views/system/RecycleBinView.vue'),
          meta: { title: '单据回收站', componentName: 'RecycleBinView' }
        },

        // 平台管理
        {
          path: 'platform/tenants',
          name: 'platform-tenants',
          component: () => import('../views/PlatformTenantsView.vue'),
          meta: { title: '租户管理', componentName: 'PlatformTenantsView' }
        }
      ]
    }
  ]
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (!auth.initialized) {
    await auth.fetchMe()
  }
  if (to.meta.public) {
    if (auth.user && to.path === '/login') {
      return '/dashboard'
    }
    return true
  }
  if (!auth.user) {
    return '/login'
  }
  if (to.path.startsWith('/platform') && !auth.user.permCodes?.includes('platform:tenant:manage')) {
    return '/dashboard'
  }
  return true
})

export default router
