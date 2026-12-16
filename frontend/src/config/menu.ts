export interface SubMenuItem {
  title: string
  path?: string
  componentName?: string
  badge?: string
  disabled?: boolean
  perm?: string
}

export interface MenuColumn {
  groupTitle: string
  items: SubMenuItem[]
}

export interface PrimaryMenuModule {
  key: string
  title: string
  icon: string
  directPath?: string
  columns: MenuColumn[]
}

/**
 * 标准进销存 SaaS 一级导航与多列分栏菜单配置。
 */
export const PRIMARY_MENUS: PrimaryMenuModule[] = [
  {
    key: 'home',
    title: '首页',
    icon: 'HomeFilled',
    directPath: '/dashboard',
    columns: []
  },
  {
    key: 'purchase',
    title: '采购管理',
    icon: 'ShoppingCart',
    columns: [
      {
        groupTitle: '采购业务',
        items: [
          { title: '采购申请单', disabled: true, badge: '后续' },
          { title: '采购订单', path: '/purchase/orders', componentName: 'PurchaseOrderView', perm: 'pur:order:view' },
          { title: '进货单', path: '/purchase/receipts', componentName: 'PurchaseReceiptView', perm: 'pur:receipt:view' },
          { title: '进货退货', path: '/purchase/returns', componentName: 'PurchaseReturnView', perm: 'pur:return:view' },
          { title: '采购费用分摊单', disabled: true, badge: '后续' }
        ]
      },
      {
        groupTitle: '采购报表',
        items: [
          { title: '采购执行表', path: '/purchase/execution', componentName: 'PurchaseExecutionView', perm: 'pur:report:view' },
          { title: '进货汇总', path: '/purchase/receipt-summary', componentName: 'PurchaseReceiptSummaryView', perm: 'pur:report:view' }
        ]
      }
    ]
  },
  {
    key: 'sales',
    title: '销售管理',
    icon: 'Sell',
    columns: [
      {
        groupTitle: '销售业务',
        items: [
          { title: '销售报价单', disabled: true, badge: 'S2' },
          { title: '销售订单', disabled: true, badge: 'S2' },
          { title: '销货单', disabled: true, badge: 'S2' },
          { title: '销售退货单', disabled: true, badge: 'S2' }
        ]
      },
      {
        groupTitle: '销售报表',
        items: [
          { title: '销货单统计表', disabled: true, badge: 'S2' },
          { title: '销售毛利分析表', disabled: true, badge: 'S2' }
        ]
      }
    ]
  },
  {
    key: 'inventory',
    title: '库存核算',
    icon: 'Box',
    columns: [
      {
        groupTitle: '库存管理',
        items: [
          { title: '其他入库单', path: '/inventory/other-stock-ins', componentName: 'OtherStockInView' },
          { title: '其他出库单', disabled: true, badge: 'S3' },
          { title: '调拨单', disabled: true, badge: 'S3' },
          { title: '盘点单', disabled: true, badge: 'S3' },
          { title: '成本调整单', disabled: true, badge: 'S3' }
        ]
      },
      {
        groupTitle: '库存账表',
        items: [
          { title: '现存量', path: '/inventory/stock-balances', componentName: 'StockBalancesView' },
          { title: '库存台账', disabled: true, badge: 'S3' },
          { title: '收发存汇总表', disabled: true, badge: 'S3' }
        ]
      }
    ]
  },
  {
    key: 'finance',
    title: '资金管理',
    icon: 'Wallet',
    columns: [
      {
        groupTitle: '往来结算',
        items: [
          { title: '收款单', disabled: true, badge: '后续' },
          { title: '付款单', path: '/finance/payments', componentName: 'PaymentView', perm: 'fin:payment:view' },
          { title: '核销单', disabled: true, badge: '后续' }
        ]
      },
      {
        groupTitle: '资金账表',
        items: [
          { title: '客户账本', disabled: true, badge: '后续' },
          { title: '供应商对账单', path: '/finance/supplier-statement', componentName: 'SupplierStatementView', perm: 'pur:report:view' },
          { title: '资金流水账', disabled: true, badge: '后续' }
        ]
      }
    ]
  },
  {
    key: 'customerCenter',
    title: '客户中心',
    icon: 'UserFilled',
    columns: [
      {
        groupTitle: '价格与对账',
        items: [
          { title: '客户价格本', disabled: true, badge: 'S3' },
          { title: '客户对账单', disabled: true, badge: 'S3' }
        ]
      }
    ]
  },
  {
    key: 'bi',
    title: '经营管理',
    icon: 'DataAnalysis',
    columns: [
      {
        groupTitle: '老板看板',
        items: [
          { title: '经营概况', disabled: true, badge: 'S4' },
          { title: '利润中心分析', disabled: true, badge: 'S4' }
        ]
      }
    ]
  },
  {
    key: 'base',
    title: '基础信息',
    icon: 'Files',
    columns: [
      {
        groupTitle: '基本信息',
        items: [
          { title: '部门员工', path: '/base/employees', componentName: 'EmployeesView' },
          { title: '客户', path: '/base/customers', componentName: 'CustomersView' },
          { title: '供应商', path: '/base/suppliers', componentName: 'SuppliersView' },
          { title: '仓库', path: '/base/warehouses', componentName: 'WarehousesView' },
          { title: '项目', path: '/base/projects', componentName: 'ProjectsView' },
          { title: '地区', path: '/base/regions', componentName: 'RegionsView' }
        ]
      },
      {
        groupTitle: '商品管理',
        items: [
          { title: '商品', path: '/base/skus', componentName: 'SkusView' },
          { title: '计量单位', path: '/base/units', componentName: 'UnitsView' },
          { title: '品牌', path: '/base/brands', componentName: 'BrandsView' },
          { title: '条码管理', path: '/base/barcodes', componentName: 'BarcodesView' },
          { title: '往来单位商品编码', path: '/base/partner-sku-codes', componentName: 'PartnerSkuCodesView' }
        ]
      },
      {
        groupTitle: '收付信息',
        items: [
          { title: '结算方式', path: '/base/settlement-methods', componentName: 'SettlementMethodsView' },
          { title: '账号', path: '/base/accounts', componentName: 'AccountsView' },
          { title: '费用类型', path: '/base/expense-types', componentName: 'ExpenseTypesView' },
          { title: '收入类型', path: '/base/income-types', componentName: 'IncomeTypesView' }
        ]
      },
      {
        groupTitle: '物流配送',
        items: [
          { title: '物流快递', path: '/base/logistics', componentName: 'LogisticsView' }
        ]
      }
    ]
  },
  {
    key: 'system',
    title: '系统管理',
    icon: 'Setting',
    columns: [
      {
        groupTitle: '基本设置',
        items: [
          { title: '选项设置', path: '/system/options', componentName: 'OptionsView' },
          { title: '审核设置', path: '/system/audit-settings', componentName: 'AuditSettingsView' },
          { title: '权限设置', path: '/system/auth-setting', componentName: 'AuthSettingView' },
          { title: '权限查询', path: '/system/auth-query', componentName: 'AuthQueryView' },
          { title: '企业授权管理', path: '/system/enterprise-license', componentName: 'EnterpriseLicenseView' },
          { title: '安全登录设置', path: '/system/security-login', componentName: 'SecurityLoginView' }
        ]
      },
      {
        groupTitle: '个性化设置',
        items: [
          { title: '单据模板设置', path: '/system/voucher-config', componentName: 'VoucherConfigView' },
          { title: '打印模板设置', path: '/system/print-templates', componentName: 'PrintTemplatesView' },
          { title: '单据编码设置', path: '/system/doc-code-rules', componentName: 'DocCodeRulesView' },
          { title: '档案编码设置', path: '/system/master-code-rules', componentName: 'MasterCodeRulesView' },
          { title: '档案自定义项设置', path: '/system/custom-fields', componentName: 'CustomFieldsView' },
          { title: '枚举档案设置', path: '/system/enums', componentName: 'EnumsView' }
        ]
      },
      {
        groupTitle: '期末处理',
        items: [
          { title: '日结锁账', disabled: true, badge: 'S4' },
          { title: '月结锁账', disabled: true, badge: 'S4' }
        ]
      },
      {
        groupTitle: '初始化',
        items: [
          { title: '往来期初', path: '/system/init-partner', componentName: 'InitPartnerView' },
          { title: '库存期初', path: '/system/init-inventory', componentName: 'InitInventoryView' },
          { title: '现金银行期初', path: '/system/init-cash', componentName: 'InitCashView' }
        ]
      },
      {
        groupTitle: '账套管理',
        items: [
          { title: '系统操作日志', path: '/system/audit-logs', componentName: 'AuditLogsView' },
          { title: '单据回收站', path: '/system/recycle-bin', componentName: 'RecycleBinView' }
        ]
      }
    ]
  },
  {
    key: 'platform',
    title: '平台管理',
    icon: 'OfficeBuilding',
    columns: [
      {
        groupTitle: 'SaaS 平台运营',
        items: [
          { title: '租户管理', path: '/platform/tenants', componentName: 'PlatformTenantsView', perm: 'platform:tenant:manage' }
        ]
      }
    ]
  }
]

/** 平铺全部已上线可搜索菜单项 */
export function getSearchableMenus(): Array<{ moduleTitle: string; groupTitle: string; title: string; path: string }> {
  const list: Array<{ moduleTitle: string; groupTitle: string; title: string; path: string }> = [
    { moduleTitle: '首页', groupTitle: '工作台', title: '首页', path: '/dashboard' }
  ]
  for (const mod of PRIMARY_MENUS) {
    for (const col of mod.columns) {
      for (const item of col.items) {
        if (item.path && !item.disabled) {
          list.push({
            moduleTitle: mod.title,
            groupTitle: col.groupTitle,
            title: item.title,
            path: item.path
          })
        }
      }
    }
  }
  return list
}

/** 根据路由路径定位所属一级模块 key */
export function findModuleKeyByPath(path: string): string {
  if (path === '/dashboard') return 'home'
  for (const mod of PRIMARY_MENUS) {
    for (const col of mod.columns) {
      if (col.items.some((i) => i.path === path)) {
        return mod.key
      }
    }
  }
  return 'home'
}
