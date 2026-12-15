<template>
  <div class="page-stack">
    <section class="syt-card toolbar-card">
      <div class="toolbar-left">
        <el-radio-group v-model="roleFilter" @change="loadData">
          <el-radio-button value="">全部往来</el-radio-button>
          <el-radio-button value="CUSTOMER">客户</el-radio-button>
          <el-radio-button value="SUPPLIER">供应商</el-radio-button>
          <el-radio-button value="BOTH">客商兼任</el-radio-button>
        </el-radio-group>
        <el-input
          v-model="keyword"
          placeholder="搜索编码、名称、联系人..."
          clearable
          style="width: 240px"
          @keyup.enter="loadData"
          @clear="loadData"
        />
        <el-button @click="loadData">查询</el-button>
      </div>
      <el-button type="primary" @click="openCreate">+ 新增往来单位</el-button>
    </section>

    <section class="syt-card table-card">
      <el-table :data="rows" v-loading="loading" empty-text="暂无往来单位，点击右上角新增">
        <el-table-column label="往来单位" min-width="220">
          <template #default="{ row }">
            <div class="name-cell">
              <strong>{{ row.partnerName }}</strong>
              <span class="sub-code num">{{ row.partnerCode }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="roleTagType(row.partnerRole)" effect="light" round>
              {{ roleLabel(row.partnerRole) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="联系人 / 电话" min-width="180">
          <template #default="{ row }">
            <div>{{ row.contactName || '-' }}</div>
            <div class="sub-code num">{{ row.contactMobile || '未填电话' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="地址" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.address || '-' }}</template>
        </el-table-column>
        <el-table-column label="信用额度" width="130" align="right">
          <template #default="{ row }">
            <span class="num">¥ {{ Number(row.creditLimit || 0).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'" size="small">
              {{ row.status === 'ENABLED' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" align="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button
              v-if="row.status === 'ENABLED'"
              link
              type="danger"
              @click="toggleStatus(row, false)"
            >停用</el-button>
            <el-button v-else link type="success" @click="toggleStatus(row, true)">启用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑往来单位' : '新增往来单位'" width="560px">
      <el-form :model="form" label-width="96px">
        <el-form-item label="单位编码">
          <el-input v-model="form.partnerCode" :disabled="!!editingId" placeholder="留空则按系统编码规则自动生成" />
        </el-form-item>
        <el-form-item label="单位名称" required>
          <el-input v-model="form.partnerName" placeholder="请输入客户或供应商全称" />
        </el-form-item>
        <el-form-item label="往来角色" required>
          <el-radio-group v-model="form.partnerRole">
            <el-radio value="CUSTOMER">客户</el-radio>
            <el-radio value="SUPPLIER">供应商</el-radio>
            <el-radio value="BOTH">客商兼任</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="form.contactName" placeholder="姓名" />
        </el-form-item>
        <el-form-item label="联系电话">
          <el-input v-model="form.contactMobile" placeholder="手机号（受字段敏感权限脱敏控制）" />
        </el-form-item>
        <el-form-item label="信用额度">
          <el-input-number v-model="form.creditLimit" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="联系地址">
          <el-input v-model="form.address" placeholder="省市区与详细地址" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse, type PageResult } from '../api/http'

interface PartnerRow {
  id: string
  partnerCode: string
  partnerName: string
  partnerRole: string
  contactName: string | null
  contactMobile: string | null
  address: string | null
  creditLimit: number
  remark: string | null
  status: string
  version: number
}

const rows = ref<PartnerRow[]>([])
const loading = ref(false)
const saving = ref(false)
const roleFilter = ref('')
const keyword = ref('')
const dialogVisible = ref(false)
const editingId = ref<string | null>(null)

const form = reactive({
  partnerCode: '',
  partnerName: '',
  partnerRole: 'CUSTOMER',
  contactName: '',
  contactMobile: '',
  address: '',
  creditLimit: 0,
  remark: '',
  version: 0
})

function roleLabel(role: string) {
  if (role === 'CUSTOMER') return '客户'
  if (role === 'SUPPLIER') return '供应商'
  return '客商兼任'
}

function roleTagType(role: string) {
  if (role === 'CUSTOMER') return 'primary'
  if (role === 'SUPPLIER') return 'warning'
  return 'success'
}

async function loadData() {
  loading.value = true
  try {
    const res = await http.get<ApiResponse<PageResult<PartnerRow>>>('/partners', {
      params: { page: 1, size: 100, role: roleFilter.value || undefined, keyword: keyword.value || undefined }
    })
    rows.value = res.data.data.items
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    partnerCode: '', partnerName: '', partnerRole: 'CUSTOMER',
    contactName: '', contactMobile: '', address: '', creditLimit: 0, remark: '', version: 0
  })
  dialogVisible.value = true
}

function openEdit(row: PartnerRow) {
  editingId.value = row.id
  Object.assign(form, {
    partnerCode: row.partnerCode,
    partnerName: row.partnerName,
    partnerRole: row.partnerRole,
    contactName: row.contactName || '',
    contactMobile: row.contactMobile || '',
    address: row.address || '',
    creditLimit: Number(row.creditLimit || 0),
    remark: row.remark || '',
    version: row.version
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.partnerName.trim()) {
    ElMessage.warning('请输入往来单位名称')
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await http.put(`/partners/${editingId.value}`, form)
      ElMessage.success('往来单位已更新')
    } else {
      await http.post('/partners', form)
      ElMessage.success('往来单位创建成功')
    }
    dialogVisible.value = false
    await loadData()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: PartnerRow, enable: boolean) {
  await http.post(`/partners/${row.id}/${enable ? 'enable' : 'disable'}`)
  ElMessage.success(enable ? '已启用' : '已停用')
  await loadData()
}

onMounted(loadData)
</script>

<style scoped>
.page-stack { display: flex; flex-direction: column; gap: 16px; }
.toolbar-card {
  padding: 16px 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.toolbar-left { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.table-card { padding: 18px 20px; }
.name-cell { display: flex; flex-direction: column; }
.name-cell strong { color: #0f172a; font-size: 14px; }
.sub-code { font-size: 12px; color: #94a3b8; margin-top: 2px; }
</style>
