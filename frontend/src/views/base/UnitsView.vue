<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">计量单位</div>
      <el-button type="primary" size="small" @click="openDialog()">新增计量单位</el-button>
    </div>

    <div class="unit-body">
      <div class="hsy-toolbar" style="padding: 0 0 12px">
        <div class="hsy-toolbar-left">
          <el-input v-model="keyword" clearable size="small" placeholder="搜索单位编码 / 名称 / 匹配词" style="width: 260px" />
          <el-checkbox v-model="showDisabled" size="small">显示停用单位</el-checkbox>
        </div>
        <span class="sub-cnt">共 {{ filteredRows.length }} 个计量单位</span>
      </div>

      <el-table :data="filteredRows" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="unitCode" label="编码" width="100" />
        <el-table-column prop="unitName" label="名称" width="120" />
        <el-table-column label="小数位" width="80" align="center">
          <template #default="{ row }">{{ row.decimalScale ?? 0 }}</template>
        </el-table-column>
        <el-table-column label="单位类型" width="95" align="center">
          <template #default="{ row }">{{ row.unitType === 'MULTI' ? '多单位' : '单单位' }}</template>
        </el-table-column>
        <el-table-column label="默认单位" width="90" align="center">
          <template #default="{ row }">{{ row.isDefault ? '是' : '否' }}</template>
        </el-table-column>
        <el-table-column label="匹配名称列表" min-width="220">
          <template #default="{ row }">{{ row.matchNames || row.unitName }}</template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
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

    <el-dialog v-model="dlg" :title="form.id ? '编辑计量单位' : '新增计量单位'" width="500px">
      <el-form :model="form" label-width="115px">
        <el-form-item label="单位编码"><el-input v-model="form.unitCode" placeholder="留空自动编号" /></el-form-item>
        <el-form-item label="单位名称" required><el-input v-model="form.unitName" placeholder="如：箱 / 个 / 千克" /></el-form-item>
        <el-form-item label="允许小数位">
          <el-input-number v-model="form.decimalScale" :min="0" :max="4" style="width: 100%" />
        </el-form-item>
        <el-form-item label="单位类型">
          <el-select v-model="form.unitType" style="width: 100%">
            <el-option label="单单位" value="SINGLE" />
            <el-option label="多单位组" value="MULTI" />
          </el-select>
        </el-form-item>
        <el-form-item label="设为默认单位"><el-switch v-model="form.isDefault" /></el-form-item>
        <el-form-item label="匹配名称列表">
          <el-input v-model="form.matchNames" placeholder="用于智能识图/导入自动匹配，空格或逗号分隔" />
        </el-form-item>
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

defineOptions({ name: 'UnitsView' })

const loading = ref(false)
const rows = ref<any[]>([])
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)
const form = reactive<any>({ id: null, unitCode: '', unitName: '', decimalScale: 0, unitType: 'SINGLE', isDefault: false, matchNames: '', remark: '', status: 'ENABLED' })

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (!kw) return true
    return (
      String(r.unitName || '').toLowerCase().includes(kw) ||
      String(r.unitCode || '').toLowerCase().includes(kw) ||
      String(r.matchNames || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/units', { params: { includeDisabled: true } })
    rows.value = data.data || []
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? { ...row, decimalScale: Number(row.decimalScale ?? 0), isDefault: Boolean(row.isDefault), unitType: row.unitType || 'SINGLE' }
      : { id: null, unitCode: '', unitName: '', decimalScale: 0, unitType: 'SINGLE', isDefault: false, matchNames: '', remark: '', status: 'ENABLED' }
  )
  dlg.value = true
}

async function save() {
  if (!form.unitName?.trim()) return ElMessage.warning('请输入单位名称')
  if (form.id) await http.put(`/units/${form.id}`, form)
  else await http.post('/units', form)
  ElMessage.success('计量单位已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/units/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.unit-body { flex: 1; padding: 14px 18px 18px; overflow-y: auto; }
.sub-cnt { font-size: 13px; color: #6b7280; }
</style>
