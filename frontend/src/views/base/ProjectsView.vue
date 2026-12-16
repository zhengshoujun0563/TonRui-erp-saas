<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">项目</div>
      <el-button type="primary" size="small" @click="openDialog()">新增项目</el-button>
    </div>

    <div class="hsy-split">
      <aside class="hsy-left-tree">
        <div class="hsy-tree-head"><span>项目分类</span></div>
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
            <el-input v-model="keyword" clearable size="small" placeholder="搜索项目编码 / 名称" style="width: 240px" />
            <el-checkbox v-model="showDisabled" size="small">显示停用项目</el-checkbox>
          </div>
          <span class="sub-cnt">共 {{ filteredRows.length }} 个项目</span>
        </div>

        <el-table :data="filteredRows" border stripe>
          <el-table-column prop="projectCode" label="项目编码" width="120" />
          <el-table-column prop="projectName" label="项目名称" min-width="170" />
          <el-table-column prop="categoryName" label="项目分类" width="120" />
          <el-table-column label="负责人" width="95">
            <template #default="{ row }">{{ empNameOf(row.managerId) }}</template>
          </el-table-column>
          <el-table-column label="所属部门" width="105">
            <template #default="{ row }">{{ deptNameOf(row.deptId) }}</template>
          </el-table-column>
          <el-table-column label="关联客户" width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ partnerNameOf(row.partnerId) }}</template>
          </el-table-column>
          <el-table-column label="起止日期" width="190" align="center">
            <template #default="{ row }">{{ row.startDate || '-' }} ~ {{ row.endDate || '-' }}</template>
          </el-table-column>
          <el-table-column label="预算金额" width="110" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.budgetAmount || 0).toFixed(2) }}</span></template>
          </el-table-column>
          <el-table-column label="项目进度" width="100" align="center">
            <template #default="{ row }">{{ PROGRESS_MAP[row.progressStatus] || '进行中' }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="项目备注" min-width="150" show-overflow-tooltip />
          <el-table-column label="是否停用" width="95" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status !== 'DISABLED' ? 'success' : 'info'">
                {{ row.status !== 'DISABLED' ? '否（启用）' : '是（停用）' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" align="center" fixed="right">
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

    <el-dialog v-model="dlg" :title="form.id ? '编辑项目' : '新增项目'" width="640px">
      <el-form :model="form" label-width="100px" class="two-col-form">
        <el-form-item v-if="archiveCodeMode !== 'MINIMAL'" label="项目编码">
          <el-input v-model="form.projectCode" :disabled="archiveCodeMode !== 'MANUAL'" :placeholder="archiveCodeMode === 'MANUAL' ? '请输入项目编码' : ''" />
        </el-form-item>
        <el-form-item label="项目名称" required><el-input v-model="form.projectName" /></el-form-item>
        <el-form-item label="项目分类"><el-input v-model="form.categoryName" placeholder="00 未分类 / 工程项目 / 研发项目" /></el-form-item>
        <el-form-item label="项目进度">
          <el-select v-model="form.progressStatus" style="width: 100%">
            <el-option label="规划中" value="PLANNING" />
            <el-option label="进行中" value="IN_PROGRESS" />
            <el-option label="已完成" value="COMPLETED" />
            <el-option label="已暂停" value="PAUSED" />
          </el-select>
        </el-form-item>
        <el-form-item label="项目负责人">
          <el-select v-model="form.managerId" clearable filterable style="width: 100%">
            <el-option v-for="e in employees" :key="e.id" :label="e.empName" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属部门">
          <el-select v-model="form.deptId" clearable style="width: 100%">
            <el-option v-for="d in depts" :key="d.id" :label="d.deptName" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="关联客户">
          <el-select v-model="form.partnerId" clearable filterable style="width: 100%">
            <el-option v-for="p in partners" :key="p.id" :label="`${p.partnerCode} ${p.partnerName}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="预算金额">
          <el-input-number v-model="form.budgetAmount" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="开始日期">
          <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="预计结束">
          <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="项目备注" style="grid-column: 1 / -1"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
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

defineOptions({ name: 'ProjectsView' })

const PROGRESS_MAP: Record<string, string> = {
  PLANNING: '规划中', IN_PROGRESS: '进行中', COMPLETED: '已完成', PAUSED: '已暂停'
}

const loading = ref(false)
const rows = ref<any[]>([])
const employees = ref<any[]>([])
const depts = ref<any[]>([])
const partners = ref<any[]>([])
const activeCategory = ref('ALL')
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)
const form = reactive<any>({
  id: null, projectCode: '', projectName: '', categoryName: '00 未分类', managerId: null, deptId: null,
  partnerId: null, startDate: null, endDate: null, budgetAmount: 0, progressStatus: 'IN_PROGRESS',
  remark: '', status: 'ENABLED'
})

function empNameOf(id?: number) {
  return employees.value.find((e) => e.id === id)?.empName || '-'
}
function deptNameOf(id?: number) {
  return depts.value.find((d) => d.id === id)?.deptName || '-'
}
function partnerNameOf(id?: number) {
  return partners.value.find((p) => p.id === id)?.partnerName || '-'
}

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
      String(r.projectCode || '').toLowerCase().includes(kw) ||
      String(r.projectName || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const [pRes, eRes, dRes, cRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/projects', { params: { includeDisabled: true } }),
      http.get<ApiResponse<any[]>>('/employees'),
      http.get<ApiResponse<any[]>>('/departments'),
      http.get<ApiResponse<any>>('/partners', { params: { role: 'CUSTOMER', page: 1, size: 300 } })
    ])
    rows.value = pRes.data.data || []
    employees.value = eRes.data.data || []
    depts.value = dRes.data.data || []
    partners.value = cRes.data.data?.items || []
  } finally {
    loading.value = false
  }
}

const archiveCodeMode = ref('AUTO')

async function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? { ...row, budgetAmount: Number(row.budgetAmount || 0), progressStatus: row.progressStatus || 'IN_PROGRESS' }
      : {
          id: null, projectCode: '', projectName: '', categoryName: '00 未分类', managerId: null, deptId: null,
          partnerId: null, startDate: null, endDate: null, budgetAmount: 0, progressStatus: 'IN_PROGRESS',
          remark: '', status: 'ENABLED'
        }
  )
  dlg.value = true
  archiveCodeMode.value = await applyArchiveCode(form, 'projectCode', 'PROJECT', !row)
}

async function save() {
  if (!form.projectName?.trim()) return ElMessage.warning('请输入项目名称')
  if (form.id) await http.put(`/projects/${form.id}`, form)
  else await http.post('/projects', form)
  ElMessage.success('项目已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/projects/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.sub-cnt { font-size: 13px; color: #6b7280; }
.two-col-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
</style>
