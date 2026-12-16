<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">供应商</div>
      <div class="hsy-toolbar-right">
        <el-button type="primary" size="small" @click="openDialog()">新增供应商</el-button>
      </div>
    </div>

    <div class="hsy-split">
      <!-- 左侧供应商分类树 -->
      <aside class="hsy-left-tree">
        <div class="hsy-tree-head"><span>供应商分类</span></div>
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

      <!-- 右侧供应商列表 -->
      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-radio-group v-model="roleFilter" size="small" @change="load">
              <el-radio-button value="SUPPLIER">供应商</el-radio-button>
              <el-radio-button value="BOTH">客户/供应商</el-radio-button>
            </el-radio-group>
            <el-input
              v-model="keyword"
              clearable
              size="small"
              placeholder="编码 / 名称 / 简称 / 助记码 / 联系人 / 电话"
              style="width: 260px"
              @keyup.enter="load"
            />
            <el-checkbox v-model="showDisabled" size="small">显示停用供应商</el-checkbox>
            <el-button size="small" @click="load">查询</el-button>
          </div>
          <span class="sub-cnt">共 {{ filteredRows.length }} 家供应商</span>
        </div>

        <el-table :data="filteredRows" border stripe>
          <el-table-column prop="partnerCode" label="供应商编码" width="120" />
          <el-table-column prop="partnerName" label="供应商名称" min-width="180" show-overflow-tooltip />
          <el-table-column prop="shortName" label="简称" width="100" show-overflow-tooltip>
            <template #default="{ row }">{{ row.shortName || '-' }}</template>
          </el-table-column>
          <el-table-column label="供应商分类" width="110">
            <template #default="{ row }">{{ row.categoryName || '00 未分类' }}</template>
          </el-table-column>
          <el-table-column label="所属地区" width="105" show-overflow-tooltip>
            <template #default="{ row }">{{ regionNameOf(row.regionCode) }}</template>
          </el-table-column>
          <el-table-column label="分管部门" width="105">
            <template #default="{ row }">{{ deptNameOf(row.deptId) }}</template>
          </el-table-column>
          <el-table-column label="分管人员" width="95">
            <template #default="{ row }">{{ empNameOf(row.salesmanId) }}</template>
          </el-table-column>
          <el-table-column label="采购折扣%" width="90" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.discountRate ?? 100).toFixed(1) }}%</span></template>
          </el-table-column>
          <el-table-column label="税率%" width="75" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.taxRate || 0).toFixed(0) }}%</span></template>
          </el-table-column>
          <el-table-column label="收付款条件" width="105">
            <template #default="{ row }">{{ row.paymentTermEnum || '月结30天' }}</template>
          </el-table-column>
          <el-table-column label="账期(天)" width="80" align="right">
            <template #default="{ row }"><span class="num">{{ row.creditDays || 0 }}</span></template>
          </el-table-column>
          <el-table-column label="主联系人" width="155" show-overflow-tooltip>
            <template #default="{ row }">{{ row.contactName || '-' }} {{ row.contactMobile || '' }}</template>
          </el-table-column>
          <el-table-column label="开户银行" width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ row.bankName || '-' }}</template>
          </el-table-column>
          <el-table-column label="纳税人识别号" width="150" show-overflow-tooltip>
            <template #default="{ row }">{{ row.taxNo || '-' }}</template>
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

    <el-dialog v-model="dlg" :title="form.id ? '编辑供应商' : '新增供应商'" width="800px" top="5vh">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="基本信息" name="basic">
          <el-form :model="form" label-width="110px" class="two-col-form">
            <el-form-item v-if="archiveCodeMode !== 'MINIMAL'" label="供应商编码">
              <el-input v-model="form.partnerCode" :disabled="archiveCodeMode !== 'MANUAL'" :placeholder="archiveCodeMode === 'MANUAL' ? '请输入供应商编码' : ''" />
            </el-form-item>
            <el-form-item label="供应商名称" required><el-input v-model="form.partnerName" /></el-form-item>
            <el-form-item label="供应商简称"><el-input v-model="form.shortName" /></el-form-item>
            <el-form-item label="助记码"><el-input v-model="form.mnemonicCode" placeholder="拼音首字母" /></el-form-item>
            <el-form-item label="单位角色">
              <el-select v-model="form.partnerRole" style="width: 100%">
                <el-option label="供应商" value="SUPPLIER" />
                <el-option label="客户/供应商" value="BOTH" />
              </el-select>
            </el-form-item>
            <el-form-item label="供应商分类"><el-input v-model="form.categoryName" placeholder="00 未分类 / 品牌直供" /></el-form-item>
            <el-form-item label="所属地区">
              <el-select v-model="form.regionCode" clearable filterable style="width: 100%">
                <el-option v-for="r in regions" :key="r.id" :label="`${r.regionCode} ${r.regionName}`" :value="r.regionCode" />
              </el-select>
            </el-form-item>
            <el-form-item label="供应商等级">
              <el-select v-model="form.customerLevelEnum" clearable allow-create filterable style="width: 100%">
                <el-option label="战略核心供应商" value="战略核心供应商" />
                <el-option label="优选供应商" value="优选供应商" />
                <el-option label="常规供应商" value="常规供应商" />
              </el-select>
            </el-form-item>
            <el-form-item label="分管部门">
              <el-select v-model="form.deptId" clearable style="width: 100%">
                <el-option v-for="d in depts" :key="d.id" :label="d.deptName" :value="d.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="分管采购员">
              <el-select v-model="form.salesmanId" clearable filterable style="width: 100%">
                <el-option v-for="e in employees" :key="e.id" :label="e.empName" :value="e.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="备注" style="grid-column: 1 / -1">
              <el-input v-model="form.remark" type="textarea" :rows="2" />
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="采购与结算" name="purchase">
          <el-form :model="form" label-width="115px" class="two-col-form">
            <el-form-item label="采购折扣(%)">
              <el-input-number v-model="form.discountRate" :min="0" :max="100" :precision="2" style="width: 100%" />
            </el-form-item>
            <el-form-item label="默认税率(%)">
              <el-input-number v-model="form.taxRate" :min="0" :max="100" :precision="2" style="width: 100%" />
            </el-form-item>
            <el-form-item label="收付款条件">
              <el-select v-model="form.paymentTermEnum" style="width: 100%">
                <el-option label="现结" value="现结" />
                <el-option label="月结30天" value="月结30天" />
                <el-option label="月结60天" value="月结60天" />
                <el-option label="货到付款" value="货到付款" />
                <el-option label="预付全款" value="预付全款" />
              </el-select>
            </el-form-item>
            <el-form-item label="账期天数">
              <el-input-number v-model="form.creditDays" :min="0" :precision="0" style="width: 100%" />
            </el-form-item>
            <el-form-item label="授信额度">
              <el-input-number v-model="form.creditLimit" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
            <el-form-item label="默认入库仓库">
              <el-select v-model="form.defaultWarehouseId" clearable style="width: 100%">
                <el-option v-for="w in warehouses" :key="w.id" :label="w.warehouseName" :value="w.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="默认结算方式">
              <el-select v-model="form.defaultSettlementMethodId" clearable style="width: 100%">
                <el-option v-for="m in methods" :key="m.id" :label="`${m.methodCode} ${m.methodName}`" :value="m.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="默认付款账号">
              <el-select v-model="form.defaultAccountId" clearable style="width: 100%">
                <el-option v-for="a in accounts" :key="a.id" :label="`${a.accountCode} ${a.accountName}`" :value="a.id" />
              </el-select>
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="联系信息" name="contact">
          <el-form :model="form" label-width="110px" class="two-col-form">
            <el-form-item label="主联系人"><el-input v-model="form.contactName" /></el-form-item>
            <el-form-item label="联系人手机"><el-input v-model="form.contactMobile" /></el-form-item>
            <el-form-item label="固定电话"><el-input v-model="form.contactPhone" /></el-form-item>
            <el-form-item label="电子邮箱"><el-input v-model="form.email" /></el-form-item>
            <el-form-item label="微信 / QQ"><el-input v-model="form.wechatNo" /></el-form-item>
            <el-form-item label="位置经度"><el-input v-model="form.longitude" /></el-form-item>
            <el-form-item label="位置纬度"><el-input v-model="form.latitude" /></el-form-item>
            <el-form-item label="联系地址" style="grid-column: 1 / -1"><el-input v-model="form.address" /></el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="开票与收款" name="invoice">
          <el-form :model="form" label-width="110px" class="two-col-form">
            <el-form-item label="发票类型">
              <el-select v-model="form.invoiceType" style="width: 100%">
                <el-option label="不开发票" value="NONE" />
                <el-option label="增值税普通发票" value="NORMAL" />
                <el-option label="增值税专用发票" value="SPECIAL" />
              </el-select>
            </el-form-item>
            <el-form-item label="开票抬头"><el-input v-model="form.invoiceTitle" /></el-form-item>
            <el-form-item label="纳税人识别号"><el-input v-model="form.taxNo" /></el-form-item>
            <el-form-item label="开户银行"><el-input v-model="form.bankName" /></el-form-item>
            <el-form-item label="收款银行账号"><el-input v-model="form.bankAccountNo" /></el-form-item>
            <el-form-item label="开票电话"><el-input v-model="form.invoicePhone" /></el-form-item>
            <el-form-item label="开票地址" style="grid-column: 1 / -1"><el-input v-model="form.invoiceAddress" /></el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane v-if="customFields.length > 0" label="自定义属性" name="custom">
          <el-form label-width="110px" class="two-col-form">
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
          </el-form>
        </el-tab-pane>
      </el-tabs>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onActivated, onMounted, reactive, ref } from 'vue'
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

defineOptions({ name: 'SuppliersView' })

const {
  fields: customFields,
  listFields: customListFields,
  enumMap: customEnumMap,
  load: loadCustomFields,
  applyDefaults: applyCustomDefaults,
  validate: validateCustomFields,
  formatCell: formatCustomCell
} = useCustomFields('SUPPLIER')
const extForm = reactive<Record<string, any>>({})

const loading = ref(false)
const rows = ref<any[]>([])
const warehouses = ref<any[]>([])
const depts = ref<any[]>([])
const employees = ref<any[]>([])
const regions = ref<any[]>([])
const methods = ref<any[]>([])
const accounts = ref<any[]>([])
const roleFilter = ref('SUPPLIER')
const activeCategory = ref('ALL')
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)
const activeTab = ref('basic')

const form = reactive<any>({})
const archiveCodeMode = ref('AUTO')

const categories = computed(() => {
  const set = new Set<string>(['00 未分类'])
  rows.value.forEach((r) => set.add(r.categoryName || '00 未分类'))
  return ['ALL', ...Array.from(set)]
})

const filteredRows = computed(() =>
  rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (activeCategory.value !== 'ALL' && (r.categoryName || '00 未分类') !== activeCategory.value) return false
    return true
  })
)

function deptNameOf(id?: number) {
  return depts.value.find((d) => d.id === id)?.deptName || '总部'
}
function empNameOf(id?: number) {
  return employees.value.find((e) => e.id === id)?.empName || '-'
}
function regionNameOf(code?: string) {
  if (!code) return '-'
  return regions.value.find((r) => r.regionCode === code)?.regionName || code
}

async function load() {
  loading.value = true
  try {
    const [pRes, wRes, dRes, eRes, rRes, mRes, aRes] = await Promise.all([
      http.get<ApiResponse<any>>('/partners', {
        params: { role: roleFilter.value, keyword: keyword.value || undefined, page: 1, size: 500 }
      }),
      http.get<ApiResponse<any[]>>('/warehouses', { params: { includeDisabled: false } }),
      http.get<ApiResponse<any[]>>('/departments'),
      http.get<ApiResponse<any[]>>('/employees'),
      http.get<ApiResponse<any[]>>('/regions'),
      http.get<ApiResponse<any[]>>('/settlement-methods'),
      http.get<ApiResponse<any[]>>('/accounts', { params: { includeDisabled: false } })
    ])
    rows.value = pRes.data.data?.items || []
    warehouses.value = wRes.data.data || []
    depts.value = dRes.data.data || []
    employees.value = eRes.data.data || []
    regions.value = rRes.data.data || []
    methods.value = mRes.data.data || []
    accounts.value = aRes.data.data || []
  } finally {
    loading.value = false
  }
}

function defaultForm() {
  return {
    id: null, partnerCode: '', partnerName: '', shortName: '', mnemonicCode: '',
    partnerRole: 'SUPPLIER', categoryName: '00 未分类', regionCode: '', customerLevelEnum: '',
    deptId: null, salesmanId: null, discountRate: 100, taxRate: 0,
    paymentTermEnum: '月结30天', creditDays: 30, creditLimit: 0, defaultWarehouseId: null,
    defaultSettlementMethodId: null, defaultAccountId: null,
    contactName: '', contactMobile: '', contactPhone: '', email: '', wechatNo: '',
    address: '', longitude: '', latitude: '',
    invoiceType: 'SPECIAL', invoiceTitle: '', taxNo: '', bankName: '', bankAccountNo: '',
    invoicePhone: '', invoiceAddress: '', remark: '', status: 'ENABLED', version: null
  }
}

async function openDialog(row?: any, presetCode?: string) {
  activeTab.value = 'basic'
  Object.assign(
    form,
    row
      ? {
          ...defaultForm(),
          ...row,
          discountRate: Number(row.discountRate ?? 100),
          taxRate: Number(row.taxRate ?? 0),
          creditDays: Number(row.creditDays ?? 0),
          creditLimit: Number(row.creditLimit ?? 0)
        }
      : defaultForm()
  )
  Object.keys(extForm).forEach((k) => delete extForm[k])
  if (row?.extJson) Object.assign(extForm, parseExtJson(row.extJson))
  applyCustomDefaults(extForm)
  dlg.value = true
  if (!row && presetCode) {
    form.partnerCode = presetCode
    archiveCodeMode.value = await applyArchiveCode(form, 'partnerCode', 'SUPPLIER', false)
  } else {
    archiveCodeMode.value = await applyArchiveCode(form, 'partnerCode', 'SUPPLIER', !row)
  }
}

async function save() {
  if (!form.partnerName?.trim()) return ElMessage.warning('请输入供应商名称')
  const cfErr = validateCustomFields(extForm)
  if (cfErr) return ElMessage.warning(cfErr)
  const payload = { ...form, extJson: stringifyExtJson(extForm) }
  if (form.id) await http.put(`/partners/${form.id}`, payload)
  else await http.post('/partners', payload)
  ElMessage.success('供应商已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/partners/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用供应商' : '已启用供应商')
  await load()
}

async function consumeDraft() {
  const key = 'syt-archive-draft:/base/suppliers'
  const raw = sessionStorage.getItem(key)
  if (!raw) return
  sessionStorage.removeItem(key)
  let draft: Record<string, string> = {}
  try {
    draft = JSON.parse(raw)
  } catch {
    return
  }
  await openDialog(undefined, draft.partnerCode || undefined)
  Object.assign(form, {
    partnerCode: draft.partnerCode || form.partnerCode,
    partnerName: draft.partnerName || '',
    categoryName: draft.categoryName || '00 未分类',
    contactName: draft.contactName || '',
    contactMobile: draft.contactMobile || '',
    address: draft.address || '',
    bankName: draft.bankName || '',
    bankAccountNo: draft.bankAccountNo || '',
    taxNo: draft.taxNo || ''
  })
}

onActivated(consumeDraft)

onMounted(async () => {
  await Promise.all([loadCustomFields(), load()])
  consumeDraft()
})
</script>

<style scoped>
.sub-cnt { font-size: 13px; color: #6b7280; }
.two-col-form { display: grid; grid-template-columns: 1fr 1fr; gap: 0 14px; }
</style>
