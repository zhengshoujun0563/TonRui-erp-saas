<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">往来期初</div>
      <div class="hsy-toolbar-right">
        <el-button size="small" :disabled="isEnabled" @click="addRow">
          {{ activeTab === 'AR_GROUP' ? '新增应收期初' : '新增应付期初' }}
        </el-button>
        <el-button size="small" @click="downloadTemplate">下载模板</el-button>
        <el-upload :show-file-list="false" accept=".xlsx" :http-request="handleUpload" :disabled="isEnabled">
          <el-button size="small" :disabled="isEnabled">导入</el-button>
        </el-upload>
        <el-button size="small" type="primary" :disabled="isEnabled" :loading="saving" @click="save">保存期初</el-button>
      </div>
    </div>

    <div style="padding: 10px 18px 0">
      <OpeningTrialBar ref="trialRef" @enabled="loadAll" />
    </div>

    <div class="partner-init-body">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="应收期初" name="AR_GROUP" />
        <el-tab-pane label="应付期初" name="AP_GROUP" />
      </el-tabs>

      <div class="hsy-toolbar" style="padding: 0 0 10px">
        <div class="hsy-toolbar-left">
          <el-input
            v-model="keyword"
            clearable
            size="small"
            placeholder="搜索编码/名称/联系人/电话"
            style="width: 240px"
          />
          <el-checkbox v-model="includeZero" size="small">
            {{ activeTab === 'AR_GROUP' ? '包含期初为零的结算客户' : '包含期初为零的供应商' }}
          </el-checkbox>
        </div>
        <div class="hsy-toolbar-right">
          <span class="sum-chip">
            {{ activeTab === 'AR_GROUP' ? '应收合计' : '应付合计' }}：
            <strong class="num">¥ {{ sumInit.toFixed(2) }}</strong>
          </span>
          <span class="sum-chip">
            {{ activeTab === 'AR_GROUP' ? '预收合计' : '预付合计' }}：
            <strong class="num">¥ {{ sumPre.toFixed(2) }}</strong>
          </span>
          <span class="sum-chip primary">
            期末余额合计：<strong class="num">¥ {{ sumEnding.toFixed(2) }}</strong>
          </span>
        </div>
      </div>

      <el-table :data="visibleRows" border stripe>
        <el-table-column type="index" label="序号" width="55" align="center" />
        <el-table-column label="单据日期" width="140">
          <template #default="{ row }">
            <el-date-picker
              v-model="row.docDate"
              type="date"
              value-format="YYYY-MM-DD"
              size="small"
              :disabled="isEnabled"
              style="width: 122px"
            />
          </template>
        </el-table-column>
        <el-table-column :label="activeTab === 'AR_GROUP' ? '结算客户' : '结算供应商'" min-width="190">
          <template #default="{ row }">
            <el-select v-model="row.partnerId" filterable size="small" :disabled="isEnabled" style="width: 100%" placeholder="选择往来单位">
              <el-option
                v-for="p in partnerOptions"
                :key="p.id"
                :label="`${p.partnerCode} ${p.partnerName}`"
                :value="p.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="期初方向" width="115">
          <template #default="{ row }">
            <el-select v-model="row.direction" size="small" :disabled="isEnabled" style="width: 100%">
              <template v-if="activeTab === 'AR_GROUP'">
                <el-option label="应收" value="AR" />
                <el-option label="预收" value="PRE_AR" />
              </template>
              <template v-else>
                <el-option label="应付" value="AP" />
                <el-option label="预付" value="PRE_AP" />
              </template>
            </el-select>
          </template>
        </el-table-column>
        <el-table-column :label="activeTab === 'AR_GROUP' ? '应收金额' : '应付金额'" width="130">
          <template #default="{ row }">
            <el-input-number v-model="row.initAmount" :min="0" :precision="2" :controls="false" size="small" :disabled="isEnabled" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column :label="activeTab === 'AR_GROUP' ? '其他应收金额' : '其他应付金额'" width="125">
          <template #default="{ row }">
            <el-input-number v-model="row.otherAmount" :min="0" :precision="2" :controls="false" size="small" :disabled="isEnabled" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column :label="activeTab === 'AR_GROUP' ? '预收金额' : '预付金额'" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.preAmount" :min="0" :precision="2" :controls="false" size="small" :disabled="isEnabled" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column :label="activeTab === 'AR_GROUP' ? '应收核销金额' : '应付核销金额'" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.writtenOffAmount" :min="0" :precision="2" :controls="false" size="small" :disabled="isEnabled" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="期末余额" width="120" align="right">
          <template #default="{ row }">
            <strong class="num">{{ calcEnding(row).toFixed(2) }}</strong>
          </template>
        </el-table-column>
        <el-table-column label="备注" min-width="140">
          <template #default="{ row }">
            <el-input v-model="row.remark" size="small" :disabled="isEnabled" placeholder="可选备注" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="75" align="center">
          <template #default="{ row }">
            <el-button link type="danger" :disabled="isEnabled" @click="removeRow(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'
import OpeningTrialBar from '../../components/OpeningTrialBar.vue'

defineOptions({ name: 'InitPartnerView' })

const trialRef = ref<InstanceType<typeof OpeningTrialBar> | null>(null)
const loading = ref(false)
const saving = ref(false)
const activeTab = ref<'AR_GROUP' | 'AP_GROUP'>('AR_GROUP')
const keyword = ref('')
const includeZero = ref(false)
const partners = ref<any[]>([])
const rows = ref<any[]>([])

const isEnabled = computed(() => Boolean(trialRef.value?.isEnabled))

const partnerOptions = computed(() =>
  partners.value.filter((p) =>
    activeTab.value === 'AR_GROUP'
      ? p.partnerRole === 'CUSTOMER' || p.partnerRole === 'BOTH'
      : p.partnerRole === 'SUPPLIER' || p.partnerRole === 'BOTH'
  )
)

function calcEnding(r: any) {
  return Number(r.initAmount || 0) + Number(r.otherAmount || 0) - Number(r.preAmount || 0) - Number(r.writtenOffAmount || 0)
}

const visibleRows = computed(() => {
  const dirs = activeTab.value === 'AR_GROUP' ? ['AR', 'PRE_AR'] : ['AP', 'PRE_AP']
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!dirs.includes(r.direction)) return false
    if (!kw) return true
    const p = partners.value.find((x) => x.id === r.partnerId)
    return (
      String(p?.partnerName || '').toLowerCase().includes(kw) ||
      String(p?.partnerCode || '').toLowerCase().includes(kw)
    )
  })
})

const sumInit = computed(() => visibleRows.value.reduce((s, r) => s + Number(r.initAmount || 0), 0))
const sumPre = computed(() => visibleRows.value.reduce((s, r) => s + Number(r.preAmount || 0), 0))
const sumEnding = computed(() => visibleRows.value.reduce((s, r) => s + calcEnding(r), 0))

async function loadAll() {
  loading.value = true
  try {
    const [pRes, initRes] = await Promise.all([
      http.get<ApiResponse<any>>('/partners?page=1&size=500'),
      http.get<ApiResponse<any[]>>('/system/init/partner')
    ])
    partners.value = pRes.data.data?.items || []
    rows.value = (initRes.data.data || []).map((r: any) => ({
      partnerId: r.partnerId,
      direction: r.direction,
      docDate: r.docDate || new Date().toISOString().slice(0, 10),
      initAmount: Number(r.initAmount || 0),
      otherAmount: Number(r.otherAmount || 0),
      preAmount: Number(r.preAmount || 0),
      writtenOffAmount: Number(r.writtenOffAmount || 0),
      preWrittenOffAmount: Number(r.preWrittenOffAmount || 0),
      remark: r.remark || ''
    }))
    await trialRef.value?.refresh()
  } finally {
    loading.value = false
  }
}

function addRow() {
  rows.value.push({
    partnerId: partnerOptions.value[0]?.id ?? null,
    direction: activeTab.value === 'AR_GROUP' ? 'AR' : 'AP',
    docDate: new Date().toISOString().slice(0, 10),
    initAmount: 0,
    otherAmount: 0,
    preAmount: 0,
    writtenOffAmount: 0,
    preWrittenOffAmount: 0,
    remark: ''
  })
}

function removeRow(target: any) {
  const idx = rows.value.indexOf(target)
  if (idx >= 0) rows.value.splice(idx, 1)
}

async function save() {
  saving.value = true
  try {
    await http.put('/system/init/partner', rows.value)
    ElMessage.success('往来期初已保存')
    await loadAll()
  } finally {
    saving.value = false
  }
}

async function downloadTemplate() {
  const res = await http.get('/system/init/template/PARTNER', { responseType: 'blob' })
  const url = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = url
  a.download = '往来期初导入模板.xlsx'
  a.click()
  URL.revokeObjectURL(url)
}

async function handleUpload(opts: any) {
  const fd = new FormData()
  fd.append('file', opts.file)
  try {
    const { data } = await http.post<ApiResponse<any>>('/system/init/import/PARTNER', fd, {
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
.partner-init-body { flex: 1; padding: 8px 18px 18px; overflow-y: auto; }
.sum-chip { font-size: 12.5px; color: #4b5563; background: #f5f7fa; padding: 4px 10px; border-radius: 4px; }
.sum-chip.primary { background: #edf6ff; color: #096dd9; }
</style>
