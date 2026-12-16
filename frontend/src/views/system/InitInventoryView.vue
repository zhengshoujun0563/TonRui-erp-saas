<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">库存期初</div>
      <div class="hsy-toolbar-right">
        <el-button size="small" :disabled="isEnabled" @click="addRow">新增库存期初</el-button>
        <el-button size="small" @click="validateRows">校验</el-button>
        <el-button size="small" @click="downloadTemplate">下载模板</el-button>
        <el-upload :show-file-list="false" accept=".xlsx" :http-request="handleUpload" :disabled="isEnabled">
          <el-button size="small" :disabled="isEnabled">导入</el-button>
        </el-upload>
        <el-button size="small" type="primary" :disabled="isEnabled" :loading="saving" @click="save">保存库存期初</el-button>
      </div>
    </div>

    <div style="padding: 10px 18px 0">
      <OpeningTrialBar ref="trialRef" @enabled="loadAll" />
    </div>

    <div class="inv-init-body">
      <div class="hsy-toolbar" style="padding: 0 0 10px">
        <div class="hsy-toolbar-left">
          <el-select v-model="filterWarehouseId" clearable size="small" placeholder="全部仓库" style="width: 160px">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
          <el-input
            v-model="keyword"
            clearable
            size="small"
            placeholder="搜索条码/编码/名称/规格型号/别名"
            style="width: 260px"
          />
        </div>
        <div class="hsy-toolbar-right">
          <span class="sum-chip">合计数量：<strong class="num">{{ totalQty.toFixed(4) }}</strong></span>
          <span class="sum-chip primary">成本金额合计：<strong class="num">¥ {{ totalCost.toFixed(2) }}</strong></span>
        </div>
      </div>

      <el-table :data="visibleRows" border stripe>
        <el-table-column type="index" label="序号" width="55" align="center" />
        <el-table-column label="仓库" width="165">
          <template #default="{ row }">
            <el-select v-model="row.warehouseId" filterable size="small" :disabled="isEnabled" style="width: 100%">
              <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="仓库编码" width="105">
          <template #default="{ row }">{{ warehouseOf(row.warehouseId)?.warehouseCode || '-' }}</template>
        </el-table-column>
        <el-table-column label="仓库分类" width="105">
          <template #default="{ row }">{{ warehouseOf(row.warehouseId)?.categoryName || '00 未分类' }}</template>
        </el-table-column>
        <el-table-column label="商品" min-width="200">
          <template #default="{ row }">
            <el-select v-model="row.skuId" filterable size="small" :disabled="isEnabled" style="width: 100%">
              <el-option v-for="s in skus" :key="s.id" :label="`${s.skuCode} ${s.skuName}`" :value="s.id" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="商品编码" width="115">
          <template #default="{ row }">{{ skuOf(row.skuId)?.skuCode || '-' }}</template>
        </el-table-column>
        <el-table-column label="规格型号" width="115">
          <template #default="{ row }">{{ skuOf(row.skuId)?.spec || '-' }}</template>
        </el-table-column>
        <el-table-column label="单位" width="75" align="center">
          <template #default="{ row }">{{ unitNameOf(skuOf(row.skuId)?.baseUnitId) }}</template>
        </el-table-column>
        <el-table-column label="数量" width="120">
          <template #default="{ row }">
            <el-input-number v-model="row.initQty" :min="0" :precision="4" :controls="false" size="small" :disabled="isEnabled" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="成本主单价" width="125">
          <template #default="{ row }">
            <el-input-number v-model="row.unitCost" :min="0" :precision="6" :controls="false" size="small" :disabled="isEnabled" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="成本金额" width="125" align="right">
          <template #default="{ row }">
            <strong class="num">{{ (Number(row.initQty || 0) * Number(row.unitCost || 0)).toFixed(2) }}</strong>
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

defineOptions({ name: 'InitInventoryView' })

const trialRef = ref<InstanceType<typeof OpeningTrialBar> | null>(null)
const loading = ref(false)
const saving = ref(false)
const filterWarehouseId = ref<number | null>(null)
const keyword = ref('')
const warehouses = ref<any[]>([])
const skus = ref<any[]>([])
const units = ref<any[]>([])
const rows = ref<any[]>([])

const isEnabled = computed(() => Boolean(trialRef.value?.isEnabled))

function warehouseOf(id: number) {
  return warehouses.value.find((w) => w.id === id)
}
function skuOf(id: number) {
  return skus.value.find((s) => s.id === id)
}
function unitNameOf(unitId?: number) {
  return units.value.find((u) => u.id === unitId)?.unitName || '-'
}

const visibleRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (filterWarehouseId.value && r.warehouseId !== filterWarehouseId.value) return false
    if (!kw) return true
    const s = skuOf(r.skuId)
    return (
      String(s?.skuName || '').toLowerCase().includes(kw) ||
      String(s?.skuCode || '').toLowerCase().includes(kw) ||
      String(s?.spec || '').toLowerCase().includes(kw) ||
      String(s?.barcode || '').toLowerCase().includes(kw)
    )
  })
})

const totalQty = computed(() => visibleRows.value.reduce((s, r) => s + Number(r.initQty || 0), 0))
const totalCost = computed(() => visibleRows.value.reduce((s, r) => s + Number(r.initQty || 0) * Number(r.unitCost || 0), 0))

async function loadAll() {
  loading.value = true
  try {
    const [whRes, skuRes, unitRes, initRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/warehouses'),
      http.get<ApiResponse<any>>('/skus?page=1&size=500'),
      http.get<ApiResponse<any[]>>('/units'),
      http.get<ApiResponse<any[]>>('/system/init/inventory')
    ])
    warehouses.value = whRes.data.data || []
    skus.value = skuRes.data.data?.items || []
    units.value = unitRes.data.data || []
    rows.value = (initRes.data.data || []).map((r: any) => ({
      warehouseId: r.warehouseId,
      skuId: r.skuId,
      initQty: Number(r.initQty || 0),
      unitCost: Number(r.unitCost || 0),
      remark: r.remark || ''
    }))
    await trialRef.value?.refresh()
  } finally {
    loading.value = false
  }
}

function addRow() {
  rows.value.push({
    warehouseId: warehouses.value[0]?.id ?? null,
    skuId: skus.value[0]?.id ?? null,
    initQty: 1,
    unitCost: 0,
    remark: ''
  })
}

function removeRow(target: any) {
  const idx = rows.value.indexOf(target)
  if (idx >= 0) rows.value.splice(idx, 1)
}

function validateRows() {
  const seen = new Set<string>()
  for (let i = 0; i < rows.value.length; i++) {
    const r = rows.value[i]
    if (!r.warehouseId || !r.skuId) return ElMessage.warning(`第 ${i + 1} 行未选择仓库或商品`)
    if (Number(r.initQty) <= 0) return ElMessage.warning(`第 ${i + 1} 行期初数量必须大于 0`)
    if (Number(r.unitCost) < 0) return ElMessage.warning(`第 ${i + 1} 行成本单价不能为负`)
    const key = `${r.warehouseId}:${r.skuId}`
    if (seen.has(key)) return ElMessage.warning(`存在重复的仓库×商品组合（第 ${i + 1} 行）`)
    seen.add(key)
  }
  ElMessage.success(`校验通过：共 ${rows.value.length} 行库存期初无重复且数值合法`)
}

async function save() {
  saving.value = true
  try {
    await http.put('/system/init/inventory', rows.value)
    ElMessage.success('库存期初已保存')
    await loadAll()
  } finally {
    saving.value = false
  }
}

async function downloadTemplate() {
  const res = await http.get('/system/init/template/INVENTORY', { responseType: 'blob' })
  const url = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = url
  a.download = '库存期初导入模板.xlsx'
  a.click()
  URL.revokeObjectURL(url)
}

async function handleUpload(opts: any) {
  const fd = new FormData()
  fd.append('file', opts.file)
  try {
    const { data } = await http.post<ApiResponse<any>>('/system/init/import/INVENTORY', fd, {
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
.inv-init-body { flex: 1; padding: 10px 18px 18px; overflow-y: auto; }
.sum-chip { font-size: 12.5px; color: #4b5563; background: #f5f7fa; padding: 4px 10px; border-radius: 4px; }
.sum-chip.primary { background: #edf6ff; color: #096dd9; }
</style>
