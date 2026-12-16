<template>
  <div class="syt-card payment-page" v-loading="loading">
    <div class="card-head">
      <div>
        <h3>付款单</h3>
        <p>核销应付后的余额转入预付。预付冲应付不产生资金流水，金额必须全部核到应付单。</p>
      </div>
      <div class="head-actions">
        <el-button size="small" @click="loadList">刷新</el-button>
        <el-button size="small" type="primary" @click="openCreate">新建</el-button>
      </div>
    </div>
    <el-table :data="rows" border size="small">
      <el-table-column prop="docNo" label="单号" width="180" />
      <el-table-column prop="bizDate" label="日期" width="120" />
      <el-table-column label="类型" width="140">
        <template #default="{ row }">{{ row.paymentKind === 'PREPAY_OFFSET' ? '预付冲应付' : '付款' }}</template>
      </el-table-column>
      <el-table-column prop="amount" label="金额" width="120" />
      <el-table-column prop="allocatedAmount" label="已核销" width="120" />
      <el-table-column prop="prepayAmount" label="转预付" width="120" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">{{ row.status === 'POSTED' ? '已过账' : row.status === 'PENDING_AUDIT' ? '待审核' : '草稿' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="180">
        <template #default="{ row }">
          <el-button v-if="row.status !== 'POSTED'" link type="primary" @click="submit(row)">审核过账</el-button>
          <el-button v-else link @click="unpost(row)">反审核</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="open" title="付款单" width="760px">
      <el-form label-width="96px">
        <el-form-item label="单据编码">
          <el-input v-model="form.docNo" style="width: 180px" :disabled="form.codingMode !== 'MANUAL'" :placeholder="form.codingMode === 'MANUAL' ? '请输入单据编码' : ''" />
        </el-form-item>
        <el-form-item label="日期"><el-date-picker v-model="form.bizDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="供应商">
          <el-select v-model="form.partnerId" filterable style="width: 280px" @change="loadBills">
            <el-option v-for="p in partners" :key="p.id" :label="`${p.partnerCode} ${p.partnerName}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.paymentKind" style="width: 180px" @change="reserveNo">
            <el-option label="付款" value="PAYMENT" />
            <el-option label="预付冲应付" value="PREPAY_OFFSET" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.paymentKind === 'PAYMENT'" label="账户">
          <el-select v-model="form.accountId" filterable style="width: 280px">
            <el-option v-for="a in accounts" :key="a.id" :label="a.accountName" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="金额"><el-input v-model="form.amount" style="width: 180px" /></el-form-item>
      </el-form>
      <el-table :data="bills" border size="small">
        <el-table-column prop="billNo" label="应付单" />
        <el-table-column prop="bizDate" label="日期" width="120" />
        <el-table-column prop="unsettledAmount" label="未核销" width="120" />
        <el-table-column label="本次核销" width="160">
          <template #default="{ row }"><el-input v-model="row.alloc" size="small" /></template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="open = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存草稿</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { reserveDocumentNo } from '../../api/docNo'
import { http, newIdempotencyKey, type ApiResponse, type PageResult } from '../../api/http'

const loading = ref(false)
const saving = ref(false)
const open = ref(false)
const rows = ref<any[]>([])
const partners = ref<any[]>([])
const accounts = ref<any[]>([])
const bills = ref<any[]>([])
const form = reactive<any>({ docNo: '', codingMode: 'AUTO', bizDate: '', partnerId: null, accountId: null, paymentKind: 'PAYMENT', amount: '' })

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
async function loadList() {
  loading.value = true
  try {
    const resp = await http.get<ApiResponse<PageResult<any>>>('/payments', { params: { page: 1, size: 50 } })
    rows.value = resp.data.data.items || []
  } finally {
    loading.value = false
  }
}
async function loadBills() {
  if (!form.partnerId) return
  const resp = await http.get<ApiResponse<any[]>>('/payments/open-bills', { params: { partnerId: form.partnerId } })
  bills.value = (resp.data.data || []).map((b) => ({ ...b, alloc: '' }))
}
async function reserveNo() {
  const type = form.paymentKind === 'PREPAY_OFFSET' ? 'FIN_PRE_AP_OFFSET' : 'FIN_PAYMENT'
  const reserved = await reserveDocumentNo(type, form.bizDate)
  form.codingMode = reserved.codingMode || 'AUTO'
  form.docNo = reserved.docNo || ''
}
function openCreate() {
  form.docNo = ''
  form.codingMode = 'AUTO'
  form.bizDate = today()
  form.partnerId = partners.value[0]?.id || null
  form.accountId = accounts.value[0]?.id || null
  form.paymentKind = 'PAYMENT'
  form.amount = ''
  open.value = true
  loadBills()
  reserveNo()
}
async function save() {
  saving.value = true
  try {
    await http.post('/payments', {
      docNo: form.docNo || undefined,
      bizDate: form.bizDate,
      partnerId: form.partnerId,
      accountId: form.accountId,
      paymentKind: form.paymentKind,
      amount: Number(form.amount),
      allocs: bills.value.filter((b) => Number(b.alloc) > 0).map((b) => ({ billId: b.id, amount: Number(b.alloc) }))
    })
    ElMessage.success('草稿已保存')
    open.value = false
    await loadList()
  } finally {
    saving.value = false
  }
}
async function submit(row: any) {
  await http.post(`/payments/${row.id}/submit`, {}, { headers: { 'Idempotency-Key': newIdempotencyKey() } })
  ElMessage.success('已过账')
  await loadList()
}
async function unpost(row: any) {
  await http.post(`/payments/${row.id}/unpost`, {}, { headers: { 'Idempotency-Key': newIdempotencyKey() } })
  ElMessage.success('已反审核')
  await loadList()
}
onMounted(async () => {
  const [p, a] = await Promise.all([
    http.get<ApiResponse<PageResult<any>>>('/partners', { params: { role: 'SUPPLIER', page: 1, size: 200, status: 'ENABLED' } }),
    http.get<ApiResponse<any[]>>('/accounts')
  ])
  partners.value = p.data.data.items || []
  accounts.value = a.data.data || []
  await loadList()
})
</script>

<style scoped>
.payment-page { padding: 16px; }
.card-head, .head-actions { display: flex; justify-content: space-between; align-items: center; }
.card-head h3 { margin: 0; }
.card-head p { margin: 4px 0 12px; color: #667085; }
</style>
