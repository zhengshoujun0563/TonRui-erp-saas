<template>
  <div class="grid-wrap">
    <el-card shadow="never">
      <template #header>
        <div class="header-bar">
          <span>新建其他入库单（VXE-Table 录单 + 幂等过账）</span>
          <el-button type="primary" @click="createDraft">保存草稿</el-button>
        </div>
      </template>

      <el-form :inline="true" :model="header" style="margin-bottom: 12px">
        <el-form-item label="业务日期">
          <el-date-picker v-model="header.bizDate" type="date" value-format="YYYY-MM-DD" style="width: 150px" />
        </el-form-item>
        <el-form-item label="入库仓库">
          <el-select v-model="header.warehouseId" style="width: 160px">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务类型">
          <el-select v-model="header.reasonEnumCode" style="width: 140px">
            <el-option label="获赠入库" value="GIFT_IN" />
            <el-option label="盘盈补录" value="GAIN_IN" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button @click="addLine">+ 加行</el-button>
        </el-form-item>
      </el-form>

      <vxe-table
        border
        show-footer
        :footer-data="footerData"
        :data="lines"
        :edit-config="{ trigger: 'click', mode: 'cell' }"
      >
        <vxe-column type="seq" title="#" width="50" />
        <vxe-column field="skuId" title="商品" min-width="200">
          <template #default="{ row }">
            <el-select v-model="row.skuId" placeholder="请选择商品" size="small" style="width: 100%" @change="onSkuSelect(row)">
              <el-option v-for="s in skus" :key="s.id" :label="`${s.skuCode} ${s.skuName}`" :value="s.id" />
            </el-select>
          </template>
        </vxe-column>
        <vxe-column field="qty" title="数量" width="130">
          <template #default="{ row }">
            <el-input v-model="row.qty" size="small" />
          </template>
        </vxe-column>
        <vxe-column field="unitCost" title="单位成本" width="140">
          <template #default="{ row }">
            <el-input v-model="row.unitCost" size="small" />
          </template>
        </vxe-column>
        <vxe-column field="amount" title="行金额" width="130">
          <template #default="{ row }">
            {{ calcLineAmount(row) }}
          </template>
        </vxe-column>
        <vxe-column title="操作" width="80">
          <template #default="{ rowIndex }">
            <el-button link type="danger" @click="lines.splice(rowIndex, 1)">删行</el-button>
          </template>
        </vxe-column>
      </vxe-table>
    </el-card>

    <el-card shadow="never">
      <template #header>
        <div class="header-bar">
          <span>其他入库单列表</span>
          <el-button size="small" @click="loadAll">刷新</el-button>
        </div>
      </template>
      <el-table :data="docs" border stripe size="small">
        <el-table-column prop="docNo" label="单据编号" width="210" />
        <el-table-column prop="bizDate" label="业务日期" width="110" />
        <el-table-column prop="totalQty" label="总数量" width="110" />
        <el-table-column prop="totalAmount" label="总金额" width="110" />
        <el-table-column prop="status" label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="row.status === 'POSTED' ? 'success' : 'warning'">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="200">
          <template #default="{ row }">
            <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="postDoc(row.id)">过账生效</el-button>
            <el-button v-if="row.status === 'POSTED'" link type="warning" @click="unpostDoc(row.id)">反审核</el-button>
            <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="deleteDraft(row.id)">删至回收站</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-card shadow="never">
      <template #header>实时库存结存（移动加权平均成本）</template>
      <el-table :data="balances" border stripe size="small">
        <el-table-column prop="warehouseId" label="仓库ID" width="140" />
        <el-table-column prop="skuId" label="商品ID" width="180" />
        <el-table-column prop="onHandQty" label="现存量" width="130" />
        <el-table-column prop="avgUnitCost" label="移动加权单价" width="150" />
        <el-table-column prop="totalCost" label="库存总成本" width="130" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, newIdempotencyKey, type ApiResponse, type PageResult } from '../api/http'

interface Warehouse { id: string; warehouseName: string }
interface SkuOption { id: string; skuCode: string; skuName: string; baseUnitId: string; refPurchasePrice: string | null }
interface DraftLine { skuId: string; unitId: string; qty: string; unitCost: string }
interface DocHeader { id: string; docNo: string; bizDate: string; totalQty: string; totalAmount: string; status: string }
interface StockBalance { warehouseId: string; skuId: string; onHandQty: string; avgUnitCost: string; totalCost: string }

const warehouses = ref<Warehouse[]>([])
const skus = ref<SkuOption[]>([])
const docs = ref<DocHeader[]>([])
const balances = ref<StockBalance[]>([])

const header = reactive({
  bizDate: new Date().toISOString().slice(0, 10),
  warehouseId: '',
  reasonEnumCode: 'GIFT_IN'
})

const lines = ref<DraftLine[]>([{ skuId: '', unitId: '', qty: '10.0000', unitCost: '50.000000' }])

function calcLineAmount(row: DraftLine): string {
  const q = Number(row.qty || 0)
  const p = Number(row.unitCost || 0)
  return (q * p).toFixed(2)
}

const footerData = computed(() => {
  const totalQty = lines.value.reduce((acc, r) => acc + Number(r.qty || 0), 0).toFixed(4)
  const totalAmt = lines.value.reduce((acc, r) => acc + Number(calcLineAmount(r)), 0).toFixed(2)
  return [{ skuId: '合计', qty: totalQty, amount: totalAmt }]
})

function addLine() {
  lines.value.push({ skuId: '', unitId: '', qty: '1.0000', unitCost: '0.000000' })
}

function onSkuSelect(row: DraftLine) {
  const matched = skus.value.find((s) => s.id === row.skuId)
  if (matched) {
    row.unitId = matched.baseUnitId
    if (matched.refPurchasePrice) row.unitCost = matched.refPurchasePrice
  }
}

async function createDraft() {
  await http.post('/other-stock-ins', {
    bizDate: header.bizDate,
    warehouseId: header.warehouseId,
    reasonEnumCode: header.reasonEnumCode,
    lines: lines.value
  })
  ElMessage.success('草稿创建成功')
  await loadAll()
}

async function postDoc(id: string) {
  await http.post(`/other-stock-ins/${id}/post`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  ElMessage.success('过账生效成功')
  await loadAll()
}

async function unpostDoc(id: string) {
  await http.post(`/other-stock-ins/${id}/unpost`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  ElMessage.success('反审核成功')
  await loadAll()
}

async function deleteDraft(id: string) {
  await http.delete(`/other-stock-ins/${id}`)
  ElMessage.success('已移入草稿回收站')
  await loadAll()
}

async function loadAll() {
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
}

onMounted(loadAll)
</script>

<style scoped>
.grid-wrap {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.header-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
</style>
