<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">现金银行期初</div>
      <div class="hsy-toolbar-right">
        <el-button size="small" :disabled="isEnabled" @click="syncAccounts">同步账号</el-button>
        <el-button size="small" @click="downloadTemplate">下载模板</el-button>
        <el-upload :show-file-list="false" accept=".xlsx" :http-request="handleUpload" :disabled="isEnabled">
          <el-button size="small" :disabled="isEnabled">导入</el-button>
        </el-upload>
        <el-button size="small" @click="loadAll">刷新</el-button>
        <el-button size="small" type="primary" :disabled="isEnabled" :loading="saving" @click="save">保存现金银行期初</el-button>
      </div>
    </div>

    <div style="padding: 10px 18px 0">
      <OpeningTrialBar ref="trialRef" @enabled="loadAll" />
    </div>

    <div class="cash-init-body">
      <div class="cash-meta-row">
        <div class="meta-field">
          <span>期初日期</span>
          <el-date-picker v-model="globalInitDate" type="date" value-format="YYYY-MM-DD" size="small" :disabled="isEnabled" style="width: 145px" />
        </div>
        <div class="meta-field">
          <span>经手人</span>
          <el-input v-model="globalHandler" size="small" placeholder="请输入 经手人" :disabled="isEnabled" style="width: 150px" />
        </div>
        <div class="cash-note">
          表示各账号的资金余额截止到此日期，次日起之后的各账号发生的收支流水都要在生意通中进行记录
        </div>
      </div>

      <el-table :data="rows" border stripe>
        <el-table-column type="index" label="序号" width="58" align="center" />
        <el-table-column label="账号名称" min-width="180">
          <template #default="{ row }">
            <el-select v-model="row.accountId" filterable size="small" :disabled="isEnabled" style="width: 100%">
              <el-option v-for="a in accounts" :key="a.id" :label="`${a.accountCode} ${a.accountName}`" :value="a.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="账号" width="180">
          <template #default="{ row }">{{ accountOf(row.accountId)?.bankAccountNo || accountOf(row.accountId)?.accountCode || '-' }}</template>
        </el-table-column>
        <el-table-column label="使用部门" width="130">
          <template #default="{ row }">{{ deptNameOf(accountOf(row.accountId)?.deptId) }}</template>
        </el-table-column>
        <el-table-column label="期初余额" width="160">
          <template #default="{ row }">
            <el-input-number v-model="row.initBalance" :min="0" :precision="2" :controls="false" size="small" :disabled="isEnabled" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="180">
          <template #default="{ row }">
            <el-input v-model="row.remark" size="small" :disabled="isEnabled" placeholder="备注" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="75" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" :disabled="isEnabled" @click="rows.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="cash-footer-sum">
        <span>合计：</span>
        <strong class="num">¥ {{ totalBalance.toFixed(2) }}</strong>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'
import OpeningTrialBar from '../../components/OpeningTrialBar.vue'

defineOptions({ name: 'InitCashView' })

const trialRef = ref<InstanceType<typeof OpeningTrialBar> | null>(null)
const loading = ref(false)
const saving = ref(false)
const accounts = ref<any[]>([])
const depts = ref<any[]>([])
const rows = ref<any[]>([])
const globalInitDate = ref(new Date().toISOString().slice(0, 10))
const globalHandler = ref('')

const isEnabled = computed(() => Boolean(trialRef.value?.isEnabled))
const totalBalance = computed(() => rows.value.reduce((s, r) => s + Number(r.initBalance || 0), 0))

function accountOf(id: number) {
  return accounts.value.find((a) => a.id === id)
}
function deptNameOf(deptId?: number) {
  return depts.value.find((d) => d.id === deptId)?.deptName || '总部'
}

async function loadAll() {
  loading.value = true
  try {
    const [accRes, deptRes, initRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/accounts'),
      http.get<ApiResponse<any[]>>('/departments'),
      http.get<ApiResponse<any[]>>('/system/init/cash')
    ])
    accounts.value = accRes.data.data || []
    depts.value = deptRes.data.data || []
    const list = initRes.data.data || []
    if (list.length > 0) {
      globalInitDate.value = list[0].initDate || globalInitDate.value
      globalHandler.value = list[0].handlerName || ''
    }
    rows.value = list.map((r: any) => ({
      accountId: r.accountId,
      initBalance: Number(r.initBalance || 0),
      remark: r.remark || ''
    }))
    await trialRef.value?.refresh()
  } finally {
    loading.value = false
  }
}

function syncAccounts() {
  const existing = new Set(rows.value.map((r) => r.accountId))
  let added = 0
  for (const a of accounts.value) {
    if (!existing.has(a.id)) {
      rows.value.push({ accountId: a.id, initBalance: 0, remark: '' })
      added++
    }
  }
  ElMessage.success(added > 0 ? `已同步 ${added} 个结算账号` : '所有启用结算账号均已在列表中')
}

async function save() {
  saving.value = true
  try {
    await http.put(
      '/system/init/cash',
      rows.value.map((r) => ({
        accountId: r.accountId,
        initDate: globalInitDate.value,
        handlerName: globalHandler.value,
        initBalance: r.initBalance,
        remark: r.remark
      }))
    )
    ElMessage.success('现金银行期初已保存')
    await loadAll()
  } finally {
    saving.value = false
  }
}

async function downloadTemplate() {
  const res = await http.get('/system/init/template/CASH', { responseType: 'blob' })
  const url = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = url
  a.download = '现金银行期初导入模板.xlsx'
  a.click()
  URL.revokeObjectURL(url)
}

async function handleUpload(opts: any) {
  const fd = new FormData()
  fd.append('file', opts.file)
  try {
    const { data } = await http.post<ApiResponse<any>>('/system/init/import/CASH', fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    ElMessage.success(`导入成功：共 ${data.data?.importedCount || 0} 条`)
    await loadAll()
  } catch (e: any) {
    ElMessage.error(e?.response?.data?.message || '导入预校验失败')
  }
}

onMounted(loadAll)
</script>

<style scoped>
.cash-init-body { flex: 1; padding: 12px 18px 18px; overflow-y: auto; }
.cash-meta-row {
  display: flex; align-items: center; flex-wrap: wrap; gap: 16px;
  padding: 10px 14px; background: #f9fafc; border: 1px solid #edf1f7; border-radius: 6px; margin-bottom: 12px;
}
.meta-field { display: flex; align-items: center; gap: 8px; font-size: 13px; color: #374151; }
.cash-note { font-size: 12.5px; color: #6b7280; }
.cash-footer-sum {
  display: flex; justify-content: flex-end; align-items: baseline; gap: 6px;
  padding: 10px 14px; background: #f5f7fa; border: 1px solid #ebeef5; border-top: none; font-size: 13.5px;
}
.cash-footer-sum strong { font-size: 16px; color: #096dd9; }
</style>
