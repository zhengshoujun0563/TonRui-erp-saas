<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">品牌</div>
      <el-button type="primary" size="small" @click="openDialog()">新增品牌</el-button>
    </div>

    <div class="brand-body">
      <div class="hsy-toolbar" style="padding: 0 0 12px">
        <div class="hsy-toolbar-left">
          <el-input v-model="keyword" clearable size="small" placeholder="搜索品牌编码 / 名称" style="width: 240px" />
          <el-checkbox v-model="showDisabled" size="small">显示停用品牌</el-checkbox>
        </div>
        <span class="sub-cnt">共 {{ filteredRows.length }} 个品牌</span>
      </div>

      <el-table :data="filteredRows" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="brandCode" label="品牌编码" width="130" />
        <el-table-column prop="brandName" label="品牌名称" min-width="180" />
        <el-table-column prop="englishName" label="英文名/简称" min-width="150">
          <template #default="{ row }">{{ row.englishName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="显示顺序" width="100" align="center" />
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status !== 'DISABLED' ? 'success' : 'info'">
              {{ row.status !== 'DISABLED' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link :type="row.status !== 'DISABLED' ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status !== 'DISABLED' ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑品牌' : '新增品牌'" width="480px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="品牌编码"><el-input v-model="form.brandCode" placeholder="留空自动编号，如 PP001" /></el-form-item>
        <el-form-item label="品牌名称" required><el-input v-model="form.brandName" /></el-form-item>
        <el-form-item label="英文名/简称"><el-input v-model="form.englishName" placeholder="如：Coca-Cola" /></el-form-item>
        <el-form-item label="显示顺序"><el-input-number v-model="form.sortOrder" :min="0" style="width: 100%" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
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
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'BrandsView' })

const loading = ref(false)
const rows = ref<any[]>([])
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)
const form = reactive<any>({ id: null, brandCode: '', brandName: '', englishName: '', sortOrder: 10, remark: '', status: 'ENABLED' })

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (!kw) return true
    return (
      String(r.brandCode || '').toLowerCase().includes(kw) ||
      String(r.brandName || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/brands')
    rows.value = data.data || []
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? { ...row, sortOrder: Number(row.sortOrder ?? 10) }
      : { id: null, brandCode: '', brandName: '', englishName: '', sortOrder: 10, remark: '', status: 'ENABLED' }
  )
  dlg.value = true
}

async function save() {
  if (!form.brandName?.trim()) return ElMessage.warning('请输入品牌名称')
  if (form.id) await http.put(`/brands/${form.id}`, form)
  else await http.post('/brands', form)
  ElMessage.success('品牌已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/brands/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.brand-body { flex: 1; padding: 14px 18px 18px; overflow-y: auto; }
.sub-cnt { font-size: 13px; color: #6b7280; }
</style>
