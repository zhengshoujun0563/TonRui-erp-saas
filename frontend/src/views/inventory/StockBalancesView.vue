<template>
  <div class="base-page">
    <div class="page-header">
      <div>
        <h1 class="page-header-title">现存量</h1>
        <p class="page-header-sub">按仓库 × 商品维度实时查询结存数量、移动加权平均成本与库存总金额</p>
      </div>
      <div class="summary-badges">
        <div class="sum-chip">
          <span>结存总数量</span>
          <strong class="num">{{ totalQty.toFixed(2) }}</strong>
        </div>
        <div class="sum-chip primary">
          <span>库存成本总额</span>
          <strong class="num">¥ {{ totalCost.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) }}</strong>
        </div>
      </div>
    </div>

    <el-card shadow="never">
      <div class="toolbar">
        <el-select v-model="warehouseFilter" clearable placeholder="按仓库筛选" style="width: 200px">
          <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
        </el-select>
        <el-input v-model="keyword" placeholder="搜索商品编码 / 商品名称" clearable style="width: 260px" />
        <el-button @click="loadAll">刷新</el-button>
      </div>

      <el-table :data="filteredRows" v-loading="loading" stripe>
        <el-table-column label="仓库" width="160">
          <template #default="{ row }">{{ warehouseNameOf(row.warehouseId) }}</template>
        </el-table-column>
        <el-table-column label="商品编码" width="150">
          <template #default="{ row }"><span class="num">{{ skuOf(row.skuId)?.skuCode || '-' }}</span></template>
        </el-table-column>
        <el-table-column label="商品名称" min-width="220">
          <template #default="{ row }">{{ skuOf(row.skuId)?.skuName || `商品#${row.skuId}` }}</template>
        </el-table-column>
        <el-table-column label="现存量" width="130" align="right">
          <template #default="{ row }">
            <strong class="num">{{ Number(row.onHandQty || 0).toFixed(4) }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="移动加权单价" width="150" align="right">
          <template #default="{ row }">
            <span v-if="row.avgUnitCost !== null && row.avgUnitCost !== undefined" class="num">
              ¥ {{ Number(row.avgUnitCost).toFixed(4) }}
            </span>
            <span v-else class="masked">***</span>
          </template>
        </el-table-column>
        <el-table-column label="库存总成本" width="160" align="right">
          <template #default="{ row }">
            <strong v-if="row.totalCost !== null && row.totalCost !== undefined" class="num cost-text">
              ¥ {{ Number(row.totalCost).toFixed(2) }}
            </strong>
            <span v-else class="masked">***</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { http, type ApiResponse, type PageResult } from '../../api/http'

defineOptions({ name: 'StockBalancesView' })

const loading = ref(false)
const balances = ref<any[]>([])
const warehouses = ref<any[]>([])
const skus = ref<any[]>([])
const warehouseFilter = ref<string | null>(null)
const keyword = ref('')

function warehouseNameOf(id: string) {
  return warehouses.value.find((w) => String(w.id) === String(id))?.warehouseName || `仓库#${id}`
}

function skuOf(id: string) {
  return skus.value.find((s) => String(s.id) === String(id))
}

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return balances.value.filter((b) => {
    if (warehouseFilter.value && String(b.warehouseId) !== String(warehouseFilter.value)) return false
    if (!kw) return true
    const sku = skuOf(b.skuId)
    return (
      String(sku?.skuCode || '').toLowerCase().includes(kw) ||
      String(sku?.skuName || '').toLowerCase().includes(kw)
    )
  })
})

const totalQty = computed(() => filteredRows.value.reduce((s, r) => s + Number(r.onHandQty || 0), 0))
const totalCost = computed(() => filteredRows.value.reduce((s, r) => s + Number(r.totalCost || 0), 0))

async function loadAll() {
  loading.value = true
  try {
    const [bRes, wRes, sRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/stock-balances'),
      http.get<ApiResponse<any[]>>('/warehouses', { params: { includeDisabled: true } }),
      http.get<ApiResponse<PageResult<any>>>('/skus', { params: { page: 1, size: 500 } })
    ])
    balances.value = bRes.data.data || []
    warehouses.value = wRes.data.data || []
    skus.value = sRes.data.data?.items || []
  } finally {
    loading.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.summary-badges { display: flex; gap: 12px; }
.sum-chip {
  background: #ffffff; border: 1px solid #e2e8f0; border-radius: 10px;
  padding: 8px 14px; display: flex; flex-direction: column; gap: 2px;
}
.sum-chip span { font-size: 11.5px; color: #64748b; }
.sum-chip strong { font-size: 16px; color: #0f172a; }
.sum-chip.primary { background: #eff6ff; border-color: #bfdbfe; }
.sum-chip.primary strong { color: #1d4ed8; }
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; }
.cost-text { color: #059669; }
.masked { color: #94a3b8; letter-spacing: 2px; }
</style>
