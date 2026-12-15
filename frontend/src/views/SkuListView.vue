<template>
  <div class="sku-page">
    <!-- 顶部统计概览条 -->
    <div class="stats-strip">
      <div class="stat-pill">
        <span>商品总数</span>
        <strong class="num">{{ items.length }}</strong>
      </div>
      <div class="stat-pill good">
        <span>启用中</span>
        <strong class="num">{{ enabledCount }}</strong>
      </div>
      <div class="stat-pill muted">
        <span>已停用</span>
        <strong class="num">{{ items.length - enabledCount }}</strong>
      </div>
    </div>

    <div class="syt-card table-card">
      <div class="toolbar">
        <div class="search-group">
          <el-input
            v-model="keyword"
            placeholder="搜索商品编码、名称、规格或条码..."
            clearable
            size="large"
            class="search-input"
            @keyup.enter="loadSkus"
            @clear="loadSkus"
          />
          <el-button size="large" @click="loadSkus">查询</el-button>
        </div>

        <el-button type="primary" size="large" @click="openCreate">
          + 新增商品
        </el-button>
      </div>

      <el-table :data="items" v-loading="loading" empty-text="暂无商品档案，点击右上角「+ 新增商品」创建第一个商品">
        <el-table-column label="商品信息" min-width="240">
          <template #default="{ row }">
            <div class="sku-cell">
              <div class="sku-badge" :style="{ background: badgeColor(row.skuName) }">
                {{ (row.skuName || '商').slice(0, 1) }}
              </div>
              <div class="sku-meta">
                <div class="sku-name">{{ row.skuName }}</div>
                <div class="sku-sub">
                  <span class="code-chip num">{{ row.skuCode }}</span>
                  <span v-if="row.spec" class="spec-text">{{ row.spec }}</span>
                </div>
              </div>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="分类 / 单位" width="160">
          <template #default="{ row }">
            <div class="cat-unit">
              <span>{{ categoryName(row.categoryId) }}</span>
              <span class="unit-tag">{{ unitName(row.baseUnitId) }}</span>
            </div>
          </template>
        </el-table-column>

        <el-table-column label="参考进价" width="145" align="right">
          <template #default="{ row }">
            <span class="price-text num">
              {{ row.refPurchasePrice != null ? `¥ ${Number(row.refPurchasePrice).toFixed(2)}` : '已脱敏 ***' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="参考零售价" width="145" align="right">
          <template #default="{ row }">
            <span class="price-text sale num">¥ {{ Number(row.refSalePrice || 0).toFixed(2) }}</span>
          </template>
        </el-table-column>

        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <span class="status-pill" :class="row.status === 'ENABLED' ? 'enabled' : 'disabled'">
              <span class="s-dot"></span>
              {{ row.status === 'ENABLED' ? '启用' : '停用' }}
            </span>
          </template>
        </el-table-column>

        <el-table-column label="操作" width="140" align="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.status === 'ENABLED'" link type="danger" @click="disableSku(row)">停用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑商品档案' : '新增商品档案'" width="540px">
      <el-form :model="form" label-position="top" class="sku-form">
        <div class="form-row-2">
          <el-form-item label="商品编码">
            <el-input v-model="form.skuCode" :disabled="Boolean(editingId)" placeholder="留空自动分配，如 SKU-0001" />
          </el-form-item>
          <el-form-item label="主条码">
            <el-input v-model="form.barcode" placeholder="可选，支持扫码录单" />
          </el-form-item>
        </div>

        <el-form-item label="商品名称" required>
          <el-input v-model="form.skuName" placeholder="例如：304不锈钢保温杯 500ml" />
        </el-form-item>

        <div class="form-row-2">
          <el-form-item label="规格型号">
            <el-input v-model="form.spec" placeholder="如 500ml / 曜石黑" />
          </el-form-item>
          <el-form-item label="商品分类">
            <el-select v-model="form.categoryId" style="width: 100%">
              <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id" />
            </el-select>
          </el-form-item>
        </div>

        <div class="form-row-3">
          <el-form-item label="基本计量单位">
            <el-select v-model="form.baseUnitId" style="width: 100%">
              <el-option v-for="u in units" :key="u.id" :label="u.unitName" :value="u.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="参考进价 (元)">
            <el-input v-model="form.refPurchasePrice" placeholder="0.00" />
          </el-form-item>
          <el-form-item label="参考零售价 (元)">
            <el-input v-model="form.refSalePrice" placeholder="0.00" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ editingId ? '保存修改' : '确认创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse, type PageResult } from '../api/http'

interface SkuItem {
  id: string
  skuCode: string
  skuName: string
  spec: string
  barcode?: string | null
  categoryId: string
  baseUnitId: string
  refPurchasePrice: string | null
  refSalePrice: string
  status: string
  version: number
}
interface UnitItem { id: string; unitName: string }
interface CategoryItem { id: string; categoryName: string }

const keyword = ref('')
const loading = ref(false)
const saving = ref(false)
const items = ref<SkuItem[]>([])
const units = ref<UnitItem[]>([])
const categories = ref<CategoryItem[]>([])
const dialogVisible = ref(false)
const editingId = ref<string | null>(null)
const editingVersion = ref<number>(0)

const form = reactive({
  skuCode: '',
  skuName: '',
  spec: '',
  barcode: '',
  categoryId: '',
  baseUnitId: '',
  refPurchasePrice: '50.00',
  refSalePrice: '80.00'
})

const enabledCount = computed(() => items.value.filter((i) => i.status === 'ENABLED').length)

const palette = [
  'linear-gradient(135deg, #2563eb, #38bdf8)',
  'linear-gradient(135deg, #10b981, #34d399)',
  'linear-gradient(135deg, #6366f1, #818cf8)',
  'linear-gradient(135deg, #f59e0b, #fbbf24)',
  'linear-gradient(135deg, #0ea5e9, #22d3ee)'
]

function badgeColor(name: string) {
  const code = (name || 'A').charCodeAt(0)
  return palette[code % palette.length]
}

function categoryName(id: string) {
  return categories.value.find((c) => c.id === id)?.categoryName || '默认分类'
}

function unitName(id: string) {
  return units.value.find((u) => u.id === id)?.unitName || '件'
}

async function loadSkus() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<PageResult<SkuItem>>>('/skus', {
      params: { page: 1, size: 50, keyword: keyword.value || undefined }
    })
    items.value = data.data.items
  } finally {
    loading.value = false
  }
}

async function loadRefs() {
  const [uRes, cRes] = await Promise.all([
    http.get<ApiResponse<UnitItem[]>>('/units'),
    http.get<ApiResponse<CategoryItem[]>>('/sku-categories')
  ])
  units.value = uRes.data.data
  categories.value = cRes.data.data
}

function openCreate() {
  editingId.value = null
  editingVersion.value = 0
  form.skuCode = ''
  form.skuName = ''
  form.spec = ''
  form.barcode = ''
  form.categoryId = categories.value[0]?.id ?? ''
  form.baseUnitId = units.value[0]?.id ?? ''
  form.refPurchasePrice = '50.00'
  form.refSalePrice = '80.00'
  dialogVisible.value = true
}

function openEdit(row: SkuItem) {
  editingId.value = row.id
  editingVersion.value = row.version
  form.skuCode = row.skuCode
  form.skuName = row.skuName
  form.spec = row.spec || ''
  form.barcode = row.barcode || ''
  form.categoryId = row.categoryId
  form.baseUnitId = row.baseUnitId
  form.refPurchasePrice = row.refPurchasePrice ? Number(row.refPurchasePrice).toFixed(2) : '0.00'
  form.refSalePrice = row.refSalePrice ? Number(row.refSalePrice).toFixed(2) : '0.00'
  dialogVisible.value = true
}

async function submitForm() {
  if (!form.skuName.trim()) {
    ElMessage.warning('请填写商品名称')
    return
  }
  saving.value = true
  try {
    const payload = {
      ...form,
      barcode: form.barcode.trim() || null,
      version: editingVersion.value
    }
    if (editingId.value) {
      await http.put(`/skus/${editingId.value}`, payload)
      ElMessage.success('商品修改已保存')
    } else {
      await http.post('/skus', payload)
      ElMessage.success('商品创建成功')
    }
    dialogVisible.value = false
    await loadSkus()
  } finally {
    saving.value = false
  }
}

async function disableSku(row: SkuItem) {
  await ElMessageBox.confirm(`确认停用商品「${row.skuName}」？停用后不可在新单据中选用。`, '停用确认', {
    type: 'warning',
    confirmButtonText: '确认停用',
    cancelButtonText: '取消'
  })
  await http.post(`/skus/${row.id}/disable`)
  ElMessage.success('商品已停用')
  await loadSkus()
}

onMounted(async () => {
  await loadRefs()
  await loadSkus()
})
</script>

<style scoped>
.sku-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.stats-strip {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.stat-pill {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 10px 16px;
  border-radius: 12px;
  background: #ffffff;
  border: 1px solid var(--syt-border);
  box-shadow: var(--syt-shadow-sm);
  font-size: 13px;
  color: #64748b;
}

.stat-pill strong {
  font-size: 18px;
  color: #0f172a;
}

.stat-pill.good strong {
  color: #059669;
}

.stat-pill.muted strong {
  color: #94a3b8;
}

.table-card {
  padding: 20px 22px;
}

.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 18px;
}

.search-group {
  display: flex;
  gap: 10px;
  flex: 1;
  max-width: 440px;
}

.search-input {
  flex: 1;
}

.sku-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.sku-badge {
  width: 38px;
  height: 38px;
  border-radius: 11px;
  color: #ffffff;
  font-weight: 800;
  font-size: 15px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.sku-name {
  font-size: 14px;
  font-weight: 700;
  color: #0f172a;
}

.sku-sub {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 3px;
}

.code-chip {
  font-size: 11.5px;
  padding: 1px 7px;
  border-radius: 6px;
  background: #f1f5f9;
  color: #475569;
}

.spec-text {
  font-size: 12px;
  color: #94a3b8;
}

.cat-unit {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: #475569;
}

.unit-tag {
  font-size: 11.5px;
  padding: 1px 7px;
  border-radius: 6px;
  background: #eff6ff;
  color: #2563eb;
  font-weight: 600;
}

.price-text {
  font-weight: 600;
  color: #334155;
}

.price-text.sale {
  color: #0f172a;
  font-weight: 700;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
}

.status-pill.enabled {
  background: #ecfdf5;
  color: #047857;
}

.status-pill.disabled {
  background: #f1f5f9;
  color: #64748b;
}

.s-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
}

.form-row-2 {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}

.form-row-3 {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 14px;
}
</style>
