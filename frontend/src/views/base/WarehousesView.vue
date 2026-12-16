<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">仓库</div>
      <div class="hsy-toolbar-right">
        <el-button type="primary" size="small" @click="openDialog()">新增仓库</el-button>
      </div>
    </div>

    <div class="hsy-split">
      <aside class="hsy-left-tree">
        <div class="hsy-tree-head"><span>仓库分类</span></div>
        <div
          v-for="cat in categories"
          :key="cat"
          class="hsy-tree-item"
          :class="{ active: activeCategory === cat }"
          @click="activeCategory = cat"
        >
          <span>{{ cat === 'ALL' ? '全部分类' : cat }}</span>
        </div>
      </aside>

      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input v-model="keyword" clearable size="small" placeholder="搜索仓库名称 / 编码 / 地址" style="width: 240px" />
            <el-checkbox v-model="showDisabled" size="small">显示停用仓库</el-checkbox>
          </div>
          <span class="sub-cnt">共 {{ filteredRows.length }} 个仓库</span>
        </div>

        <el-table :data="filteredRows" border stripe>
          <el-table-column prop="warehouseCode" label="仓库编码" width="110" />
          <el-table-column prop="warehouseName" label="仓库名称" min-width="150" />
          <el-table-column label="仓库分类" width="110">
            <template #default="{ row }">{{ row.categoryName || '00 未分类' }}</template>
          </el-table-column>
          <el-table-column label="仓库类型" width="95" align="center">
            <template #default="{ row }">{{ TYPE_MAP[row.warehouseType] || '普通仓' }}</template>
          </el-table-column>
          <el-table-column label="仓管员" width="95">
            <template #default="{ row }">{{ empNameOf(row.managerId) }}</template>
          </el-table-column>
          <el-table-column prop="contactPhone" label="联系电话" width="120">
            <template #default="{ row }">{{ row.contactPhone || '-' }}</template>
          </el-table-column>
          <el-table-column prop="address" label="仓库地址" min-width="160" show-overflow-tooltip />
          <el-table-column label="默认仓" width="75" align="center">
            <template #default="{ row }">{{ row.isDefault ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="允许负库存" width="95" align="center">
            <template #default="{ row }">{{ row.allowNegativeStock ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="参与可用量" width="95" align="center">
            <template #default="{ row }">{{ row.includeInAvailable !== false ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="车牌号码" width="110">
            <template #default="{ row }">{{ row.plateNo || '-' }}</template>
          </el-table-column>
          <el-table-column label="载重量(吨)" width="95" align="right">
            <template #default="{ row }">{{ row.loadWeight ?? '-' }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="仓库备注" min-width="130" show-overflow-tooltip />
          <el-table-column
            v-for="cf in customListFields"
            :key="cf.fieldKey"
            :label="cf.fieldLabel"
            min-width="110"
          >
            <template #default="{ row }">{{ formatCustomCell(row.extJson, cf) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="75" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status !== 'DISABLED' ? 'success' : 'info'">
                {{ row.status !== 'DISABLED' ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
              <el-button link :type="row.status !== 'DISABLED' ? 'warning' : 'success'" @click="toggleStatus(row)">
                {{ row.status !== 'DISABLED' ? '停用' : '启用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑仓库' : '新增仓库'" width="640px">
      <el-form :model="form" label-width="110px" class="two-col-form">
        <el-form-item v-if="archiveCodeMode !== 'MINIMAL'" label="仓库编码">
          <el-input v-model="form.warehouseCode" :disabled="archiveCodeMode !== 'MANUAL'" :placeholder="archiveCodeMode === 'MANUAL' ? '请输入仓库编码' : ''" />
        </el-form-item>
        <el-form-item label="仓库名称" required><el-input v-model="form.warehouseName" /></el-form-item>
        <el-form-item label="仓库分类"><el-input v-model="form.categoryName" placeholder="00 未分类 / 总仓 / 车销仓" /></el-form-item>
        <el-form-item label="仓库类型">
          <el-select v-model="form.warehouseType" style="width: 100%">
            <el-option label="普通仓" value="NORMAL" />
            <el-option label="车销仓" value="VEHICLE" />
            <el-option label="门店仓" value="STORE" />
            <el-option label="委外仓" value="OUTSOURCE" />
            <el-option label="退货仓" value="RETURN" />
          </el-select>
        </el-form-item>
        <el-form-item label="仓管员">
          <el-select v-model="form.managerId" clearable filterable style="width: 100%">
            <el-option v-for="e in employees" :key="e.id" :label="`${e.empCode} ${e.empName}`" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="联系电话"><el-input v-model="form.contactPhone" /></el-form-item>
        <el-form-item label="所属地区">
          <el-select v-model="form.regionCode" clearable filterable style="width: 100%">
            <el-option v-for="r in regions" :key="r.id" :label="`${r.regionCode} ${r.regionName}`" :value="r.regionCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否默认仓"><el-switch v-model="form.isDefault" /></el-form-item>
        <el-form-item label="允许负库存"><el-switch v-model="form.allowNegativeStock" /></el-form-item>
        <el-form-item label="参与可用量"><el-switch v-model="form.includeInAvailable" /></el-form-item>
        <el-form-item label="仓库地址" style="grid-column: 1 / -1"><el-input v-model="form.address" /></el-form-item>
        <el-form-item label="车牌号码"><el-input v-model="form.plateNo" placeholder="车销仓填写，如：京A·88888" /></el-form-item>
        <el-form-item label="载重量(吨)"><el-input-number v-model="form.loadWeight" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="车仓说明" style="grid-column: 1 / -1"><el-input v-model="form.vehicleRemark" /></el-form-item>
        <el-form-item label="仓库备注" style="grid-column: 1 / -1"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
        <template v-if="customFields.length > 0">
          <el-divider content-position="left" style="grid-column: 1 / -1; margin: 4px 0 12px">自定义扩展属性</el-divider>
          <el-form-item v-for="cf in customFields" :key="cf.fieldKey" :label="cf.fieldLabel" :required="cf.required">
            <DynamicFieldInput v-model="extForm[cf.fieldKey]" :field="toDynamicField(cf)" :enum-map="customEnumMap" />
          </el-form-item>
        </template>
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
import { applyArchiveCode } from '../../api/docNo'
import { http, type ApiResponse } from '../../api/http'
import DynamicFieldInput from '../../components/DynamicFieldInput.vue'
import {
  parseExtJson,
  stringifyExtJson,
  toDynamicField,
  useCustomFields
} from '../../composables/useCustomFields'

defineOptions({ name: 'WarehousesView' })

const {
  fields: customFields,
  listFields: customListFields,
  enumMap: customEnumMap,
  load: loadCustomFields,
  applyDefaults: applyCustomDefaults,
  validate: validateCustomFields,
  formatCell: formatCustomCell
} = useCustomFields('WAREHOUSE')
const extForm = reactive<Record<string, any>>({})

const TYPE_MAP: Record<string, string> = {
  NORMAL: '普通仓', VEHICLE: '车销仓', STORE: '门店仓', OUTSOURCE: '委外仓', RETURN: '退货仓'
}

const loading = ref(false)
const rows = ref<any[]>([])
const employees = ref<any[]>([])
const regions = ref<any[]>([])
const activeCategory = ref('ALL')
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)
const form = reactive<any>({})

const categories = computed(() => {
  const set = new Set<string>(['00 未分类'])
  rows.value.forEach((r) => set.add(r.categoryName || '00 未分类'))
  return ['ALL', ...Array.from(set)]
})

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (activeCategory.value !== 'ALL' && (r.categoryName || '00 未分类') !== activeCategory.value) return false
    if (!kw) return true
    return (
      String(r.warehouseName || '').toLowerCase().includes(kw) ||
      String(r.warehouseCode || '').toLowerCase().includes(kw) ||
      String(r.address || '').toLowerCase().includes(kw)
    )
  })
})

function empNameOf(id?: number) {
  return employees.value.find((e) => e.id === id)?.empName || '-'
}

async function load() {
  loading.value = true
  try {
    const [wRes, eRes, rRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/warehouses', { params: { includeDisabled: true } }),
      http.get<ApiResponse<any[]>>('/employees'),
      http.get<ApiResponse<any[]>>('/regions')
    ])
    rows.value = wRes.data.data || []
    employees.value = eRes.data.data || []
    regions.value = rRes.data.data || []
  } finally {
    loading.value = false
  }
}

function defaultForm() {
  return {
    id: null, warehouseCode: '', warehouseName: '', categoryName: '00 未分类', warehouseType: 'NORMAL',
    managerId: null, contactPhone: '', regionCode: '', address: '', plateNo: '', loadWeight: null,
    vehicleRemark: '', remark: '', isDefault: false, allowNegativeStock: false, includeInAvailable: true, status: 'ENABLED'
  }
}

const archiveCodeMode = ref('AUTO')

async function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? {
          ...defaultForm(),
          ...row,
          isDefault: Boolean(row.isDefault),
          allowNegativeStock: Boolean(row.allowNegativeStock),
          includeInAvailable: row.includeInAvailable !== false,
          loadWeight: row.loadWeight != null ? Number(row.loadWeight) : null
        }
      : defaultForm()
  )
  Object.keys(extForm).forEach((k) => delete extForm[k])
  if (row?.extJson) Object.assign(extForm, parseExtJson(row.extJson))
  applyCustomDefaults(extForm)
  dlg.value = true
  archiveCodeMode.value = await applyArchiveCode(form, 'warehouseCode', 'WAREHOUSE', !row)
}

async function save() {
  if (!form.warehouseName?.trim()) return ElMessage.warning('请输入仓库名称')
  const cfErr = validateCustomFields(extForm)
  if (cfErr) return ElMessage.warning(cfErr)
  const payload = { ...form, extJson: stringifyExtJson(extForm) }
  if (form.id) await http.put(`/warehouses/${form.id}`, payload)
  else await http.post('/warehouses', payload)
  ElMessage.success('仓库已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/warehouses/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用仓库' : '已启用仓库')
  await load()
}

onMounted(async () => {
  await Promise.all([loadCustomFields(), load()])
})
</script>

<style scoped>
.sub-cnt { font-size: 13px; color: #6b7280; }
.two-col-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
</style>
