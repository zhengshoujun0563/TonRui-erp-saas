<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">地区</div>
      <el-button type="primary" size="small" @click="openDialog()">新增地区</el-button>
    </div>

    <div class="reg-body">
      <div class="hsy-toolbar" style="padding: 0 0 12px">
        <div class="hsy-toolbar-left">
          <el-input v-model="keyword" clearable size="small" placeholder="搜索地区名称 / 编码" style="width: 240px" />
          <el-checkbox v-model="showDisabled" size="small">显示停用地区</el-checkbox>
        </div>
        <span class="sub-cnt">共 {{ filteredRows.length }} 个地区</span>
      </div>

      <el-table :data="filteredRows" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="regionCode" label="编码" width="120" />
        <el-table-column prop="regionName" label="名称" min-width="180" />
        <el-table-column label="级别" width="90" align="center">
          <template #default="{ row }">{{ LEVEL_MAP[row.regionLevel] || '省级' }}</template>
        </el-table-column>
        <el-table-column label="上级地区" width="160">
          <template #default="{ row }">{{ parentLabelOf(row.parentCode) }}</template>
        </el-table-column>
        <el-table-column prop="mnemonicCode" label="助记码" width="110">
          <template #default="{ row }">{{ row.mnemonicCode || '-' }}</template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="排序" width="75" align="center" />
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.status !== 'DISABLED' ? 'success' : 'info'">
              {{ row.status !== 'DISABLED' ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" :disabled="Boolean(row.isPreset)" @click="openDialog(row)">编辑</el-button>
            <el-button
              link
              :disabled="Boolean(row.isPreset)"
              :type="row.status !== 'DISABLED' ? 'warning' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ row.status !== 'DISABLED' ? '停用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑地区' : '新增地区'" width="500px">
      <el-form :model="form" label-width="95px">
        <el-form-item label="地区编码"><el-input v-model="form.regionCode" placeholder="留空自动编号，如 DQ001" /></el-form-item>
        <el-form-item label="地区名称" required><el-input v-model="form.regionName" placeholder="如：华东大区 / 浙江省" /></el-form-item>
        <el-form-item label="地区级别">
          <el-select v-model="form.regionLevel" style="width: 100%">
            <el-option label="大区" value="AREA" />
            <el-option label="省级" value="PROVINCE" />
            <el-option label="市级" value="CITY" />
            <el-option label="区/县级" value="DISTRICT" />
          </el-select>
        </el-form-item>
        <el-form-item label="上级地区">
          <el-select v-model="form.parentCode" clearable style="width: 100%" placeholder="全部地区(系统预置)">
            <el-option v-for="r in rows" :key="r.id" :label="`${r.regionCode} ${r.regionName}`" :value="r.regionCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="助记码"><el-input v-model="form.mnemonicCode" placeholder="拼音首字母" /></el-form-item>
        <el-form-item label="排序号"><el-input-number v-model="form.sortOrder" :min="0" style="width: 100%" /></el-form-item>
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

defineOptions({ name: 'RegionsView' })

const LEVEL_MAP: Record<string, string> = { AREA: '大区', PROVINCE: '省级', CITY: '市级', DISTRICT: '区/县' }

const loading = ref(false)
const rows = ref<any[]>([])
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)
const form = reactive<any>({
  id: null, regionCode: '', regionName: '', parentCode: 'default', regionLevel: 'PROVINCE',
  mnemonicCode: '', sortOrder: 10, remark: '', status: 'ENABLED'
})

function parentLabelOf(code?: string) {
  if (!code) return '—'
  const found = rows.value.find((r) => r.regionCode === code)
  return found ? found.regionName : code
}

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (!kw) return true
    return (
      String(r.regionName || '').toLowerCase().includes(kw) ||
      String(r.regionCode || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/regions')
    rows.value = data.data || []
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? { ...row, regionLevel: row.regionLevel || 'PROVINCE', sortOrder: Number(row.sortOrder ?? 10) }
      : {
          id: null, regionCode: '', regionName: '', parentCode: 'default', regionLevel: 'PROVINCE',
          mnemonicCode: '', sortOrder: 10, remark: '', status: 'ENABLED'
        }
  )
  dlg.value = true
}

async function save() {
  if (!form.regionName?.trim()) return ElMessage.warning('请输入地区名称')
  if (form.id) await http.put(`/regions/${form.id}`, form)
  else await http.post('/regions', form)
  ElMessage.success('地区已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/regions/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.reg-body { flex: 1; padding: 14px 18px 18px; overflow-y: auto; }
.sub-cnt { font-size: 13px; color: #6b7280; }
</style>
