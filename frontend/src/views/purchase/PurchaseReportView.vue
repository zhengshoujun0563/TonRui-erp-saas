<template>
  <div class="syt-card report-page" v-loading="loading">
    <div class="card-head">
      <div>
        <h3>{{ title }}</h3>
        <p>{{ hint }}</p>
      </div>
      <el-button size="small" @click="load">刷新</el-button>
    </div>
    <el-table v-if="kind === 'execution'" :data="rows" border size="small">
      <el-table-column prop="orderNo" label="订单" width="180" />
      <el-table-column prop="bizDate" label="日期" width="120" />
      <el-table-column prop="skuCode" label="商品编码" width="140" />
      <el-table-column prop="skuName" label="商品" />
      <el-table-column prop="orderQty" label="订单数量" width="110" />
      <el-table-column prop="receivedQty" label="已进货" width="110" />
      <el-table-column prop="openQty" label="未进货" width="110" />
      <el-table-column prop="amount" label="金额" width="120" />
    </el-table>
    <el-table v-else :data="rows" border size="small">
      <el-table-column prop="skuCode" label="商品编码" width="140" />
      <el-table-column prop="skuName" label="商品" />
      <el-table-column prop="receiptQty" label="进货数量" width="120" />
      <el-table-column prop="receiptAmount" label="进货金额" width="120" />
      <el-table-column prop="returnQty" label="退货数量" width="120" />
      <el-table-column prop="returnAmount" label="退货金额" width="120" />
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { http, type ApiResponse } from '../../api/http'

const route = useRoute()
const kind = computed(() => (route.meta.kind as string) || 'execution')
const title = computed(() => (kind.value === 'summary' ? '进货汇总' : '采购执行表'))
const hint = computed(() => (kind.value === 'summary' ? '已过账进货与进货退货按商品汇总。' : '已生效采购订单的订货、已进和未进数量。'))
const loading = ref(false)
const rows = ref<any[]>([])

async function load() {
  loading.value = true
  try {
    const url = kind.value === 'summary' ? '/purchase/receipt-summary' : '/purchase/execution'
    const resp = await http.get<ApiResponse<any[]>>(url)
    rows.value = resp.data.data || []
  } finally {
    loading.value = false
  }
}
watch(kind, () => load())
onMounted(load)
</script>

<style scoped>
.report-page { padding: 16px; }
.card-head { display: flex; justify-content: space-between; align-items: center; }
.card-head h3 { margin: 0; }
.card-head p { margin: 4px 0 12px; color: #667085; }
</style>
