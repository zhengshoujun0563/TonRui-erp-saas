<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">物流快递</div>
      <el-button type="primary" size="small" @click="openDialog()">新增快递网点</el-button>
    </div>

    <div class="flow-banner">
      <div class="flow-title">电子面单开通流程：</div>
      <div class="flow-steps">
        <span class="step"><b>1</b> 联系合作快递网点开通电子面单</span>
        <span class="arrow">→</span>
        <span class="step"><b>2</b> 新增快递网点并绑定电子面单类型</span>
        <span class="arrow">→</span>
        <span class="step"><b>3</b> 关联对应物流往来单位（用于运费结算）</span>
        <span class="arrow">→</span>
        <span class="step"><b>4</b> 在销货单/出库单直接打印电子面单</span>
      </div>
    </div>

    <div class="logi-body">
      <div class="hsy-toolbar" style="padding: 0 0 12px">
        <div class="hsy-toolbar-left">
          <el-input v-model="keyword" clearable size="small" placeholder="搜索快递网点 / 快递公司 / 联系人" style="width: 260px" />
          <el-checkbox v-model="showDisabled" size="small">显示停用网点</el-checkbox>
        </div>
        <span class="sub-cnt">共 {{ filteredRows.length }} 个快递网点</span>
      </div>

      <el-table :data="filteredRows" border stripe>
        <el-table-column prop="waybillType" label="电子面单类型" width="120" />
        <el-table-column prop="templateName" label="模板名称" width="140" />
        <el-table-column prop="branchName" label="快递网点" min-width="140" />
        <el-table-column prop="branchCode" label="网点编码" width="110">
          <template #default="{ row }">{{ row.branchCode || '-' }}</template>
        </el-table-column>
        <el-table-column prop="companyName" label="快递公司" width="110" />
        <el-table-column prop="companyCode" label="公司代码" width="95" />
        <el-table-column prop="monthlyAccount" label="月结账号" width="120">
          <template #default="{ row }">{{ row.monthlyAccount || '-' }}</template>
        </el-table-column>
        <el-table-column prop="contactName" label="联系人" width="95" />
        <el-table-column prop="contactMobile" label="联系手机" width="120" />
        <el-table-column prop="address" label="联系地址" min-width="150" show-overflow-tooltip />
        <el-table-column prop="partnerName" label="对应往来单位" width="130">
          <template #default="{ row }">{{ row.partnerName || '-' }}</template>
        </el-table-column>
        <el-table-column label="默认" width="70" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.isDefault" size="small" type="success">默认</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
        <el-table-column label="状态" width="75" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status !== 'DISABLED' ? 'success' : 'info'">
              {{ row.status !== 'DISABLED' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link :type="row.status !== 'DISABLED' ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status !== 'DISABLED' ? '停用' : '启用' }}
            </el-button>
            <el-button link type="danger" @click="removeRow(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑快递网点' : '新增快递网点'" width="640px">
      <el-form :model="form" label-width="110px" class="two-col-form">
        <el-form-item label="电子面单类型">
          <el-select v-model="form.waybillType" style="width: 100%">
            <el-option label="菜鸟电子面单" value="菜鸟电子面单" />
            <el-option label="快递100面单" value="快递100面单" />
            <el-option label="快递鸟面单" value="快递鸟面单" />
            <el-option label="自有协议月结" value="自有协议月结" />
          </el-select>
        </el-form-item>
        <el-form-item label="模板名称"><el-input v-model="form.templateName" placeholder="如：标准一联单 76×130" /></el-form-item>
        <el-form-item label="快递网点" required><el-input v-model="form.branchName" placeholder="如：城东分拨营业部" /></el-form-item>
        <el-form-item label="网点编码"><el-input v-model="form.branchCode" placeholder="网点内部编码" /></el-form-item>
        <el-form-item label="快递公司" required>
          <el-select v-model="form.companyName" filterable allow-create style="width: 100%" @change="syncCarrierCode">
            <el-option v-for="c in CARRIERS" :key="c.code" :label="c.name" :value="c.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="快递公司代码"><el-input v-model="form.companyCode" placeholder="如：SF / ZTO / YTO" /></el-form-item>
        <el-form-item label="月结账号"><el-input v-model="form.monthlyAccount" placeholder="月结客户编码" /></el-form-item>
        <el-form-item label="对应往来单位">
          <el-select v-model="form.partnerName" clearable filterable allow-create style="width: 100%" placeholder="关联供应商用于结算运费">
            <el-option v-for="p in partners" :key="p.id" :label="p.partnerName" :value="p.partnerName" />
          </el-select>
        </el-form-item>
        <el-form-item label="联系人姓名"><el-input v-model="form.contactName" /></el-form-item>
        <el-form-item label="联系人手机号"><el-input v-model="form.contactMobile" /></el-form-item>
        <el-form-item label="设为默认网点"><el-switch v-model="form.isDefault" /></el-form-item>
        <el-form-item label="联系地址" style="grid-column: span 2"><el-input v-model="form.address" /></el-form-item>
        <el-form-item label="备注" style="grid-column: span 2"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'LogisticsView' })

const CARRIERS = [
  { name: '顺丰速运', code: 'SF' },
  { name: '中通快递', code: 'ZTO' },
  { name: '圆通速递', code: 'YTO' },
  { name: '申通快递', code: 'STO' },
  { name: '韵达快递', code: 'YD' },
  { name: '京东物流', code: 'JD' },
  { name: '德邦快递', code: 'DBL' }
]

const loading = ref(false)
const rows = ref<any[]>([])
const partners = ref<any[]>([])
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)

const form = reactive<any>({
  id: null, waybillType: '菜鸟电子面单', templateName: '标准一联单 76×130', branchName: '',
  branchCode: '', companyName: '顺丰速运', companyCode: 'SF', monthlyAccount: '',
  contactName: '', contactMobile: '', address: '', partnerName: '', isDefault: false,
  remark: '', status: 'ENABLED'
})

function syncCarrierCode() {
  const found = CARRIERS.find((c) => c.name === form.companyName)
  if (found) form.companyCode = found.code
}

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (!kw) return true
    return (
      String(r.branchName || '').toLowerCase().includes(kw) ||
      String(r.branchCode || '').toLowerCase().includes(kw) ||
      String(r.companyName || '').toLowerCase().includes(kw) ||
      String(r.contactName || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const [lRes, pRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/logistics-branches'),
      http.get<ApiResponse<any>>('/partners?page=1&size=500')
    ])
    rows.value = lRes.data.data || []
    partners.value = pRes.data.data?.items || []
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? { ...row, isDefault: Boolean(row.isDefault) }
      : {
          id: null, waybillType: '菜鸟电子面单', templateName: '标准一联单 76×130', branchName: '',
          branchCode: '', companyName: '顺丰速运', companyCode: 'SF', monthlyAccount: '',
          contactName: '', contactMobile: '', address: '', partnerName: '', isDefault: false,
          remark: '', status: 'ENABLED'
        }
  )
  dlg.value = true
}

async function save() {
  if (!form.branchName?.trim() || !form.companyName?.trim()) return ElMessage.warning('请填写快递网点与快递公司')
  if (form.id) await http.put(`/logistics-branches/${form.id}`, form)
  else await http.post('/logistics-branches', form)
  ElMessage.success('快递网点已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/logistics-branches/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

async function removeRow(row: any) {
  await ElMessageBox.confirm(`确认删除快递网点「${row.branchName}」？`, '删除确认', { type: 'warning' })
  await http.delete(`/logistics-branches/${row.id}`)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.flow-banner {
  margin: 12px 18px 0; padding: 10px 14px; background: #f4f9ff; border: 1px solid #d5e8ff;
  border-radius: 6px; display: flex; align-items: center; flex-wrap: wrap; gap: 10px; font-size: 13.5px;
}
.flow-title { font-weight: 700; color: #096dd9; }
.flow-steps { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; color: #374151; }
.step b {
  display: inline-flex; width: 18px; height: 18px; border-radius: 50%; background: #1890ff; color: #fff;
  font-size: 11px; align-items: center; justify-content: center; margin-right: 4px;
}
.arrow { color: #91caff; font-weight: 700; }
.logi-body { flex: 1; padding: 12px 18px 18px; overflow-y: auto; }
.sub-cnt { font-size: 13px; color: #6b7280; }
.two-col-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 12px; }
</style>
