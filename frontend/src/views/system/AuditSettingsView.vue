<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">
        <span>审核设置</span>
        <span class="title-sub">(从“有审流程”到“无审流程”，该单据不能存在未审核的记录)</span>
      </div>
      <el-button type="primary" :loading="saving" @click="save">保存设置</el-button>
    </div>

    <div class="hsy-tip-banner">
      <span>ℹ</span>
      <span>设置成功后，须按 "F5" 键刷新页面或重新登录才会生效。关闭任意单据审核开关前，系统会自动拦截存在“待审核”记录的单据。</span>
    </div>

    <div class="matrix-wrap">
      <el-table
        :data="orderedRows"
        border
        :span-method="spanMethod"
        style="width: 100%; max-width: 820px"
      >
        <el-table-column label="模块" width="180" align="center">
          <template #default="{ row }">
            <strong>{{ MODULE_LABELS[row.moduleCode] || row.moduleCode }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="单据" min-width="260">
          <template #default="{ row }">
            <span>{{ DOC_LABELS[row.docType] || row.docType }}</span>
            <span class="doc-code">({{ row.docType }})</span>
          </template>
        </el-table-column>
        <el-table-column label="需要审核" width="160" align="center">
          <template #default="{ row }">
            <el-checkbox v-model="row.auditEnabled" :disabled="row.isSystemLocked" />
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="hsy-footer-bar">
      <el-button @click="load">重置</el-button>
      <el-button type="primary" :loading="saving" @click="save">保存</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'AuditSettingsView' })

const MODULE_ORDER = ['CUSTOMER_CENTER', 'SALES', 'PURCHASE', 'INVENTORY', 'FINANCE', 'MASTER']

const MODULE_LABELS: Record<string, string> = {
  CUSTOMER_CENTER: '客户中心',
  SALES: '销售管理',
  PURCHASE: '采购管理',
  INVENTORY: '库存核算',
  FINANCE: '资金管理',
  MASTER: '基础信息'
}

const DOC_LABELS: Record<string, string> = {
  CC_CUSTOMER: '客户',
  CC_SUPPLIER: '供应商',
  SAL_QUOTE: '销售报价单',
  SO: '销售订单',
  SAL_DELIVERY: '销货单',
  SAL_RETURN: '销售退货单',
  PR: '采购申请单',
  PO: '采购订单',
  PUR_RECEIPT: '进货单',
  PUR_RETURN: '采购退货单',
  INV_TRANSFORM: '形态转换单',
  INV_PROD_IN: '产成品入库单',
  INV_OTHER_IN: '其他入库单',
  INV_MAT_OUT: '材料出库单',
  INV_OTHER_OUT: '其他出库单',
  INV_REQ: '要货单',
  INV_TRANSFER: '调拨单',
  INV_ASSEMBLE: '组装拆卸单',
  INV_PART_STOCKTAKE: '分量盘点单',
  INV_STOCKTAKE: '盘点单',
  INV_COST_ADJ: '成本调整单',
  FIN_BANK_TRANSFER: '银行存取款单',
  FIN_RECEIPT: '收款单',
  FIN_PAYMENT: '付款单',
  FIN_OTHER_INCOME: '其他收入单',
  FIN_EXPENSE: '费用支出单',
  FIN_AR_AP_ADJ: '应收应付调整单',
  FIN_FX_ADJ: '汇兑损益调整单',
  FIN_PRE_AR_OFFSET: '预收冲应收单',
  FIN_PRE_AP_OFFSET: '预付冲应付单',
  MST_SKU_CERT: '商品注册证',
  MST_CUST_QUAL: '客户资质管理',
  MST_SUPP_QUAL: '供应商资质管理',
  MST_CUSTOMER: '客户',
  MST_SUPPLIER: '供应商',
  MST_SKU: '商品',
  MST_BOM: '物料清单'
}

const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])

const orderedRows = computed(() => {
  return [...rows.value].sort((a, b) => {
    const ia = MODULE_ORDER.indexOf(a.moduleCode)
    const ib = MODULE_ORDER.indexOf(b.moduleCode)
    if (ia !== ib) return (ia === -1 ? 99 : ia) - (ib === -1 ? 99 : ib)
    return a.id - b.id
  })
})

function spanMethod({ rowIndex, columnIndex }: { rowIndex: number; columnIndex: number }) {
  if (columnIndex !== 0) return { rowspan: 1, colspan: 1 }
  const list = orderedRows.value
  const cur = list[rowIndex]?.moduleCode
  if (rowIndex > 0 && list[rowIndex - 1]?.moduleCode === cur) {
    return { rowspan: 0, colspan: 0 }
  }
  let count = 1
  for (let i = rowIndex + 1; i < list.length; i++) {
    if (list[i]?.moduleCode === cur) count++
    else break
  }
  return { rowspan: count, colspan: 1 }
}

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/system/audit-settings')
    rows.value = (data.data || []).map((r) => ({ ...r, auditEnabled: Boolean(r.auditEnabled) }))
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await http.put('/system/audit-settings', {
      items: rows.value.map((r) => ({ docType: r.docType, auditEnabled: r.auditEnabled }))
    })
    ElMessage.success('审核流程开关已保存生效')
    await load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.title-sub {
  font-size: 12.5px;
  font-weight: 400;
  color: #6b7280;
}
.matrix-wrap {
  flex: 1;
  padding: 16px 20px 24px;
  overflow-y: auto;
}
.doc-code {
  margin-left: 6px;
  font-size: 11.5px;
  color: #9ca3af;
}
</style>
