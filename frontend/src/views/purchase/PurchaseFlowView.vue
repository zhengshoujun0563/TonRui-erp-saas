<template>
  <div class="syt-card purchase-flow" v-loading="loading">
    <div class="card-head">
      <div>
        <h3>{{ title }}</h3>
        <p>{{ hint }}</p>
      </div>
      <div class="head-actions">
        <el-button size="small" @click="loadList">刷新</el-button>
        <el-button size="small" type="primary" @click="openCreate">新建</el-button>
      </div>
    </div>

    <el-table :data="rows" border size="small" @row-click="openRow">
      <el-table-column prop="docNo" label="单号" width="180" />
      <el-table-column prop="bizDate" label="日期" width="120" />
      <el-table-column label="状态" width="120">
        <template #default="{ row }">{{ statusText(row.status) }}</template>
      </el-table-column>
      <el-table-column prop="totalQty" label="数量" width="120" />
      <el-table-column prop="totalAmount" label="金额" width="140" />
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <el-button link type="primary" @click.stop="openRow(row)">打开</el-button>
          <el-button v-if="row.status === 'DRAFT' || row.status === 'PENDING_AUDIT'" link type="primary" @click.stop="submit(row)">审核过账</el-button>
          <el-button v-if="row.status === 'POSTED' || row.status === 'CLOSED'" link @click.stop="unpost(row)">反审核</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="editorOpen" :title="title" width="920px" destroy-on-close>
      <el-form label-width="88px" inline>
        <el-form-item label="单据编码">
          <el-input v-model="form.docNo" style="width: 180px" :disabled="!!editingId || form.codingMode !== 'MANUAL'" :placeholder="form.codingMode === 'MANUAL' ? '请输入单据编码' : ''" />
        </el-form-item>
        <el-form-item label="日期">
          <el-date-picker v-model="form.bizDate" type="date" value-format="YYYY-MM-DD" />
        </el-form-item>
        <el-form-item label="供应商">
          <el-select v-model="form.partnerId" filterable style="width: 220px" @change="onPartner">
            <el-option v-for="p in partners" :key="p.id" :label="`${p.partnerCode} ${p.partnerName}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="仓库">
          <el-select v-model="form.warehouseId" filterable style="width: 180px">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="kind !== 'order'" label="票据">
          <el-select v-model="form.invoiceType" style="width: 140px">
            <el-option label="不开票" value="NONE" />
            <el-option label="增值税普通发票" value="VAT_NORMAL" />
            <el-option label="增值税专用发票" value="VAT_SPECIAL" />
            <el-option label="其他票据" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="kind === 'receipt'" label="来源订单">
          <el-select v-model="form.sourceOrderId" clearable filterable style="width: 220px" @change="fillFromOrder">
            <el-option v-for="o in openOrders" :key="o.orderId" :label="o.orderNo" :value="o.orderId" />
          </el-select>
        </el-form-item>
      </el-form>

      <vxe-table
        border
        size="small"
        :data="form.lines"
        :edit-config="{ trigger: 'click', mode: 'cell' }"
        :keyboard-config="{ isArrow: true, isEnter: true, isTab: true, isEdit: true }"
        :mouse-config="{ selected: true }"
      >
        <vxe-column type="seq" width="48" title="#" />
        <vxe-column field="skuId" title="商品" min-width="220" :edit-render="{}">
          <template #default="{ row }">{{ skuLabel(row.skuId) }}</template>
          <template #edit="{ row }">
            <el-select v-model="row.skuId" filterable size="small" style="width: 100%" @change="onSku(row)">
              <el-option v-for="s in skus" :key="s.id" :label="`${s.skuCode} ${s.skuName}`" :value="s.id" />
            </el-select>
          </template>
        </vxe-column>
        <vxe-column field="qty" title="数量" width="120" :edit-render="{}">
          <template #edit="{ row }"><el-input v-model="row.qty" size="small" /></template>
        </vxe-column>
        <vxe-column field="price" title="单价" width="120" :edit-render="{}">
          <template #edit="{ row }"><el-input v-model="row.price" size="small" /></template>
        </vxe-column>
        <vxe-column title="金额" width="120">
          <template #default="{ row }">{{ lineAmount(row) }}</template>
        </vxe-column>
        <vxe-column title="" width="70">
          <template #default="{ rowIndex }">
            <el-button link type="danger" @click="form.lines.splice(rowIndex, 1)">删除</el-button>
          </template>
        </vxe-column>
      </vxe-table>
      <div class="line-actions">
        <el-button size="small" @click="addLine">添加一行</el-button>
      </div>
      <template #footer>
        <el-button @click="editorOpen = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存草稿</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { reserveDocumentNo } from '../../api/docNo'
import { http, newIdempotencyKey, type ApiResponse, type PageResult } from '../../api/http'

const route = useRoute()
const kind = computed(() => (route.meta.kind as string) || 'order')
const title = computed(() => (kind.value === 'receipt' ? '进货单' : kind.value === 'return' ? '进货退货' : '采购订单'))
const hint = computed(() =>
  kind.value === 'receipt'
    ? '分批进货。未开启超量时，累计数量不能超过采购订单。审核过账带幂等键。'
    : kind.value === 'return'
      ? '按原进货单退货，库存按退货成本核减，应付先冲未核销余额。'
      : '订单过账只增加采购在途，不产生库存和应付。'
)
const base = computed(() => (kind.value === 'receipt' ? '/purchase-receipts' : kind.value === 'return' ? '/purchase-returns' : '/purchase-orders'))

const loading = ref(false)
const saving = ref(false)
const editorOpen = ref(false)
const rows = ref<any[]>([])
const partners = ref<any[]>([])
const warehouses = ref<any[]>([])
const skus = ref<any[]>([])
const openOrders = ref<any[]>([])
const editingId = ref<number | null>(null)
const form = reactive<any>({ docNo: '', codingMode: 'AUTO', bizDate: '', partnerId: null, warehouseId: null, invoiceType: 'NONE', sourceOrderId: null, version: 0, lines: [] })

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
function blankLine() {
  return { skuId: null, unitId: null, qty: '', price: '', sourceLineId: null, taxRate: 0 }
}
function addLine() {
  form.lines.push(blankLine())
}
function skuLabel(id: number) {
  const s = skus.value.find((x) => x.id === id)
  return s ? `${s.skuCode} ${s.skuName}` : ''
}
function onSku(row: any) {
  const s = skus.value.find((x) => x.id === row.skuId)
  if (!s) return
  row.unitId = s.baseUnitId
  if (!row.price && s.refPurchasePrice != null) row.price = s.refPurchasePrice
  if (s.taxRate != null) row.taxRate = s.taxRate
}
function lineAmount(row: any) {
  const q = Number(row.qty)
  const p = Number(row.price)
  if (!q || !p) return ''
  return (q * p).toFixed(2)
}
function statusText(status: string) {
  return ({ DRAFT: '草稿', PENDING_AUDIT: '待审核', POSTED: '已过账', CLOSED: '已完成' } as Record<string, string>)[status] || status
}

async function loadMasters() {
  const [p, w, s] = await Promise.all([
    http.get<ApiResponse<PageResult<any>>>('/partners', { params: { role: 'SUPPLIER', page: 1, size: 200, status: 'ENABLED' } }),
    http.get<ApiResponse<any[]>>('/warehouses'),
    http.get<ApiResponse<PageResult<any>>>('/skus', { params: { page: 1, size: 300, status: 'ENABLED' } })
  ])
  partners.value = p.data.data.items || []
  warehouses.value = w.data.data || []
  skus.value = s.data.data.items || []
}

async function loadList() {
  loading.value = true
  try {
    const resp = await http.get<ApiResponse<PageResult<any>>>(base.value, { params: { page: 1, size: 50 } })
    rows.value = resp.data.data.items || []
  } finally {
    loading.value = false
  }
}

const docCodeType = computed(() => (kind.value === 'receipt' ? 'PUR_RECEIPT' : kind.value === 'return' ? 'PUR_RETURN' : 'PO'))

async function fillNewDocNo() {
  const reserved = await reserveDocumentNo(docCodeType.value, form.bizDate)
  form.codingMode = reserved.codingMode || 'AUTO'
  form.docNo = reserved.docNo || ''
}

function openCreate() {
  editingId.value = null
  form.docNo = ''
  form.codingMode = 'AUTO'
  form.bizDate = today()
  form.partnerId = partners.value[0]?.id || null
  form.warehouseId = warehouses.value[0]?.id || null
  form.invoiceType = 'NONE'
  form.sourceOrderId = null
  form.version = 0
  form.lines = [blankLine()]
  editorOpen.value = true
  onPartner()
  fillNewDocNo()
}

async function openRow(row: any) {
  const resp = await http.get<ApiResponse<any>>(`${base.value}/${row.id}`)
  const detail = resp.data.data
  editingId.value = detail.header.id
  form.docNo = detail.header.docNo || ''
  form.codingMode = 'AUTO'
  form.bizDate = detail.header.bizDate
  form.partnerId = detail.header.partnerId
  form.warehouseId = detail.header.warehouseId
  form.invoiceType = detail.header.invoiceType || 'NONE'
  form.sourceOrderId = detail.header.sourceOrderId || detail.header.sourceReceiptId || null
  form.version = detail.header.version
  form.lines = (detail.lines || []).map((l: any) => ({
    skuId: l.skuId, unitId: l.unitId, qty: l.qty, price: l.price, sourceLineId: l.sourceLineId, taxRate: l.taxRate
  }))
  editorOpen.value = true
}

async function onPartner() {
  if (kind.value !== 'receipt' || !form.partnerId) {
    openOrders.value = []
    return
  }
  const resp = await http.get<ApiResponse<any[]>>('/purchase-orders/open-lines', { params: { partnerId: form.partnerId } })
  const lines = resp.data.data || []
  const map = new Map<number, any>()
  lines.forEach((l) => map.set(l.orderId, l))
  openOrders.value = [...map.values()]
}

async function fillFromOrder() {
  if (!form.sourceOrderId) return
  const resp = await http.get<ApiResponse<any[]>>('/purchase-orders/open-lines', { params: { partnerId: form.partnerId } })
  const lines = (resp.data.data || []).filter((l) => l.orderId === form.sourceOrderId)
  if (!lines.length) return
  form.warehouseId = lines[0].warehouseId
  form.lines = lines.map((l) => ({
    skuId: l.skuId, unitId: l.unitId, qty: l.openQty, price: l.price, sourceLineId: l.lineId, taxRate: 0
  }))
}

function payload() {
  const lines = form.lines.filter((l: any) => l.skuId).map((l: any) => ({
    skuId: l.skuId,
    unitId: l.unitId,
    qty: Number(l.qty),
    price: Number(l.price),
    taxRate: l.taxRate,
    sourceLineId: l.sourceLineId,
    warehouseId: form.warehouseId
  }))
  return {
    docNo: form.docNo || undefined,
    bizDate: form.bizDate,
    partnerId: form.partnerId,
    warehouseId: form.warehouseId,
    invoiceType: form.invoiceType,
    sourceOrderId: kind.value === 'receipt' ? form.sourceOrderId : undefined,
    sourceReceiptId: kind.value === 'return' ? form.sourceOrderId : undefined,
    version: editingId.value ? form.version : undefined,
    lines
  }
}

async function save() {
  saving.value = true
  try {
    if (editingId.value) {
      await http.put(`${base.value}/${editingId.value}`, payload())
    } else {
      await http.post(base.value, payload())
    }
    ElMessage.success('草稿已保存')
    editorOpen.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}

async function submit(row: any) {
  await http.post(`${base.value}/${row.id}/submit`, {}, { headers: { 'Idempotency-Key': newIdempotencyKey() } })
  ElMessage.success('已提交')
  await loadList()
}
async function unpost(row: any) {
  await http.post(`${base.value}/${row.id}/unpost`, {}, { headers: { 'Idempotency-Key': newIdempotencyKey() } })
  ElMessage.success('已反审核')
  await loadList()
}

watch(kind, () => loadList())
onMounted(async () => {
  await loadMasters()
  await loadList()
})
</script>

<style scoped>
.purchase-flow { padding: 16px; }
.card-head, .head-actions, .line-actions { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.line-actions { margin-top: 8px; justify-content: flex-start; }
.card-head h3 { margin: 0; font-size: 16px; }
.card-head p { margin: 4px 0 12px; color: #667085; }
</style>
