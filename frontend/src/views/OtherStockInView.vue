<template>
  <div class="stock-in-page">
    <!-- 顶部 3 步业务流引导 -->
    <div class="step-strip">
      <div class="step-node active">
        <span class="step-num">1</span>
        <div>
          <strong>极速录单草稿</strong>
          <span>选择入库仓库、商品与成本单价</span>
        </div>
      </div>
      <div class="step-arrow">→</div>
      <div class="step-node">
        <span class="step-num">2</span>
        <div>
          <strong>原子过账重算成本</strong>
          <span>携带幂等键防重 · 自动重算移动加权单价</span>
        </div>
      </div>
      <div class="step-arrow">→</div>
      <div class="step-node">
        <span class="step-num">3</span>
        <div>
          <strong>结存即时同步</strong>
          <span>已过账单禁删 · 支持受控反审核回冲</span>
        </div>
      </div>
    </div>

    <!-- 录单主卡 -->
    <section class="syt-card editor-card">
      <div class="card-head">
        <div>
          <h3>新建其他入库单</h3>
          <p>支持获赠入库、盘盈补录等非采购入库场景，表尾自动汇总数量与成本总额</p>
        </div>
        <div class="head-actions">
          <el-button @click="addLine">+ 添加商品行</el-button>
          <el-button :loading="submitting" @click="saveDraft(false)">仅存草稿</el-button>
          <el-button type="primary" :loading="submitting" @click="saveDraft(true)">保存并立即过账</el-button>
        </div>
      </div>

      <div class="doc-header-grid">
        <div class="field-box">
          <label>业务日期</label>
          <el-date-picker v-model="header.bizDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </div>
        <div class="field-box">
          <label>入库仓库</label>
          <el-select v-model="header.warehouseId" placeholder="请选择入库仓库" style="width: 100%">
            <el-option v-for="w in warehouses" :key="w.id" :label="`${w.warehouseCode} · ${w.warehouseName}`" :value="w.id" />
          </el-select>
        </div>
        <div class="field-box">
          <label>入库原因</label>
          <el-select v-model="header.reasonEnumCode" style="width: 100%">
            <el-option label="获赠入库" value="GIFT_IN" />
            <el-option label="盘盈补录" value="GAIN_IN" />
            <el-option label="其他调整入库" value="OTHER_IN" />
          </el-select>
        </div>
        <div class="field-box">
          <label>单据备注</label>
          <el-input v-model="header.remark" placeholder="选填，如供应商搭赠样品" />
        </div>
      </div>

      <vxe-table
        border
        show-footer
        :footer-data="footerData"
        :data="lines"
        class="doc-grid"
      >
        <vxe-column type="seq" title="#" width="56" align="center" />
        <vxe-column field="skuId" title="商品名称 / 编码" min-width="260">
          <template #default="{ row }">
            <el-select
              v-model="row.skuId"
              filterable
              placeholder="输入或选择商品"
              style="width: 100%"
              @change="onSkuSelect(row)"
            >
              <el-option
                v-for="s in skus"
                :key="s.id"
                :label="`${s.skuCode} · ${s.skuName}`"
                :value="s.id"
              />
            </el-select>
          </template>
        </vxe-column>
        <vxe-column field="qty" title="入库数量" width="150" align="right">
          <template #default="{ row }">
            <el-input v-model="row.qty" class="num-input" />
          </template>
        </vxe-column>
        <vxe-column field="unitCost" title="单位成本 (元)" width="160" align="right">
          <template #default="{ row }">
            <el-input v-model="row.unitCost" class="num-input" />
          </template>
        </vxe-column>
        <vxe-column field="amount" title="行金额 (元)" width="150" align="right">
          <template #default="{ row }">
            <span class="line-amount num">¥ {{ calcLineAmount(row) }}</span>
          </template>
        </vxe-column>
        <vxe-column title="操作" width="84" align="center">
          <template #default="{ rowIndex }">
            <el-button link type="danger" :disabled="lines.length <= 1" @click="lines.splice(rowIndex, 1)">删除</el-button>
          </template>
        </vxe-column>
      </vxe-table>
    </section>

    <!-- 下方双栏：历史单据 & 实时库存结存 -->
    <div class="bottom-grid">
      <section class="syt-card list-card">
        <div class="card-head compact">
          <div>
            <h3>其他入库单历史</h3>
            <p>支持草稿过账、已过账单反审核与草稿移入回收站</p>
          </div>
          <el-button size="small" @click="loadAll">刷新</el-button>
        </div>

        <el-table :data="docs" v-loading="loading" empty-text="还没有入库单，在上方录一张试试">
          <el-table-column label="单据编号 / 日期" min-width="200">
            <template #default="{ row }">
              <div class="doc-no num">{{ row.docNo }}</div>
              <div class="doc-date">{{ row.bizDate }} · {{ warehouseName(row.warehouseId) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="数量 / 金额" width="140" align="right">
            <template #default="{ row }">
              <div class="amt-bold num">¥ {{ Number(row.totalAmount).toFixed(2) }}</div>
              <div class="qty-sub num">{{ Number(row.totalQty).toFixed(2) }} 件</div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="96" align="center">
            <template #default="{ row }">
              <span
                class="doc-status"
                :class="row.status === 'POSTED' ? 'posted' : row.status === 'PENDING_AUDIT' ? 'pending' : 'draft'"
              >
                {{ row.status === 'POSTED' ? '已过账' : row.status === 'PENDING_AUDIT' ? '待审核' : '草稿' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="185" align="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="submitDoc(row.id)">提交</el-button>
              <el-button v-if="row.status === 'PENDING_AUDIT'" link type="success" @click="postDoc(row.id)">审通过账</el-button>
              <el-button v-if="row.status === 'POSTED'" link type="warning" @click="unpostDoc(row.id)">反审核</el-button>
              <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="deleteDraft(row.id)">回收站</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>

      <section class="syt-card list-card">
        <div class="card-head compact">
          <div>
            <h3>实时库存结存</h3>
            <p>按仓库 × 商品实时计算移动加权平均成本</p>
          </div>
          <span class="cost-total-pill num">总额 ¥ {{ totalStockCost }}</span>
        </div>

        <el-table :data="balances" v-loading="loading" empty-text="过账第一张入库单后，这里将即时显示现存量与移动加权成本">
          <el-table-column label="仓库 / 商品" min-width="200">
            <template #default="{ row }">
              <div class="bal-sku">{{ skuName(row.skuId) }}</div>
              <div class="bal-wh">
                <span class="wh-tag">{{ warehouseName(row.warehouseId) }}</span>
                <span class="num">{{ skuCode(row.skuId) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="现存量" width="100" align="right">
            <template #default="{ row }">
              <strong class="num">{{ Number(row.onHandQty).toFixed(2) }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="加权单价" width="115" align="right">
            <template #default="{ row }">
              <span class="num">¥ {{ Number(row.avgUnitCost).toFixed(4) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="库存总成本" width="120" align="right">
            <template #default="{ row }">
              <strong class="cost-strong num">¥ {{ Number(row.totalCost).toFixed(2) }}</strong>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, newIdempotencyKey, type ApiResponse, type PageResult } from '../api/http'

interface Warehouse { id: string; warehouseCode: string; warehouseName: string }
interface SkuOption { id: string; skuCode: string; skuName: string; baseUnitId: string; refPurchasePrice: string | null }
interface DraftLine { skuId: string; unitId: string; qty: string; unitCost: string }
interface DocHeader { id: string; docNo: string; bizDate: string; warehouseId: string; totalQty: string; totalAmount: string; status: string }
interface StockBalance { warehouseId: string; skuId: string; onHandQty: string; avgUnitCost: string; totalCost: string }

const warehouses = ref<Warehouse[]>([])
const skus = ref<SkuOption[]>([])
const docs = ref<DocHeader[]>([])
const balances = ref<StockBalance[]>([])
const loading = ref(false)
const submitting = ref(false)

const header = reactive({
  bizDate: new Date().toISOString().slice(0, 10),
  warehouseId: '',
  reasonEnumCode: 'GIFT_IN',
  remark: ''
})

const lines = ref<DraftLine[]>([{ skuId: '', unitId: '', qty: '10', unitCost: '50.00' }])

function warehouseName(id: string) {
  return warehouses.value.find((w) => w.id === id)?.warehouseName || `仓库#${id}`
}

function skuName(id: string) {
  return skus.value.find((s) => s.id === id)?.skuName || `商品#${id}`
}

function skuCode(id: string) {
  return skus.value.find((s) => s.id === id)?.skuCode || ''
}

function calcLineAmount(row: DraftLine): string {
  const q = Number(row.qty || 0)
  const p = Number(row.unitCost || 0)
  return (q * p).toFixed(2)
}

const footerData = computed(() => {
  const totalQty = lines.value.reduce((acc, r) => acc + Number(r.qty || 0), 0).toFixed(2)
  const totalAmt = lines.value.reduce((acc, r) => acc + Number(calcLineAmount(r)), 0).toFixed(2)
  return [{ skuId: '本单合计', qty: totalQty, amount: `¥ ${totalAmt}` }]
})

const totalStockCost = computed(() =>
  balances.value.reduce((acc, b) => acc + Number(b.totalCost || 0), 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
)

function addLine() {
  lines.value.push({ skuId: '', unitId: '', qty: '1', unitCost: '0.00' })
}

function onSkuSelect(row: DraftLine) {
  const matched = skus.value.find((s) => s.id === row.skuId)
  if (matched) {
    row.unitId = matched.baseUnitId
    if (matched.refPurchasePrice) {
      row.unitCost = Number(matched.refPurchasePrice).toFixed(2)
    }
  }
}

async function saveDraft(postImmediately: boolean) {
  if (!header.warehouseId) {
    ElMessage.warning('请先选择入库仓库')
    return
  }
  const validLines = lines.value.filter((l) => l.skuId && Number(l.qty) > 0)
  if (validLines.length === 0) {
    ElMessage.warning('请至少选择 1 个商品且数量大于 0')
    return
  }
  submitting.value = true
  try {
    const res = await http.post<ApiResponse<{ header: { id: string } }>>('/other-stock-ins', {
      bizDate: header.bizDate,
      warehouseId: header.warehouseId,
      reasonEnumCode: header.reasonEnumCode,
      remark: header.remark || undefined,
      lines: validLines
    })
    const newId = res.data.data?.header?.id
    if (postImmediately && newId) {
      await http.post(`/other-stock-ins/${newId}/post`, null, {
        headers: { 'Idempotency-Key': newIdempotencyKey() }
      })
      ElMessage.success('入库单已保存并过账生效，库存结存已更新！')
    } else {
      ElMessage.success('草稿单保存成功')
    }
    header.remark = ''
    lines.value = [{ skuId: '', unitId: '', qty: '10', unitCost: '50.00' }]
    await loadAll()
  } finally {
    submitting.value = false
  }
}

async function submitDoc(id: string) {
  const res = await http.post<ApiResponse<{ header: { status: string } }>>(`/other-stock-ins/${id}/submit`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  const st = res.data.data?.header?.status
  ElMessage.success(st === 'PENDING_AUDIT' ? '已提交进入待审核状态' : '单据已自动过账生效')
  await loadAll()
}

async function postDoc(id: string) {
  await http.post(`/other-stock-ins/${id}/post`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  ElMessage.success('过账生效成功，移动加权成本已重算')
  await loadAll()
}

async function unpostDoc(id: string) {
  await http.post(`/other-stock-ins/${id}/unpost`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  ElMessage.success('反审核成功，库存已回冲')
  await loadAll()
}

async function deleteDraft(id: string) {
  await http.delete(`/other-stock-ins/${id}`)
  ElMessage.success('草稿已移入单据回收站')
  await loadAll()
}

async function loadAll() {
  loading.value = true
  try {
    const [wRes, sRes, dRes, bRes] = await Promise.all([
      http.get<ApiResponse<Warehouse[]>>('/warehouses'),
      http.get<ApiResponse<PageResult<SkuOption>>>('/skus', { params: { page: 1, size: 100 } }),
      http.get<ApiResponse<PageResult<DocHeader>>>('/other-stock-ins', { params: { page: 1, size: 50 } }),
      http.get<ApiResponse<StockBalance[]>>('/stock-balances')
    ])
    warehouses.value = wRes.data.data
    if (!header.warehouseId && warehouses.value.length > 0) {
      header.warehouseId = warehouses.value[0].id
    }
    skus.value = sRes.data.data.items
    docs.value = dRes.data.data.items
    balances.value = bRes.data.data
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.stock-in-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.step-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 20px;
  border-radius: 16px;
  background: linear-gradient(135deg, #ffffff 0%, #f5f9ff 100%);
  border: 1px solid rgba(37, 99, 235, 0.1);
  box-shadow: var(--syt-shadow-sm);
}

.step-node {
  display: flex;
  align-items: center;
  gap: 11px;
  flex: 1;
}

.step-num {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #e2e8f0;
  color: #475569;
  font-size: 13px;
  font-weight: 800;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.step-node.active .step-num {
  background: linear-gradient(135deg, #2563eb, #0ea5e9);
  color: #ffffff;
  box-shadow: 0 4px 10px rgba(37, 99, 235, 0.28);
}

.step-node strong {
  display: block;
  font-size: 13.5px;
  color: #0f172a;
}

.step-node span {
  display: block;
  font-size: 11.5px;
  color: #64748b;
  margin-top: 2px;
}

.step-arrow {
  color: #cbd5e1;
  font-weight: 700;
}

.editor-card,
.list-card {
  padding: 20px 22px;
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 18px;
}

.card-head.compact {
  margin-bottom: 14px;
}

.card-head h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}

.card-head p {
  margin: 4px 0 0;
  font-size: 12.5px;
  color: #94a3b8;
}

.head-actions {
  display: flex;
  gap: 10px;
}

.doc-header-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
  padding: 14px 16px;
  border-radius: 12px;
  background: #f8fafc;
  border: 1px solid #eef2f7;
}

.field-box label {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin-bottom: 6px;
}

.num-input :deep(.el-input__inner) {
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.line-amount {
  font-weight: 700;
  color: #1d4ed8;
}

.bottom-grid {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  gap: 18px;
  align-items: start;
}

.doc-no {
  font-weight: 700;
  color: #0f172a;
  font-size: 13px;
}

.doc-date {
  font-size: 12px;
  color: #94a3b8;
  margin-top: 2px;
}

.amt-bold {
  font-weight: 700;
  color: #0f172a;
}

.qty-sub {
  font-size: 12px;
  color: #94a3b8;
}

.doc-status {
  display: inline-block;
  padding: 2px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}

.doc-status.posted {
  background: #ecfdf5;
  color: #047857;
}

.doc-status.draft {
  background: #fffbeb;
  color: #b45309;
}

.doc-status.pending {
  background: #eff6ff;
  color: #1d4ed8;
}

.cost-total-pill {
  padding: 5px 12px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 12.5px;
  font-weight: 700;
}

.bal-sku {
  font-weight: 700;
  color: #0f172a;
  font-size: 13.5px;
}

.bal-wh {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 3px;
  font-size: 11.5px;
  color: #94a3b8;
}

.wh-tag {
  padding: 1px 6px;
  border-radius: 5px;
  background: #eff6ff;
  color: #2563eb;
  font-weight: 600;
}

.cost-strong {
  color: #059669;
}

@media (max-width: 1180px) {
  .doc-header-grid { grid-template-columns: repeat(2, 1fr); }
  .bottom-grid { grid-template-columns: 1fr; }
  .step-strip { flex-direction: column; align-items: flex-start; }
  .step-arrow { display: none; }
}
</style>
