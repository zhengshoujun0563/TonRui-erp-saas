<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">部门员工</div>
      <div class="hsy-toolbar-right">
        <el-button size="small" @click="openDeptDialog()">新增部门</el-button>
        <el-button type="primary" size="small" @click="openEmpDialog()">新增员工</el-button>
      </div>
    </div>

    <div class="hsy-split">
      <!-- 左侧部门树 -->
      <aside class="hsy-left-tree">
        <div class="hsy-tree-head">
          <span>部门列表</span>
          <el-button link type="primary" size="small" @click="openDeptDialog()">+新增</el-button>
        </div>
        <div class="hsy-tree-item" :class="{ active: activeDeptId === null }" @click="activeDeptId = null">
          <span>全部部门</span>
          <span class="cnt">{{ employees.length }}</span>
        </div>
        <div
          v-for="d in depts"
          :key="d.id"
          class="hsy-tree-item"
          :class="{ active: activeDeptId === d.id }"
          @click="activeDeptId = d.id"
        >
          <span>{{ d.deptCode }} {{ d.deptName }}</span>
          <el-button link size="small" @click.stop="openDeptDialog(d)">编</el-button>
        </div>
      </aside>

      <!-- 右侧员工列表 -->
      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input v-model="keyword" clearable size="small" placeholder="编码 / 姓名 / 手机 / 职位 / 邮箱" style="width: 260px" />
            <el-checkbox v-model="showDisabled" size="small">显示离职/停用员工</el-checkbox>
          </div>
          <span class="sub-cnt">共 {{ filteredEmployees.length }} 人</span>
        </div>

        <el-table :data="filteredEmployees" border stripe>
          <el-table-column label="头像" width="56" align="center">
            <template #default="{ row }">
              <div class="emp-avatar">{{ (row.empName || '员').slice(0, 1) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="姓名 / 编码" min-width="140">
            <template #default="{ row }">
              <div class="cell-main">{{ row.empName }}</div>
              <div class="cell-sub">{{ row.empCode }}</div>
            </template>
          </el-table-column>
          <el-table-column label="性别" width="65" align="center">
            <template #default="{ row }">{{ GENDER_MAP[row.gender] || '-' }}</template>
          </el-table-column>
          <el-table-column label="部门 / 职位" min-width="150">
            <template #default="{ row }">
              <div class="cell-main">{{ deptNameOf(row.deptId) }}</div>
              <div class="cell-sub">{{ row.position || '-' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="mobile" label="手机" width="125">
            <template #default="{ row }">{{ row.mobile || '-' }}</template>
          </el-table-column>
          <el-table-column prop="email" label="邮箱" width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.email || '-' }}</template>
          </el-table-column>
          <el-table-column label="业务员" width="75" align="center">
            <template #default="{ row }">{{ row.isSalesman ? '是' : '否' }}</template>
          </el-table-column>
          <el-table-column label="默认仓库" width="105" show-overflow-tooltip>
            <template #default="{ row }">{{ warehouseNameOf(row.defaultWarehouseId) }}</template>
          </el-table-column>
          <el-table-column label="入职日期" width="105" align="center">
            <template #default="{ row }">{{ row.hireDate || '-' }}</template>
          </el-table-column>
          <el-table-column label="是否授权" width="90" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.isAuthorized ? 'success' : 'info'" effect="plain">
                {{ row.isAuthorized ? '已授权' : '未授权' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="用户类型" width="105" align="center">
            <template #default="{ row }">{{ row.userType || '标准用户' }}</template>
          </el-table-column>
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
                {{ row.status !== 'DISABLED' ? '在职' : '离职' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="125" fixed="right" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEmpDialog(row)">编辑</el-button>
              <el-button link :type="row.status !== 'DISABLED' ? 'warning' : 'success'" @click="toggleEmp(row)">
                {{ row.status !== 'DISABLED' ? '离职' : '复职' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <!-- 新增/编辑部门 -->
    <el-dialog v-model="deptDlg" :title="deptForm.id ? '编辑部门' : '新增部门'" width="480px">
      <el-form :model="deptForm" label-width="95px">
        <el-form-item label="部门编码"><el-input v-model="deptForm.deptCode" placeholder="留空自动编号" /></el-form-item>
        <el-form-item label="部门名称" required><el-input v-model="deptForm.deptName" /></el-form-item>
        <el-form-item label="上级部门">
          <el-select v-model="deptForm.parentId" clearable style="width: 100%" placeholder="顶级部门">
            <el-option :value="0" label="顶级部门" />
            <el-option v-for="d in depts.filter((x) => x.id !== deptForm.id)" :key="d.id" :label="`${d.deptCode} ${d.deptName}`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="部门负责人">
          <el-select v-model="deptForm.managerEmpId" clearable filterable style="width: 100%" placeholder="选择负责人">
            <el-option v-for="e in employees" :key="e.id" :label="`${e.empCode} ${e.empName}`" :value="e.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="部门备注"><el-input v-model="deptForm.remark" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="deptForm.status" active-value="ENABLED" inactive-value="DISABLED" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deptDlg = false">取消</el-button>
        <el-button type="primary" @click="saveDept">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增/编辑员工 -->
    <el-dialog v-model="empDlg" :title="empForm.id ? '编辑员工' : '新增员工'" width="720px" top="5vh">
      <el-form :model="empForm" label-width="100px" class="two-col-form">
        <el-form-item v-if="archiveCodeMode !== 'MINIMAL'" label="员工编码">
          <el-input v-model="empForm.empCode" :disabled="archiveCodeMode !== 'MANUAL'" :placeholder="archiveCodeMode === 'MANUAL' ? '请输入员工编码' : ''" />
        </el-form-item>
        <el-form-item label="员工姓名" required><el-input v-model="empForm.empName" /></el-form-item>
        <el-form-item label="性别">
          <el-select v-model="empForm.gender" style="width: 100%">
            <el-option label="男" value="MALE" />
            <el-option label="女" value="FEMALE" />
            <el-option label="未知" value="UNKNOWN" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属部门" required>
          <el-select v-model="empForm.deptId" style="width: 100%">
            <el-option v-for="d in depts" :key="d.id" :label="`${d.deptCode} ${d.deptName}`" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="职位"><el-input v-model="empForm.position" placeholder="如：销售经理 / 库管 / 财务" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="empForm.mobile" /></el-form-item>
        <el-form-item label="固定电话"><el-input v-model="empForm.phone" /></el-form-item>
        <el-form-item label="电子邮箱"><el-input v-model="empForm.email" /></el-form-item>
        <el-form-item label="微信号"><el-input v-model="empForm.wechatNo" /></el-form-item>
        <el-form-item label="身份证号"><el-input v-model="empForm.idCardNo" /></el-form-item>
        <el-form-item label="入职日期">
          <el-date-picker v-model="empForm.hireDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="离职日期">
          <el-date-picker v-model="empForm.leaveDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="默认仓库">
          <el-select v-model="empForm.defaultWarehouseId" clearable style="width: 100%" placeholder="选择默认管辖仓库">
            <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="用户类型">
          <el-select v-model="empForm.userType" style="width: 100%">
            <el-option label="标准用户" value="标准用户" />
            <el-option label="普通员工" value="普通员工" />
            <el-option label="系统管理员" value="系统管理员" />
            <el-option label="销售业务员" value="销售业务员" />
            <el-option label="仓管员" value="仓管员" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否业务员"><el-switch v-model="empForm.isSalesman" /></el-form-item>
        <el-form-item label="是否授权登录"><el-switch v-model="empForm.isAuthorized" /></el-form-item>
        <el-form-item label="在职状态">
          <el-radio-group v-model="empForm.status">
            <el-radio value="ENABLED">在职</el-radio>
            <el-radio value="DISABLED">离职</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" style="grid-column: 1 / -1">
          <el-input v-model="empForm.remark" type="textarea" :rows="2" />
        </el-form-item>

        <template v-if="customFields.length > 0">
          <el-divider content-position="left" style="grid-column: 1 / -1; margin: 4px 0 12px">自定义扩展属性</el-divider>
          <el-form-item
            v-for="cf in customFields"
            :key="cf.fieldKey"
            :label="cf.fieldLabel"
            :required="cf.required"
          >
            <DynamicFieldInput
              v-model="extForm[cf.fieldKey]"
              :field="toDynamicField(cf)"
              :enum-map="customEnumMap"
            />
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <el-button @click="empDlg = false">取消</el-button>
        <el-button type="primary" @click="saveEmp">保存</el-button>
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

defineOptions({ name: 'EmployeesView' })

const {
  fields: customFields,
  listFields: customListFields,
  enumMap: customEnumMap,
  load: loadCustomFields,
  applyDefaults: applyCustomDefaults,
  validate: validateCustomFields,
  formatCell: formatCustomCell
} = useCustomFields('EMPLOYEE')
const extForm = reactive<Record<string, any>>({})

const GENDER_MAP: Record<string, string> = { MALE: '男', FEMALE: '女', UNKNOWN: '—' }

const loading = ref(false)
const depts = ref<any[]>([])
const employees = ref<any[]>([])
const warehouses = ref<any[]>([])
const activeDeptId = ref<number | null>(null)
const keyword = ref('')
const showDisabled = ref(false)

const deptDlg = ref(false)
const deptForm = reactive<any>({ id: null, deptCode: '', deptName: '', parentId: 0, managerEmpId: null, remark: '', status: 'ENABLED' })

const empDlg = ref(false)
const empForm = reactive<any>({})

function deptNameOf(id?: number) {
  return depts.value.find((d) => d.id === id)?.deptName || '总部'
}
function warehouseNameOf(id?: number) {
  return warehouses.value.find((w) => w.id === id)?.warehouseName || '-'
}

const filteredEmployees = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return employees.value.filter((e) => {
    if (!showDisabled.value && e.status === 'DISABLED') return false
    if (activeDeptId.value !== null && e.deptId !== activeDeptId.value) return false
    if (!kw) return true
    return (
      String(e.empName || '').toLowerCase().includes(kw) ||
      String(e.empCode || '').toLowerCase().includes(kw) ||
      String(e.mobile || '').toLowerCase().includes(kw) ||
      String(e.position || '').toLowerCase().includes(kw) ||
      String(e.email || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const [dRes, eRes, wRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/departments'),
      http.get<ApiResponse<any[]>>('/employees'),
      http.get<ApiResponse<any[]>>('/warehouses', { params: { includeDisabled: false } })
    ])
    depts.value = dRes.data.data || []
    employees.value = eRes.data.data || []
    warehouses.value = wRes.data.data || []
  } finally {
    loading.value = false
  }
}

function openDeptDialog(row?: any) {
  Object.assign(
    deptForm,
    row
      ? { ...row, status: row.status === 'DISABLED' ? 'DISABLED' : 'ENABLED' }
      : { id: null, deptCode: '', deptName: '', parentId: 0, managerEmpId: null, remark: '', status: 'ENABLED' }
  )
  deptDlg.value = true
}

async function saveDept() {
  if (!deptForm.deptName?.trim()) return ElMessage.warning('请输入部门名称')
  if (deptForm.id) await http.put(`/departments/${deptForm.id}`, deptForm)
  else await http.post('/departments', deptForm)
  ElMessage.success('部门已保存')
  deptDlg.value = false
  await load()
}

function defaultEmpForm() {
  return {
    id: null, empCode: '', empName: '', gender: 'UNKNOWN',
    deptId: activeDeptId.value ?? depts.value[0]?.id ?? null,
    position: '', mobile: '', phone: '', email: '', idCardNo: '', wechatNo: '',
    hireDate: null, leaveDate: null, defaultWarehouseId: null,
    isSalesman: true, userType: '标准用户', isAuthorized: false, remark: '', status: 'ENABLED'
  }
}

const archiveCodeMode = ref('AUTO')

async function openEmpDialog(row?: any) {
  Object.assign(
    empForm,
    row
      ? {
          ...defaultEmpForm(),
          ...row,
          isSalesman: Boolean(row.isSalesman),
          isAuthorized: Boolean(row.isAuthorized),
          status: row.status === 'DISABLED' ? 'DISABLED' : 'ENABLED'
        }
      : defaultEmpForm()
  )
  Object.keys(extForm).forEach((k) => delete extForm[k])
  if (row?.extJson) Object.assign(extForm, parseExtJson(row.extJson))
  applyCustomDefaults(extForm)
  empDlg.value = true
  archiveCodeMode.value = await applyArchiveCode(empForm, 'empCode', 'EMPLOYEE', !row)
}

async function saveEmp() {
  if (!empForm.empName?.trim()) return ElMessage.warning('请输入员工姓名')
  const cfErr = validateCustomFields(extForm)
  if (cfErr) return ElMessage.warning(cfErr)
  const payload = { ...empForm, extJson: stringifyExtJson(extForm) }
  if (empForm.id) await http.put(`/employees/${empForm.id}`, payload)
  else await http.post('/employees', payload)
  ElMessage.success('员工已保存')
  empDlg.value = false
  await load()
}

async function toggleEmp(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/employees/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已置为离职' : '已复职')
  await load()
}

onMounted(async () => {
  await Promise.all([loadCustomFields(), load()])
})
</script>

<style scoped>
.emp-avatar {
  width: 28px; height: 28px; border-radius: 50%; margin: 0 auto;
  background: linear-gradient(135deg, #2b7fff, #1890ff); color: #fff;
  display: inline-flex; align-items: center; justify-content: center; font-weight: 700; font-size: 13.5px;
}
.cell-main { font-weight: 600; color: #1f2937; }
.cell-sub { font-size: 13px; color: #8c95a6; }
.cnt { font-size: 12px; color: #9ca3af; }
.sub-cnt { font-size: 13px; color: #6b7280; }
.two-col-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
</style>
