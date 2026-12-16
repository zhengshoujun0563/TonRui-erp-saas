<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">账号</div>
      <el-button type="primary" size="small" @click="openDialog()">新增账号</el-button>
    </div>

    <div class="acc-body">
      <div class="hsy-toolbar" style="padding: 0 0 12px">
        <div class="hsy-toolbar-left">
          <el-input v-model="keyword" clearable size="small" placeholder="搜索账号名称 / 编码 / 开户银行 / 户名" style="width: 280px" />
          <el-checkbox v-model="showDisabled" size="small">显示停用的账号</el-checkbox>
        </div>
        <span class="sub-cnt">共 {{ filteredRows.length }} 个结算账号</span>
      </div>

      <el-table :data="filteredRows" border stripe>
        <el-table-column label="账号类型" width="90" align="center">
          <template #default="{ row }">{{ TYPE_MAP[row.accountType] || row.accountType }}</template>
        </el-table-column>
        <el-table-column prop="accountName" label="账号名称" min-width="140" />
        <el-table-column prop="accountCode" label="账号编码" width="110" />
        <el-table-column prop="bankName" label="开户银行" width="130">
          <template #default="{ row }">{{ row.bankName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="bankBranch" label="开户支行" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.bankBranch || '-' }}</template>
        </el-table-column>
        <el-table-column prop="accountHolder" label="户名" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ row.accountHolder || '-' }}</template>
        </el-table-column>
        <el-table-column prop="bankAccountNo" label="账号" width="160">
          <template #default="{ row }">{{ row.bankAccountNo || '-' }}</template>
        </el-table-column>
        <el-table-column label="使用部门" width="100">
          <template #default="{ row }">{{ deptNameOf(row.deptId) }}</template>
        </el-table-column>
        <el-table-column label="币种" width="70" align="center">
          <template #default="{ row }">{{ row.currency || 'CNY' }}</template>
        </el-table-column>
        <el-table-column label="默认账户" width="85" align="center">
          <template #default="{ row }">{{ row.isDefault ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column label="默认结算方式" width="115">
          <template #default="{ row }">{{ methodNameOf(row.defaultMethodId) }}</template>
        </el-table-column>
        <el-table-column prop="bankLineNo" label="联行号" width="130">
          <template #default="{ row }">{{ row.bankLineNo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
        <el-table-column label="状态" width="75" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status !== 'DISABLED' ? 'success' : 'info'">
              {{ row.status !== 'DISABLED' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link :type="row.status !== 'DISABLED' ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status !== 'DISABLED' ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑账号' : '新增账号'" width="600px">
      <el-form :model="form" label-width="110px" class="two-col-form">
        <el-form-item label="账号类型">
          <el-select v-model="form.accountType" style="width: 100%">
            <el-option label="现金" value="CASH" />
            <el-option label="银行" value="BANK" />
            <el-option label="微信" value="WECHAT" />
            <el-option label="支付宝" value="ALIPAY" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="archiveCodeMode !== 'MINIMAL'" label="账号编码">
          <el-input v-model="form.accountCode" :disabled="archiveCodeMode !== 'MANUAL'" :placeholder="archiveCodeMode === 'MANUAL' ? '请输入账号编码' : ''" />
        </el-form-item>
        <el-form-item label="账号名称" required><el-input v-model="form.accountName" /></el-form-item>
        <el-form-item label="币种">
          <el-select v-model="form.currency" style="width: 100%">
            <el-option label="人民币 CNY" value="CNY" />
            <el-option label="美元 USD" value="USD" />
            <el-option label="港币 HKD" value="HKD" />
            <el-option label="欧元 EUR" value="EUR" />
          </el-select>
        </el-form-item>
        <el-form-item label="开户银行"><el-input v-model="form.bankName" placeholder="如：中国工商银行" /></el-form-item>
        <el-form-item label="开户支行"><el-input v-model="form.bankBranch" /></el-form-item>
        <el-form-item label="户名"><el-input v-model="form.accountHolder" /></el-form-item>
        <el-form-item label="账号/卡号"><el-input v-model="form.bankAccountNo" /></el-form-item>
        <el-form-item label="联行号"><el-input v-model="form.bankLineNo" placeholder="12位银联联行号" /></el-form-item>
        <el-form-item label="使用部门">
          <el-select v-model="form.deptId" clearable style="width: 100%">
            <el-option v-for="d in depts" :key="d.id" :label="d.deptName" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="默认结算方式">
          <el-select v-model="form.defaultMethodId" clearable style="width: 100%">
            <el-option v-for="m in methods" :key="m.id" :label="`${m.methodCode} ${m.methodName}`" :value="m.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="设为默认账户"><el-switch v-model="form.isDefault" /></el-form-item>
        <el-form-item label="备注" style="grid-column: 1 / -1"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { applyArchiveCode } from '../../api/docNo'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'AccountsView' })

const TYPE_MAP: Record<string, string> = { CASH: '现金', BANK: '银行', WECHAT: '微信', ALIPAY: '支付宝', OTHER: '其他' }

const loading = ref(false)
const rows = ref<any[]>([])
const depts = ref<any[]>([])
const methods = ref<any[]>([])
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)

const form = reactive<any>({
  id: null, accountType: 'BANK', accountCode: '', accountName: '', bankName: '', bankBranch: '',
  accountHolder: '', bankAccountNo: '', bankLineNo: '', deptId: null, defaultMethodId: null,
  currency: 'CNY', isDefault: false, remark: '', status: 'ENABLED'
})

function deptNameOf(id?: number) {
  return depts.value.find((d) => d.id === id)?.deptName || '总部'
}
function methodNameOf(id?: number) {
  return methods.value.find((m) => m.id === id)?.methodName || '-'
}

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (!kw) return true
    return (
      String(r.accountName || '').toLowerCase().includes(kw) ||
      String(r.accountCode || '').toLowerCase().includes(kw) ||
      String(r.bankName || '').toLowerCase().includes(kw) ||
      String(r.accountHolder || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const [aRes, dRes, mRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/accounts', { params: { includeDisabled: true } }),
      http.get<ApiResponse<any[]>>('/departments'),
      http.get<ApiResponse<any[]>>('/settlement-methods')
    ])
    rows.value = aRes.data.data || []
    depts.value = dRes.data.data || []
    methods.value = mRes.data.data || []
  } finally {
    loading.value = false
  }
}

const archiveCodeMode = ref('AUTO')

async function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? { ...row, isDefault: Boolean(row.isDefault), currency: row.currency || 'CNY' }
      : {
          id: null, accountType: 'BANK', accountCode: '', accountName: '', bankName: '', bankBranch: '',
          accountHolder: '', bankAccountNo: '', bankLineNo: '', deptId: null, defaultMethodId: null,
          currency: 'CNY', isDefault: false, remark: '', status: 'ENABLED'
        }
  )
  dlg.value = true
  archiveCodeMode.value = await applyArchiveCode(form, 'accountCode', 'ACCOUNT', !row)
}

async function save() {
  if (!form.accountName?.trim()) return ElMessage.warning('请输入账号名称')
  if (form.id) await http.put(`/accounts/${form.id}`, form)
  else await http.post('/accounts', form)
  ElMessage.success('账号已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/accounts/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用账号' : '已启用账号')
  await load()
}

onMounted(load)
</script>

<style scoped>
.acc-body { flex: 1; padding: 14px 18px 18px; overflow-y: auto; }
.sub-cnt { font-size: 13px; color: #6b7280; }
.two-col-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
</style>
