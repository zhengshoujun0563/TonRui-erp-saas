<template>
  <div class="page-stack">
    <section class="syt-card main-card">
      <el-tabs v-model="activeTab">
        <!-- 仓库档案 -->
        <el-tab-pane label="仓库档案" name="warehouses">
          <div class="tab-bar">
            <span class="tab-tip">管理实体仓库与默认仓，库存余额按仓库 × 商品实时独立核算</span>
            <el-button type="primary" size="small" @click="whDlg = true">+ 新增仓库</el-button>
          </div>
          <el-table :data="warehouses">
            <el-table-column prop="warehouseCode" label="仓库编码" width="140" />
            <el-table-column prop="warehouseName" label="仓库名称" min-width="180" />
            <el-table-column prop="address" label="地址" min-width="220">
              <template #default="{ row }">{{ row.address || '-' }}</template>
            </el-table-column>
            <el-table-column label="默认仓" width="100" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.isDefault" type="primary" size="small">默认</el-tag>
                <span v-else>-</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'" size="small">
                  {{ row.status === 'ENABLED' ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 结算账户 -->
        <el-tab-pane label="现金银行账户" name="accounts">
          <div class="tab-bar">
            <span class="tab-tip">用于现金银行期初建账、日常收付款与对账流水核算</span>
            <el-button type="primary" size="small" @click="accDlg = true">+ 新增结算账户</el-button>
          </div>
          <el-table :data="accounts">
            <el-table-column prop="accountCode" label="账户编码" width="140" />
            <el-table-column prop="accountName" label="账户名称" min-width="180" />
            <el-table-column prop="accountType" label="类型" width="110" />
            <el-table-column prop="bankName" label="开户行" min-width="160">
              <template #default="{ row }">{{ row.bankName || '-' }}</template>
            </el-table-column>
            <el-table-column prop="bankAccountNo" label="账号" min-width="180">
              <template #default="{ row }"><span class="num">{{ row.bankAccountNo || '-' }}</span></template>
            </el-table-column>
            <el-table-column label="状态" width="90" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 'ENABLED' ? 'success' : 'info'" size="small">
                  {{ row.status === 'ENABLED' ? '启用' : '停用' }}
                </el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 计量单位 & 商品分类 -->
        <el-tab-pane label="单位与商品分类" name="units">
          <div class="dual-grid">
            <div class="sub-panel">
              <div class="tab-bar">
                <strong>计量单位</strong>
                <el-button type="primary" size="small" @click="unitDlg = true">+ 新增单位</el-button>
              </div>
              <el-table :data="units" size="small">
                <el-table-column prop="unitName" label="单位名称" />
                <el-table-column prop="decimalScale" label="小数位数" width="110" align="center" />
                <el-table-column prop="status" label="状态" width="90" align="center" />
              </el-table>
            </div>
            <div class="sub-panel">
              <div class="tab-bar">
                <strong>商品分类</strong>
                <el-button type="primary" size="small" @click="catDlg = true">+ 新增分类</el-button>
              </div>
              <el-table :data="categories" size="small">
                <el-table-column prop="categoryCode" label="分类编码" width="120" />
                <el-table-column prop="categoryName" label="分类名称" />
              </el-table>
            </div>
          </div>
        </el-tab-pane>

        <!-- 部门 & 员工 -->
        <el-tab-pane label="部门与员工" name="org">
          <div class="dual-grid">
            <div class="sub-panel">
              <div class="tab-bar">
                <strong>企业部门</strong>
                <el-button type="primary" size="small" @click="deptDlg = true">+ 新增部门</el-button>
              </div>
              <el-table :data="departments" size="small">
                <el-table-column prop="deptCode" label="编码" width="110" />
                <el-table-column prop="deptName" label="部门名称" />
              </el-table>
            </div>
            <div class="sub-panel">
              <div class="tab-bar">
                <strong>员工 / 业务员档案</strong>
                <el-button type="primary" size="small" @click="empDlg = true">+ 新增员工</el-button>
              </div>
              <el-table :data="employees" size="small">
                <el-table-column prop="empCode" label="工号" width="100" />
                <el-table-column prop="empName" label="姓名" width="110" />
                <el-table-column prop="mobile" label="手机" />
                <el-table-column label="业务员" width="80" align="center">
                  <template #default="{ row }">
                    <el-tag :type="row.isSalesman ? 'success' : 'info'" size="small">{{ row.isSalesman ? '是' : '否' }}</el-tag>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>

    <!-- 新增仓库 -->
    <el-dialog v-model="whDlg" title="新增仓库" width="440px">
      <el-form :model="whForm" label-width="88px">
        <el-form-item label="仓库编码" required><el-input v-model="whForm.warehouseCode" placeholder="如 WH02" /></el-form-item>
        <el-form-item label="仓库名称" required><el-input v-model="whForm.warehouseName" placeholder="如 城南分仓" /></el-form-item>
        <el-form-item label="地址"><el-input v-model="whForm.address" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="whDlg = false">取消</el-button>
        <el-button type="primary" @click="createWarehouse">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增结算账户 -->
    <el-dialog v-model="accDlg" title="新增结算账户" width="460px">
      <el-form :model="accForm" label-width="88px">
        <el-form-item label="账户编码" required><el-input v-model="accForm.accountCode" placeholder="如 ACC-WX" /></el-form-item>
        <el-form-item label="账户名称" required><el-input v-model="accForm.accountName" placeholder="如 微信收款专户" /></el-form-item>
        <el-form-item label="账户类型" required>
          <el-select v-model="accForm.accountType" style="width: 100%">
            <el-option label="现金" value="CASH" />
            <el-option label="银行对公/对私" value="BANK" />
            <el-option label="微信" value="WECHAT" />
            <el-option label="支付宝" value="ALIPAY" />
          </el-select>
        </el-form-item>
        <el-form-item label="开户银行"><el-input v-model="accForm.bankName" /></el-form-item>
        <el-form-item label="银行账号"><el-input v-model="accForm.bankAccountNo" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="accDlg = false">取消</el-button>
        <el-button type="primary" @click="createAccount">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增单位 -->
    <el-dialog v-model="unitDlg" title="新增计量单位" width="400px">
      <el-form :model="unitForm" label-width="88px">
        <el-form-item label="单位名称" required><el-input v-model="unitForm.unitName" placeholder="如 盒/包/米" /></el-form-item>
        <el-form-item label="小数位数"><el-input-number v-model="unitForm.decimalScale" :min="0" :max="4" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="unitDlg = false">取消</el-button>
        <el-button type="primary" @click="createUnit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增分类 -->
    <el-dialog v-model="catDlg" title="新增商品分类" width="400px">
      <el-form :model="catForm" label-width="88px">
        <el-form-item label="分类编码" required><el-input v-model="catForm.categoryCode" placeholder="如 CAT02" /></el-form-item>
        <el-form-item label="分类名称" required><el-input v-model="catForm.categoryName" placeholder="如 饮料酒水" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="catDlg = false">取消</el-button>
        <el-button type="primary" @click="createCategory">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增部门 -->
    <el-dialog v-model="deptDlg" title="新增部门" width="400px">
      <el-form :model="deptForm" label-width="88px">
        <el-form-item label="部门编码" required><el-input v-model="deptForm.deptCode" placeholder="如 SALES01" /></el-form-item>
        <el-form-item label="部门名称" required><el-input v-model="deptForm.deptName" placeholder="如 华东销售部" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deptDlg = false">取消</el-button>
        <el-button type="primary" @click="createDepartment">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增员工 -->
    <el-dialog v-model="empDlg" title="新增员工" width="440px">
      <el-form :model="empForm" label-width="88px">
        <el-form-item label="工号" required><el-input v-model="empForm.empCode" placeholder="如 EMP002" /></el-form-item>
        <el-form-item label="姓名" required><el-input v-model="empForm.empName" /></el-form-item>
        <el-form-item label="所属部门" required>
          <el-select v-model="empForm.deptId" style="width: 100%">
            <el-option v-for="d in departments" :key="d.id" :label="d.deptName" :value="d.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号"><el-input v-model="empForm.mobile" /></el-form-item>
        <el-form-item label="是否业务员"><el-switch v-model="empForm.isSalesman" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="empDlg = false">取消</el-button>
        <el-button type="primary" @click="createEmployee">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../api/http'

const activeTab = ref('warehouses')
const warehouses = ref<any[]>([])
const accounts = ref<any[]>([])
const units = ref<any[]>([])
const categories = ref<any[]>([])
const departments = ref<any[]>([])
const employees = ref<any[]>([])

const whDlg = ref(false)
const accDlg = ref(false)
const unitDlg = ref(false)
const catDlg = ref(false)
const deptDlg = ref(false)
const empDlg = ref(false)

const whForm = reactive({ warehouseCode: '', warehouseName: '', address: '', isDefault: false })
const accForm = reactive({ accountCode: '', accountName: '', accountType: 'BANK', bankName: '', bankAccountNo: '' })
const unitForm = reactive({ unitName: '', decimalScale: 0 })
const catForm = reactive({ categoryCode: '', categoryName: '' })
const deptForm = reactive({ deptCode: '', deptName: '' })
const empForm = reactive({ empCode: '', empName: '', deptId: '', mobile: '', isSalesman: true })

async function loadAll() {
  const [w, a, u, c, d, e] = await Promise.all([
    http.get<ApiResponse<any[]>>('/warehouses', { params: { includeDisabled: true } }),
    http.get<ApiResponse<any[]>>('/accounts', { params: { includeDisabled: true } }),
    http.get<ApiResponse<any[]>>('/units', { params: { includeDisabled: true } }),
    http.get<ApiResponse<any[]>>('/sku-categories'),
    http.get<ApiResponse<any[]>>('/departments'),
    http.get<ApiResponse<any[]>>('/employees')
  ])
  warehouses.value = w.data.data
  accounts.value = a.data.data
  units.value = u.data.data
  categories.value = c.data.data
  departments.value = d.data.data
  employees.value = e.data.data
  if (!empForm.deptId && departments.value.length > 0) {
    empForm.deptId = departments.value[0].id
  }
}

async function createWarehouse() {
  await http.post('/warehouses', whForm)
  ElMessage.success('仓库已新增')
  whDlg.value = false
  Object.assign(whForm, { warehouseCode: '', warehouseName: '', address: '', isDefault: false })
  await loadAll()
}

async function createAccount() {
  await http.post('/accounts', accForm)
  ElMessage.success('结算账户已新增')
  accDlg.value = false
  Object.assign(accForm, { accountCode: '', accountName: '', accountType: 'BANK', bankName: '', bankAccountNo: '' })
  await loadAll()
}

async function createUnit() {
  await http.post('/units', unitForm)
  ElMessage.success('计量单位已新增')
  unitDlg.value = false
  Object.assign(unitForm, { unitName: '', decimalScale: 0 })
  await loadAll()
}

async function createCategory() {
  await http.post('/sku-categories', catForm)
  ElMessage.success('商品分类已新增')
  catDlg.value = false
  Object.assign(catForm, { categoryCode: '', categoryName: '' })
  await loadAll()
}

async function createDepartment() {
  await http.post('/departments', deptForm)
  ElMessage.success('部门已新增')
  deptDlg.value = false
  Object.assign(deptForm, { deptCode: '', deptName: '' })
  await loadAll()
}

async function createEmployee() {
  await http.post('/employees', empForm)
  ElMessage.success('员工已新增')
  empDlg.value = false
  Object.assign(empForm, { empCode: '', empName: '', mobile: '', isSalesman: true })
  await loadAll()
}

onMounted(loadAll)
</script>

<style scoped>
.page-stack { display: flex; flex-direction: column; gap: 16px; }
.main-card { padding: 18px 22px; }
.tab-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; }
.tab-tip { font-size: 13px; color: #64748b; }
.dual-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 18px; }
.sub-panel { padding: 14px; border-radius: 12px; background: #f8fafc; border: 1px solid #eef2f7; }
@media (max-width: 960px) { .dual-grid { grid-template-columns: 1fr; } }
</style>
