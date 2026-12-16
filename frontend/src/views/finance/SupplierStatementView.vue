<template>
  <div class="syt-card statement-page" v-loading="loading">
    <div class="card-head">
      <div>
        <h3>供应商对账单</h3>
        <p>进货、退货、付款核销和预付冲应付按业务日期排列。期末应付 {{ statement?.apBalance ?? '-' }}，预付 {{ statement?.preApBalance ?? '-' }}。</p>
      </div>
      <div class="head-actions">
        <el-select v-model="partnerId" filterable placeholder="选择供应商" style="width: 260px" @change="load">
          <el-option v-for="p in partners" :key="p.id" :label="`${p.partnerCode} ${p.partnerName}`" :value="p.id" />
        </el-select>
        <el-button size="small" @click="load">查询</el-button>
      </div>
    </div>
    <el-table :data="statement?.rows || []" border size="small">
      <el-table-column prop="bizDate" label="日期" width="120" />
      <el-table-column prop="docNo" label="单号" width="180" />
      <el-table-column prop="summary" label="摘要" width="140" />
      <el-table-column prop="apDelta" label="应付发生" width="120" />
      <el-table-column prop="apBalance" label="应付余额" width="120" />
      <el-table-column prop="prepayDelta" label="预付发生" width="120" />
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { http, type ApiResponse, type PageResult } from '../../api/http'

const loading = ref(false)
const partners = ref<any[]>([])
const partnerId = ref<number | null>(null)
const statement = ref<any>(null)

async function load() {
  if (!partnerId.value) return
  loading.value = true
  try {
    const resp = await http.get<ApiResponse<any>>('/finance/supplier-statement', { params: { partnerId: partnerId.value } })
    statement.value = resp.data.data
  } finally {
    loading.value = false
  }
}
onMounted(async () => {
  const resp = await http.get<ApiResponse<PageResult<any>>>('/partners', { params: { role: 'SUPPLIER', page: 1, size: 200 } })
  partners.value = resp.data.data.items || []
  partnerId.value = partners.value[0]?.id || null
  await load()
})
</script>

<style scoped>
.statement-page { padding: 16px; }
.card-head, .head-actions { display: flex; justify-content: space-between; align-items: center; gap: 8px; }
.card-head h3 { margin: 0; }
.card-head p { margin: 4px 0 12px; color: #667085; }
</style>
