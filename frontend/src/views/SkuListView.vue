<template>
  <el-card shadow="never">
    <template #header>
      <div class="toolbar">
        <div class="left">
          <el-input v-model="keyword" placeholder="按编码/名称/条码模糊查" clearable style="width: 240px" @keyup.enter="loadSkus" />
          <el-button type="primary" @click="loadSkus">查询</el-button>
        </div>
        <el-button type="success" @click="openCreate">新增商品</el-button>
      </div>
    </template>

    <el-table :data="items" border stripe v-loading="loading">
      <el-table-column prop="skuCode" label="商品编码" width="160" />
      <el-table-column prop="skuName" label="商品名称" min-width="180" />
      <el-table-column prop="spec" label="规格型号" width="140" />
      <el-table-column prop="refPurchasePrice" label="参考进价" width="130">
        <template #default="{ row }">{{ row.refPurchasePrice ?? '***' }}</template>
      </el-table-column>
      <el-table-column prop="refSalePrice" label="参考零售价" width="130" />
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button v-if="row.status === 'ENABLED'" link type="danger" @click="disableSku(row.id)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" title="新增商品" width="460px">
      <el-form :model="form" label-width="96px">
        <el-form-item label="商品编码"><el-input v-model="form.skuCode" placeholder="留空自动分配" /></el-form-item>
        <el-form-item label="商品名称"><el-input v-model="form.skuName" /></el-form-item>
        <el-form-item label="规格型号"><el-input v-model="form.spec" /></el-form-item>
        <el-form-item label="商品分类">
          <el-select v-model="form.categoryId" style="width: 100%">
            <el-option v-for="c in categories" :key="c.id" :label="c.categoryName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="基本单位">
          <el-select v-model="form.baseUnitId" style="width: 100%">
            <el-option v-for="u in units" :key="u.id" :label="u.unitName" :value="u.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="参考进价"><el-input v-model="form.refPurchasePrice" /></el-form-item>
        <el-form-item label="参考零售价"><el-input v-model="form.refSalePrice" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitCreate">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse, type PageResult } from '../api/http'

interface SkuItem {
  id: string
  skuCode: string
  skuName: string
  spec: string
  refPurchasePrice: string | null
  refSalePrice: string
  status: string
}
interface UnitItem { id: string; unitName: string }
interface CategoryItem { id: string; categoryName: string }

const keyword = ref('')
const loading = ref(false)
const items = ref<SkuItem[]>([])
const units = ref<UnitItem[]>([])
const categories = ref<CategoryItem[]>([])
const dialogVisible = ref(false)

const form = reactive({
  skuCode: '',
  skuName: '',
  spec: '',
  categoryId: '',
  baseUnitId: '',
  refPurchasePrice: '50.000000',
  refSalePrice: '80.000000'
})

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
  form.skuCode = ''
  form.skuName = ''
  form.spec = ''
  form.categoryId = categories.value[0]?.id ?? ''
  form.baseUnitId = units.value[0]?.id ?? ''
  dialogVisible.value = true
}

async function submitCreate() {
  await http.post('/skus', { ...form })
  ElMessage.success('商品创建成功')
  dialogVisible.value = false
  await loadSkus()
}

async function disableSku(id: string) {
  await http.post(`/skus/${id}/disable`)
  ElMessage.success('已停用')
  await loadSkus()
}

onMounted(async () => {
  await loadRefs()
  await loadSkus()
})
</script>

<style scoped>
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.left {
  display: flex;
  gap: 8px;
}
</style>
