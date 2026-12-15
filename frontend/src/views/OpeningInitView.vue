<template>
  <div class="page-stack">
    <!-- 顶部账套建账状态条 + 操作 -->
    <section class="syt-card status-banner" :class="isEnabled ? 'enabled' : 'draft'">
      <div class="banner-left">
        <span class="status-pill">{{ statusLabel }}</span>
        <div>
          <h3>{{ isEnabled ? '本账套已完成期初建账并正式启用' : '期初建账向导（库存 · 往来 · 现金银行）' }}</h3>
          <p v-if="isEnabled">
            期初截止日：<strong class="num">{{ summary.initCutoffDate || '-' }}</strong> ·
            当前业务锁账线：<strong class="num">{{ summary.lockedUntilDate || '-' }}</strong>（三类期初与核心选项已锁定只读）
          </p>
          <p v-else>
            可逐行录入或下载 Excel 模板批量导入，核对试算汇总无误后点击「正式启用账套」，单事务生成不可变期初台账。
          </p>
        </div>
      </div>
      <div class="banner-actions">
        <el-button @click="loadAll">刷新试算</el-button>
        <el-button
          v-if="!isEnabled"
          type="primary"
          size="large"
          @click="enableDlg = true"
        >正式启用账套</el-button>
      </div>
    </section>

    <!-- 四宫格试算汇总卡 -->
    <div class="kpi-grid">
      <div class="syt-card kpi-card">
        <span class="kpi-label">期初库存成本总额 ({{ summary.inventoryCount }} 项)</span>
        <strong class="kpi-val blue num">¥ {{ fmtMoney(summary.inventoryTotalCost) }}</strong>
        <span class="kpi-sub num">总数量 {{ Number(summary.inventoryTotalQty || 0).toFixed(2) }}</span>
      </div>
      <div class="syt-card kpi-card">
        <span class="kpi-label">期初应收 / 预收</span>
        <strong class="kpi-val emerald num">¥ {{ fmtMoney(summary.arTotal) }}</strong>
        <span class="kpi-sub num">预收款 ¥ {{ fmtMoney(summary.preArTotal) }}</span>
      </div>
      <div class="syt-card kpi-card">
        <span class="kpi-label">期初应付 / 预付</span>
        <strong class="kpi-val amber num">¥ {{ fmtMoney(summary.apTotal) }}</strong>
        <span class="kpi-sub num">预付款 ¥ {{ fmtMoney(summary.preApTotal) }}</span>
      </div>
      <div class="syt-card kpi-card">
        <span class="kpi-label">现金银行期初余额 ({{ summary.cashCount }} 账户)</span>
        <strong class="kpi-val indigo num">¥ {{ fmtMoney(summary.cashTotalBalance) }}</strong>
        <span class="kpi-sub">启用后自动写入资金台账</span>
      </div>
    </div>

    <!-- 导入预校验逐行错误面板 -->
    <el-alert
      v-if="importErrors.length > 0"
      type="error"
      show-icon
      closable
      title="Excel 预校验未通过，整批已拒绝落库（请修正以下明细后重新上传）"
      @close="importErrors = []"
    >
      <div class="error-list">
        <div v-for="(err, i) in importErrors" :key="i">
          第 {{ err.rowNo }} 行【{{ err.field }}】：{{ err.message }}
        </div>
      </div>
    </el-alert>

    <!-- 三类期初录入区 -->
    <section class="syt-card main-card">
      <el-tabs v-model="activeTab">
        <!-- 1. 库存期初 -->
        <el-tab-pane label="1. 库存期初" name="INVENTORY">
          <div class="tab-toolbar">
            <div class="toolbar-left">
              <el-button size="small" @click="downloadTpl('INVENTORY')">下载 Excel 模板</el-button>
              <el-upload
                v-if="!isEnabled"
                :show-file-list="false"
                :http-request="(opt: any) => uploadExcel('INVENTORY', opt.file)"
                accept=".xlsx,.xls"
              >
                <el-button size="small" type="success" plain>导入 Excel</el-button>
              </el-upload>
            </div>
            <div v-if="!isEnabled" class="toolbar-right">
              <el-button size="small" @click="addInvRow">+ 添加行</el-button>
              <el-button size="small" type="primary" :loading="saving" @click="saveInventory">保存库存期初</el-button>
            </div>
          </div>

          <el-table :data="invRows" empty-text="暂无库存期初，点击上方添加行或导入 Excel">
            <el-table-column label="仓库" min-width="180">
              <template #default="{ row }">
                <el-select v-model="row.warehouseId" :disabled="isEnabled" style="width: 100%" placeholder="选择仓库">
                  <el-option v-for="w in warehouses" :key="w.id" :label="`${w.warehouseCode} · ${w.warehouseName}`" :value="w.id" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="商品" min-width="220">
              <template #default="{ row }">
                <el-select v-model="row.skuId" :disabled="isEnabled" filterable style="width: 100%" placeholder="选择商品">
                  <el-option v-for="s in skus" :key="s.id" :label="`${s.skuCode} · ${s.skuName}`" :value="s.id" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="期初数量" width="140">
              <template #default="{ row }"><el-input v-model="row.initQty" :disabled="isEnabled" /></template>
            </el-table-column>
            <el-table-column label="单位成本(元)" width="150">
              <template #default="{ row }"><el-input v-model="row.unitCost" :disabled="isEnabled" /></template>
            </el-table-column>
            <el-table-column label="期初成本总额" width="150" align="right">
              <template #default="{ row }">
                <strong class="num">¥ {{ (Number(row.initQty || 0) * Number(row.unitCost || 0)).toFixed(2) }}</strong>
              </template>
            </el-table-column>
            <el-table-column label="备注" min-width="140">
              <template #default="{ row }"><el-input v-model="row.remark" :disabled="isEnabled" /></template>
            </el-table-column>
            <el-table-column v-if="!isEnabled" label="操作" width="70" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" @click="invRows.splice($index, 1)">删</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 2. 往来期初 -->
        <el-tab-pane label="2. 往来期初" name="PARTNER">
          <div class="tab-toolbar">
            <div class="toolbar-left">
              <el-button size="small" @click="downloadTpl('PARTNER')">下载 Excel 模板</el-button>
              <el-upload
                v-if="!isEnabled"
                :show-file-list="false"
                :http-request="(opt: any) => uploadExcel('PARTNER', opt.file)"
                accept=".xlsx,.xls"
              >
                <el-button size="small" type="success" plain>导入 Excel</el-button>
              </el-upload>
            </div>
            <div v-if="!isEnabled" class="toolbar-right">
              <el-button size="small" @click="addPartnerRow">+ 添加行</el-button>
              <el-button size="small" type="primary" :loading="saving" @click="savePartner">保存往来期初</el-button>
            </div>
          </div>

          <el-table :data="partnerRows" empty-text="暂无往来期初，点击上方添加行或导入 Excel">
            <el-table-column label="往来单位" min-width="220">
              <template #default="{ row }">
                <el-select v-model="row.partnerId" :disabled="isEnabled" filterable style="width: 100%" placeholder="选择客户或供应商">
                  <el-option v-for="p in partners" :key="p.id" :label="`${p.partnerCode} · ${p.partnerName}`" :value="p.id" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="期初方向" width="180">
              <template #default="{ row }">
                <el-select v-model="row.direction" :disabled="isEnabled" style="width: 100%">
                  <el-option label="应收期初 (AR)" value="AR" />
                  <el-option label="预收期初 (PRE_AR)" value="PRE_AR" />
                  <el-option label="应付期初 (AP)" value="AP" />
                  <el-option label="预付期初 (PRE_AP)" value="PRE_AP" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="期初金额(元)" width="160">
              <template #default="{ row }"><el-input v-model="row.initAmount" :disabled="isEnabled" /></template>
            </el-table-column>
            <el-table-column label="备注" min-width="180">
              <template #default="{ row }"><el-input v-model="row.remark" :disabled="isEnabled" /></template>
            </el-table-column>
            <el-table-column v-if="!isEnabled" label="操作" width="70" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" @click="partnerRows.splice($index, 1)">删</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 3. 现金银行期初 -->
        <el-tab-pane label="3. 现金银行期初" name="CASH">
          <div class="tab-toolbar">
            <div class="toolbar-left">
              <el-button size="small" @click="downloadTpl('CASH')">下载 Excel 模板</el-button>
              <el-upload
                v-if="!isEnabled"
                :show-file-list="false"
                :http-request="(opt: any) => uploadExcel('CASH', opt.file)"
                accept=".xlsx,.xls"
              >
                <el-button size="small" type="success" plain>导入 Excel</el-button>
              </el-upload>
            </div>
            <div v-if="!isEnabled" class="toolbar-right">
              <el-button size="small" @click="addCashRow">+ 添加行</el-button>
              <el-button size="small" type="primary" :loading="saving" @click="saveCash">保存资金期初</el-button>
            </div>
          </div>

          <el-table :data="cashRows" empty-text="暂无现金银行期初，点击上方添加行或导入 Excel">
            <el-table-column label="结算账户" min-width="240">
              <template #default="{ row }">
                <el-select v-model="row.accountId" :disabled="isEnabled" style="width: 100%" placeholder="选择结算账户">
                  <el-option v-for="a in accounts" :key="a.id" :label="`${a.accountCode} · ${a.accountName}`" :value="a.id" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="期初余额(元)" width="180">
              <template #default="{ row }"><el-input v-model="row.initBalance" :disabled="isEnabled" /></template>
            </el-table-column>
            <el-table-column label="备注" min-width="200">
              <template #default="{ row }"><el-input v-model="row.remark" :disabled="isEnabled" /></template>
            </el-table-column>
            <el-table-column v-if="!isEnabled" label="操作" width="70" align="center">
              <template #default="{ $index }">
                <el-button link type="danger" @click="cashRows.splice($index, 1)">删</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </section>

    <!-- 正式启用弹窗 -->
    <el-dialog v-model="enableDlg" title="正式启用账套（不可逆操作）" width="480px">
      <el-alert type="warning" :closable="false" show-icon style="margin-bottom: 16px">
        正式启用后，将在单个事务内写入库存/往来/资金期初台账，并冻结所有核心核算选项且锁账至期初截止日，禁止再直接修改期初数据！
      </el-alert>
      <el-form label-width="110px">
        <el-form-item label="期初截止日期" required>
          <el-date-picker v-model="cutoffDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="试算核对">
          <div class="confirm-summary num">
            <div>库存成本：¥ {{ fmtMoney(summary.inventoryTotalCost) }}</div>
            <div>应收 / 应付：¥ {{ fmtMoney(summary.arTotal) }} / ¥ {{ fmtMoney(summary.apTotal) }}</div>
            <div>现金银行：¥ {{ fmtMoney(summary.cashTotalBalance) }}</div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="enableDlg = false">取消</el-button>
        <el-button type="primary" :loading="enabling" @click="confirmEnable">确认正式启用</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, newIdempotencyKey, type ApiResponse, type PageResult } from '../api/http'

const activeTab = ref('INVENTORY')
const saving = ref(false)
const enabling = ref(false)
const enableDlg = ref(false)
const cutoffDate = ref(new Date().toISOString().slice(0, 10))
const importErrors = ref<Array<{ rowNo: number; field: string; message: string }>>([])

const summary = ref<any>({
  initStatus: 'UNINITIALIZED',
  inventoryCount: 0,
  inventoryTotalQty: 0,
  inventoryTotalCost: 0,
  partnerCount: 0,
  arTotal: 0,
  preArTotal: 0,
  apTotal: 0,
  preApTotal: 0,
  cashCount: 0,
  cashTotalBalance: 0
})

const warehouses = ref<any[]>([])
const skus = ref<any[]>([])
const partners = ref<any[]>([])
const accounts = ref<any[]>([])

const invRows = ref<any[]>([])
const partnerRows = ref<any[]>([])
const cashRows = ref<any[]>([])

const isEnabled = computed(() => summary.value.initStatus === 'ENABLED')
const statusLabel = computed(() => {
  if (summary.value.initStatus === 'ENABLED') return '已正式启用'
  if (summary.value.initStatus === 'DRAFT_INIT') return '期初录入中'
  return '待建账'
})

function fmtMoney(v: any) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function addInvRow() {
  invRows.value.push({ warehouseId: warehouses.value[0]?.id || '', skuId: '', initQty: '10', unitCost: '50.00', remark: '' })
}

function addPartnerRow() {
  partnerRows.value.push({ partnerId: partners.value[0]?.id || '', direction: 'AR', initAmount: '1000.00', remark: '' })
}

function addCashRow() {
  cashRows.value.push({ accountId: accounts.value[0]?.id || '', initBalance: '50000.00', remark: '' })
}

async function saveInventory() {
  saving.value = true
  try {
    await http.put('/system/init/inventory', invRows.value)
    ElMessage.success('库存期初已保存')
    await loadAll()
  } finally {
    saving.value = false
  }
}

async function savePartner() {
  saving.value = true
  try {
    await http.put('/system/init/partner', partnerRows.value)
    ElMessage.success('往来期初已保存')
    await loadAll()
  } finally {
    saving.value = false
  }
}

async function saveCash() {
  saving.value = true
  try {
    await http.put('/system/init/cash', cashRows.value)
    ElMessage.success('现金银行期初已保存')
    await loadAll()
  } finally {
    saving.value = false
  }
}

function downloadTpl(type: string) {
  window.open(`/api/v1/system/init/template/${type}`, '_blank')
}

async function uploadExcel(type: string, file: File) {
  importErrors.value = []
  const fd = new FormData()
  fd.append('file', file)
  try {
    const res = await http.post<ApiResponse<{ importedCount: number }>>(`/system/init/import/${type}`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    ElMessage.success(`Excel 预校验通过，已成功导入 ${res.data.data.importedCount} 行`)
    await loadAll()
  } catch (err: any) {
    const errs = err?.response?.data?.data?.errors
    if (Array.isArray(errs) && errs.length > 0) {
      importErrors.value = errs
    }
  }
}

async function confirmEnable() {
  enabling.value = true
  try {
    await http.post(
      '/system/init/enable',
      { initCutoffDate: cutoffDate.value },
      { headers: { 'Idempotency-Key': newIdempotencyKey() } }
    )
    ElMessage.success('账套已正式启用！三类期初已原子落账并开启正式业务核算')
    enableDlg.value = false
    await loadAll()
  } finally {
    enabling.value = false
  }
}

async function loadAll() {
  const [tb, inv, pat, cash, wh, skuRes, patRes, acc] = await Promise.all([
    http.get<ApiResponse<any>>('/system/init/trial-balance'),
    http.get<ApiResponse<any[]>>('/system/init/inventory'),
    http.get<ApiResponse<any[]>>('/system/init/partner'),
    http.get<ApiResponse<any[]>>('/system/init/cash'),
    http.get<ApiResponse<any[]>>('/warehouses'),
    http.get<ApiResponse<PageResult<any>>>('/skus', { params: { page: 1, size: 200 } }),
    http.get<ApiResponse<PageResult<any>>>('/partners', { params: { page: 1, size: 200 } }),
    http.get<ApiResponse<any[]>>('/accounts')
  ])
  summary.value = tb.data.data
  invRows.value = inv.data.data
  partnerRows.value = pat.data.data
  cashRows.value = cash.data.data
  warehouses.value = wh.data.data
  skus.value = skuRes.data.data.items
  partners.value = patRes.data.data.items
  accounts.value = acc.data.data
}

onMounted(loadAll)
</script>

<style scoped>
.page-stack { display: flex; flex-direction: column; gap: 16px; }
.status-banner {
  padding: 20px 24px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}
.status-banner.draft { background: linear-gradient(135deg, #ffffff 0%, #eff6ff 100%); border: 1px solid #bfdbfe; }
.status-banner.enabled { background: linear-gradient(135deg, #ffffff 0%, #ecfdf5 100%); border: 1px solid #a7f3d0; }
.banner-left { display: flex; align-items: center; gap: 16px; }
.banner-left h3 { margin: 0; font-size: 17px; color: #0f172a; }
.banner-left p { margin: 4px 0 0; font-size: 13px; color: #475569; }
.status-pill {
  padding: 6px 14px;
  border-radius: 999px;
  font-size: 12.5px;
  font-weight: 700;
  background: #2563eb;
  color: #fff;
  flex-shrink: 0;
}
.status-banner.enabled .status-pill { background: #059669; }
.banner-actions { display: flex; gap: 10px; }

.kpi-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; }
.kpi-card { padding: 16px 18px; display: flex; flex-direction: column; gap: 6px; }
.kpi-label { font-size: 12.5px; color: #64748b; font-weight: 600; }
.kpi-val { font-size: 22px; font-weight: 800; }
.kpi-val.blue { color: #1d4ed8; }
.kpi-val.emerald { color: #059669; }
.kpi-val.amber { color: #d97706; }
.kpi-val.indigo { color: #4f46e5; }
.kpi-sub { font-size: 12px; color: #94a3b8; }

.main-card { padding: 18px 22px; }
.tab-toolbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; gap: 10px; }
.toolbar-left, .toolbar-right { display: flex; align-items: center; gap: 8px; }
.error-list { margin-top: 6px; font-size: 12.5px; line-height: 1.7; }
.confirm-summary { font-size: 13px; line-height: 1.8; color: #334155; }
@media (max-width: 1100px) { .kpi-grid { grid-template-columns: repeat(2, 1fr); } }
</style>
