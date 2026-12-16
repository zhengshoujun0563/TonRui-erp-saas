<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">费用类型</div>
      <el-button type="primary" size="small" @click="openDialog()">新增费用类型</el-button>
    </div>

    <div class="hsy-split">
      <aside class="hsy-left-tree">
        <div class="hsy-tree-head"><span>费用分类</span></div>
        <div
          v-for="cat in CATEGORIES"
          :key="cat.key"
          class="hsy-tree-item"
          :class="{ active: activeCategory === cat.key }"
          @click="activeCategory = cat.key"
        >
          <span>{{ cat.label }}</span>
        </div>
      </aside>

      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input v-model="keyword" clearable size="small" placeholder="搜索费用编码 / 名称" style="width: 240px" />
            <el-checkbox v-model="showDisabled" size="small">显示停用费用类型</el-checkbox>
          </div>
          <span class="sub-cnt">共 {{ filteredRows.length }} 项费用类型</span>
        </div>

        <el-table :data="filteredRows" border stripe>
          <el-table-column prop="expenseCode" label="费用编码" width="110" />
          <el-table-column prop="expenseName" label="费用名称" min-width="150" />
          <el-table-column prop="categoryName" label="费用分类" width="120" />
          <el-table-column label="税率%" width="80" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.taxRate || 0).toFixed(2) }}%</span></template>
          </el-table-column>
          <el-table-column label="是否分摊" width="85" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.isApportion ? 'primary' : 'info'" effect="plain">
                {{ row.isApportion ? '是' : '否' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="分摊方式" width="105" align="center">
            <template #default="{ row }">{{ APPORTION_MAP[row.apportionMethod] || row.apportionMethod || '-' }}</template>
          </el-table-column>
          <el-table-column label="普票可抵扣" width="95" align="center">
            <template #default="{ row }">{{ row.normalDeduct ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column prop="subjectCode" label="财务科目" width="110">
            <template #default="{ row }">{{ row.subjectCode || '-' }}</template>
          </el-table-column>
          <el-table-column label="默认部门" width="120">
            <template #default="{ row }">{{ deptNameOf(row.defaultDeptId) }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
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

    <el-dialog v-model="dlg" :title="form.id ? '编辑费用类型' : '新增费用类型'" width="540px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="费用编码"><el-input v-model="form.expenseCode" placeholder="留空自动编号" /></el-form-item>
        <el-form-item label="费用名称" required><el-input v-model="form.expenseName" /></el-form-item>
        <el-form-item label="费用分类">
          <el-select v-model="form.categoryName" style="width: 100%">
            <el-option v-for="c in CATEGORIES.slice(1)" :key="c.key" :label="c.label" :value="c.key" />
          </el-select>
        </el-form-item>
        <el-form-item label="税率%">
          <el-input-number v-model="form.taxRate" :min="0" :max="100" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="是否分摊"><el-switch v-model="form.isApportion" /></el-form-item>
        <el-form-item v-if="form.isApportion" label="分摊方式">
          <el-select v-model="form.apportionMethod" style="width: 100%">
            <el-option label="按金额分摊" value="BY_AMOUNT" />
            <el-option label="按数量分摊" value="BY_QTY" />
            <el-option label="按重量分摊" value="BY_WEIGHT" />
          </el-select>
        </el-form-item>
        <el-form-item label="普票可抵扣"><el-switch v-model="form.normalDeduct" /></el-form-item>
        <el-form-item label="财务科目编码"><el-input v-model="form.subjectCode" placeholder="如：6601" /></el-form-item>
        <el-form-item label="默认归属部门">
          <el-select v-model="form.defaultDeptId" clearable filterable style="width: 100%" placeholder="可选">
            <el-option v-for="d in depts" :key="d.id" :label="`${d.deptCode} ${d.deptName}`" :value="d.id" />
          </el-select>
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

defineOptions({ name: 'ExpenseTypesView' })

const CATEGORIES = [
  { key: 'ALL', label: '全部分类' },
  { key: '00 未分类', label: '00 未分类' },
  { key: '01 销售费用', label: '01 销售费用' },
  { key: '02 管理费用', label: '02 管理费用' },
  { key: '03 财务费用', label: '03 财务费用' },
  { key: '20 采购费用', label: '20 采购费用' }
]

const APPORTION_MAP: Record<string, string> = {
  BY_AMOUNT: '按金额分摊',
  BY_QTY: '按数量分摊',
  BY_WEIGHT: '按重量分摊'
}

const loading = ref(false)
const rows = ref<any[]>([])
const depts = ref<any[]>([])
const activeCategory = ref('ALL')
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)

const form = reactive<any>({
  id: null, expenseCode: '', expenseName: '', categoryName: '01 销售费用', taxRate: 0,
  isApportion: false, apportionMethod: 'BY_AMOUNT', normalDeduct: false,
  subjectCode: '', defaultDeptId: null, remark: '', status: 'ENABLED'
})

function deptNameOf(id?: number) {
  if (!id) return '-'
  return depts.value.find((d) => d.id === id)?.deptName || '-'
}

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (activeCategory.value !== 'ALL' && (r.categoryName || '00 未分类') !== activeCategory.value) return false
    if (!kw) return true
    return (
      String(r.expenseCode || '').toLowerCase().includes(kw) ||
      String(r.expenseName || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const [eRes, dRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/expense-types'),
      http.get<ApiResponse<any[]>>('/departments')
    ])
    rows.value = eRes.data.data || []
    depts.value = dRes.data.data || []
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? {
          ...row,
          taxRate: Number(row.taxRate || 0),
          isApportion: Boolean(row.isApportion),
          normalDeduct: Boolean(row.normalDeduct)
        }
      : {
          id: null, expenseCode: '', expenseName: '',
          categoryName: activeCategory.value === 'ALL' ? '01 销售费用' : activeCategory.value,
          taxRate: 0, isApportion: false, apportionMethod: 'BY_AMOUNT', normalDeduct: false,
          subjectCode: '', defaultDeptId: null, remark: '', status: 'ENABLED'
        }
  )
  dlg.value = true
}

async function save() {
  if (!form.expenseName?.trim()) return ElMessage.warning('请输入费用名称')
  if (form.id) await http.put(`/expense-types/${form.id}`, form)
  else await http.post('/expense-types', form)
  ElMessage.success('费用类型已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/expense-types/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.sub-cnt { font-size: 13px; color: #6b7280; }
.num { font-variant-numeric: tabular-nums; }
</style>
