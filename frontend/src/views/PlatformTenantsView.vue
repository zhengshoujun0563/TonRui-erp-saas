<template>
  <div class="page-stack">
    <section class="syt-card header-bar">
      <div>
        <h3>SaaS 多租户开通与配额治理</h3>
        <p>单事务一键开通新企业租户、主账套、老板账号、预置角色及默认基础档案</p>
      </div>
      <div class="actions">
        <el-button @click="loadData">刷新</el-button>
        <el-button type="primary" @click="dlgVisible = true">+ 开通新企业租户</el-button>
      </div>
    </section>

    <section class="syt-card table-card">
      <el-table :data="tenants" v-loading="loading">
        <el-table-column label="企业名称 / 编码" min-width="220">
          <template #default="{ row }">
            <div class="t-name">{{ row.tenantName }}</div>
            <div class="t-code num">{{ row.tenantCode }} · {{ row.taxpayerType === 'GENERAL' ? '一般纳税人' : '小规模' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="席位占用" width="140" align="center">
          <template #default="{ row }">
            <span class="num">{{ row.usedSeats }} / {{ row.maxSeats }} 席</span>
          </template>
        </el-table-column>
        <el-table-column label="账套建账状态" width="140" align="center">
          <template #default="{ row }">
            <el-tag :type="initTag(row.bookInitStatus)" round>
              {{ initLabel(row.bookInitStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="initCutoffDate" label="期初截止日" width="130" align="center">
          <template #default="{ row }"><span class="num">{{ row.initCutoffDate || '-' }}</span></template>
        </el-table-column>
        <el-table-column label="租户状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ACTIVE' ? 'success' : 'danger'" size="small">
              {{ row.status === 'ACTIVE' ? '运行中' : '已停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" align="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="expandSeats(row)">+5席位</el-button>
            <el-button
              link
              :type="row.status === 'ACTIVE' ? 'danger' : 'success'"
              @click="toggleTenant(row)"
            >{{ row.status === 'ACTIVE' ? '停用' : '恢复' }}</el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dlgVisible" title="开通新企业租户" width="520px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="企业编码" required><el-input v-model="form.tenantCode" placeholder="英文大写，如 HFTD" /></el-form-item>
        <el-form-item label="企业全称" required><el-input v-model="form.tenantName" placeholder="如 合肥通达贸易有限公司" /></el-form-item>
        <el-form-item label="纳税人类型">
          <el-radio-group v-model="form.taxpayerType">
            <el-radio value="GENERAL">一般纳税人</el-radio>
            <el-radio value="SMALL">小规模纳税人</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="标准席位上限"><el-input-number v-model="form.maxSeats" :min="1" :max="500" /></el-form-item>
        <el-divider content-position="left">初始老板账号</el-divider>
        <el-form-item label="登录用户名" required><el-input v-model="form.ownerUsername" placeholder="如 boss_hftd" /></el-form-item>
        <el-form-item label="老板姓名"><el-input v-model="form.ownerDisplayName" placeholder="如 张总" /></el-form-item>
        <el-form-item label="初始密码" required><el-input v-model="form.ownerPassword" show-password placeholder="至少 8 位" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlgVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="provision">立即开通</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'

defineOptions({ name: 'PlatformTenantsView' })
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../api/http'

const tenants = ref<any[]>([])
const loading = ref(false)
const saving = ref(false)
const dlgVisible = ref(false)

const form = reactive({
  tenantCode: '',
  tenantName: '',
  taxpayerType: 'GENERAL',
  planCode: 'STANDARD',
  maxSeats: 10,
  ownerUsername: '',
  ownerDisplayName: '',
  ownerPassword: 'Password@123'
})

function initLabel(s: string) {
  if (s === 'ENABLED') return '已正式启用'
  if (s === 'DRAFT_INIT') return '期初录入中'
  return '待建账'
}

function initTag(s: string) {
  if (s === 'ENABLED') return 'success'
  if (s === 'DRAFT_INIT') return 'warning'
  return 'info'
}

async function loadData() {
  loading.value = true
  try {
    const res = await http.get<ApiResponse<any[]>>('/platform/tenants')
    tenants.value = res.data.data
  } finally {
    loading.value = false
  }
}

async function provision() {
  saving.value = true
  try {
    await http.post('/platform/tenants', form)
    ElMessage.success(`企业 ${form.tenantName} 已一键开通！可使用 ${form.tenantCode} / ${form.ownerUsername} 登录建账`)
    dlgVisible.value = false
    await loadData()
  } finally {
    saving.value = false
  }
}

async function expandSeats(row: any) {
  await http.patch(`/platform/tenants/${row.id}`, { maxSeats: Number(row.maxSeats) + 5 })
  ElMessage.success('已扩容 5 个席位')
  await loadData()
}

async function toggleTenant(row: any) {
  const next = row.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  await http.patch(`/platform/tenants/${row.id}`, { status: next })
  ElMessage.success(next === 'ACTIVE' ? '租户已恢复' : '租户已停用')
  await loadData()
}

onMounted(loadData)
</script>

<style scoped>
.page-stack { display: flex; flex-direction: column; gap: 16px; }
.header-bar { padding: 18px 22px; display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.header-bar h3 { margin: 0; font-size: 16px; color: #0f172a; }
.header-bar p { margin: 4px 0 0; font-size: 13px; color: #64748b; }
.actions { display: flex; gap: 10px; }
.table-card { padding: 18px 22px; }
.t-name { font-weight: 700; color: #0f172a; }
.t-code { font-size: 12px; color: #94a3b8; margin-top: 2px; }
</style>
