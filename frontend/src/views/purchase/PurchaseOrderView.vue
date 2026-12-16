<template>
  <div class="po-page" v-loading="loading">
    <template v-if="!showHistory">
      <div class="po-toolbar">
        <div class="po-title">
          <span>单据日期</span>
          <el-date-picker v-model="form.bizDate" type="date" value-format="YYYY-MM-DD" size="small" :disabled="readonly" />
          <span>单据编码</span>
          <el-input v-model="form.docNo" size="small" :placeholder="docCodingMode === 'MANUAL' ? '请输入单据编码' : ''" style="width: 180px" :disabled="readonly || !!form.id || docCodingMode !== 'MANUAL'" />
          <el-tag size="small" :type="statusTag">{{ statusText }}</el-tag>
        </div>
        <div class="po-actions">
          <el-button size="small" @click="openHistory">历史单据</el-button>
          <el-button v-if="form.id && (form.status === 'POSTED' || form.status === 'CLOSED')" size="small" @click="unpost">反审核</el-button>
        </div>
      </div>

      <div class="po-header">
        <label><i>*</i>业务类型</label>
        <el-select v-model="form.bizType" size="small" :disabled="readonly" @change="onBizType">
          <el-option label="普通采购" value="NORMAL" />
          <el-option v-if="directShipEnabled" label="直运采购" value="DIRECT" />
        </el-select>
        <label><i>*</i>供应商</label>
        <ArchiveRefer
          v-model="form.partnerId"
          title="供应商"
          add-title="新增供应商"
          more-path="/base/suppliers"
          code-type="SUPPLIER"
          code-key="partnerCode"
          :disabled="readonly"
          :columns="partnerColumns"
          :search-keys="['partnerCode', 'partnerName', 'contactName', 'contactMobile']"
          :create-fields="partnerFields"
          :fetcher="fetchSuppliers"
          :creator="createSupplier"
          :label-of="partnerLabel"
          @created="rememberPartner"
        />
        <label>业务员</label>
        <ArchiveRefer
          v-model="form.handlerId"
          title="业务员"
          add-title="新增业务员"
          code-type="EMPLOYEE"
          code-key="empCode"
          :disabled="readonly"
          :columns="empColumns"
          :search-keys="['empCode', 'empName', 'mobile']"
          :create-fields="empFields"
          :fetcher="fetchEmployees"
          :creator="createEmployee"
          :label-of="empLabel"
          @created="rememberEmployee"
        />
        <label>预计到货日期</label>
        <el-date-picker v-model="form.expectedDate" type="date" value-format="YYYY-MM-DD" size="small" placeholder="请输入" :disabled="readonly" />
        <label>备注</label>
        <el-input v-model="form.remark" size="small" placeholder="请输入" :disabled="readonly" />
        <label><i v-if="form.bizType !== 'DIRECT'">*</i>仓库</label>
        <ArchiveRefer
          v-model="form.warehouseId"
          title="仓库"
          add-title="新增仓库"
          code-type="WAREHOUSE"
          code-key="warehouseCode"
          :disabled="readonly || form.bizType === 'DIRECT'"
          :columns="warehouseColumns"
          :search-keys="['warehouseCode', 'warehouseName']"
          :create-fields="warehouseFields"
          :fetcher="fetchWarehouses"
          :creator="createWarehouse"
          :label-of="warehouseLabel"
          @created="rememberWarehouse"
        />
        <label>收货客户</label>
        <ArchiveRefer
          v-model="form.receivePartnerId"
          title="收货客户"
          add-title="新增客户"
          code-type="CUSTOMER"
          code-key="partnerCode"
          :disabled="readonly"
          :fallback="form.receiveCustomer"
          :columns="partnerColumns"
          :search-keys="['partnerCode', 'partnerName', 'contactName', 'contactMobile']"
          :create-fields="customerFields"
          :fetcher="fetchCustomers"
          :creator="createCustomer"
          :label-of="partnerLabel"
          @pick="onCustomer"
          @created="rememberPartner"
        />
        <label>物流公司</label>
        <ArchiveRefer
          v-model="form.logisticsId"
          title="物流公司"
          add-title="新增物流公司"
          :disabled="readonly"
          :fallback="form.logisticsName"
          :columns="logisticsColumns"
          :search-keys="['companyName', 'branchName', 'contactName', 'contactMobile']"
          :create-fields="logisticsFields"
          :fetcher="fetchLogistics"
          :creator="createLogistics"
          :label-of="logisticsLabel"
          @pick="onLogistics"
        />
        <label>客户地址</label>
        <el-input v-model="form.customerAddress" size="small" placeholder="请输入" :disabled="readonly" />
      </div>

      <vxe-table
        border
        size="small"
        height="420"
        class="po-grid"
        :data="form.lines"
        :edit-config="readonly ? undefined : { trigger: 'click', mode: 'cell' }"
        :keyboard-config="{ isArrow: true, isEnter: true, isTab: true, isEdit: true }"
        :mouse-config="{ selected: true }"
        show-footer
        :footer-method="footerMethod"
      >
        <vxe-column type="seq" title="#" width="46" />
        <vxe-column title="条码" width="120">
          <template #default="{ row }">{{ skuOf(row.skuId)?.skuCode || '' }}</template>
        </vxe-column>
        <vxe-column field="skuId" title="商品" min-width="220">
          <template #default="{ row }">
            <ArchiveRefer
              v-if="!readonly"
              :model-value="row.skuId"
              title="商品"
              add-title="新增商品"
              code-type="SKU"
              code-key="skuCode"
              :columns="skuColumns"
              :search-keys="['skuCode', 'skuName', 'spec', 'barcode']"
              :create-fields="skuFields"
              :fetcher="fetchSkus"
              :creator="createSku"
              :label-of="skuLabel"
              @pick="(sku) => assignSku(row, sku)"
            />
            <span v-else>{{ skuOf(row.skuId)?.skuName || '' }}</span>
          </template>
        </vxe-column>
        <vxe-column title="规格型号" width="120">
          <template #default="{ row }">{{ skuOf(row.skuId)?.spec || '' }}</template>
        </vxe-column>
        <vxe-column title="采购单位" width="100">
          <template #default="{ row }">{{ unitName(row.unitId) }}</template>
        </vxe-column>
        <vxe-column field="qty" title="数量" width="100" :edit-render="{}">
          <template #edit="{ row }"><el-input v-model="row.qty" size="small" /></template>
        </vxe-column>
        <vxe-column field="price" title="单价" width="100" :edit-render="{}">
          <template #edit="{ row }"><el-input v-model="row.price" size="small" /></template>
        </vxe-column>
        <vxe-column title="金额" width="110">
          <template #default="{ row }">{{ lineAmount(row) }}</template>
        </vxe-column>
        <vxe-column title="进货数量" width="100">
          <template #default="{ row }">{{ row.receivedQty || '' }}</template>
        </vxe-column>
        <vxe-column title="操作" width="70">
          <template #default="{ rowIndex }">
            <el-button v-if="!readonly" link type="danger" @click="removeLine(rowIndex)">删除</el-button>
          </template>
        </vxe-column>
      </vxe-table>

      <div class="po-footer">
        <div>商品种类：{{ skuCount }} 种</div>
        <div class="totals">
          <span>订单金额</span>
          <b>{{ totalAmount }}</b>
        </div>
        <div class="save-actions">
          <el-button @click="abandon">放弃</el-button>
          <el-button :disabled="readonly" :loading="saving" @click="save(false)">保存草稿</el-button>
          <el-button type="primary" :disabled="readonly" :loading="saving" @click="save(true)">保存</el-button>
        </div>
      </div>
    </template>

    <template v-else>
      <div class="po-toolbar">
        <div class="po-title"><b>采购订单历史</b></div>
        <div class="po-actions">
          <el-button size="small" type="primary" @click="startNew">新增</el-button>
          <el-button size="small" @click="loadHistory">刷新</el-button>
        </div>
      </div>
      <el-table :data="history" border size="small" @row-dblclick="openDoc">
        <el-table-column prop="bizDate" label="单据日期" width="120" />
        <el-table-column label="业务类型" width="110">
          <template #default="{ row }">{{ row.bizType === 'DIRECT' ? '直运采购' : '普通采购' }}</template>
        </el-table-column>
        <el-table-column prop="docNo" label="单据编号" width="180" />
        <el-table-column label="供应商" min-width="160">
          <template #default="{ row }">{{ partnerName(row.partnerId) }}</template>
        </el-table-column>
        <el-table-column label="业务员" width="120">
          <template #default="{ row }">{{ empName(row.handlerId) }}</template>
        </el-table-column>
        <el-table-column prop="totalAmount" label="订单金额" width="120" />
        <el-table-column label="单据状态" width="100">
          <template #default="{ row }">{{ statusLabel(row.status) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="80">
          <template #default="{ row }"><el-button link type="primary" @click="openDoc(row)">打开</el-button></template>
        </el-table-column>
      </el-table>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed, onActivated, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, newIdempotencyKey, type ApiResponse, type PageResult } from '../../api/http'
import ArchiveRefer from '../../components/ArchiveRefer.vue'

const loading = ref(false)
const saving = ref(false)
const showHistory = ref(false)
const partners = ref<any[]>([])
const warehouses = ref<any[]>([])
const employees = ref<any[]>([])
const skus = ref<any[]>([])
const units = ref<any[]>([])
const history = ref<any[]>([])
const directShipEnabled = ref(false)
const docCodingMode = ref('AUTO')
const partnerColumns = [{ key: 'partnerCode', label: '编码' }, { key: 'partnerName', label: '名称' }]
const empColumns = [{ key: 'empCode', label: '员工编码' }, { key: 'empName', label: '员工姓名' }]
const warehouseColumns = [{ key: 'warehouseCode', label: '仓库编码' }, { key: 'warehouseName', label: '仓库名称' }]
const logisticsColumns = [{ key: 'companyName', label: '物流公司' }, { key: 'branchName', label: '网点' }]
const skuColumns = [{ key: 'skuCode', label: '商品编码' }, { key: 'skuName', label: '商品名称' }, { key: 'spec', label: '规格型号' }]
const partnerFields = [
  { key: 'partnerCode', label: '供应商编码', placeholder: '留空按规则自动编号' },
  { key: 'partnerName', label: '供应商名称', required: true, placeholder: '请输入往来单位名称' },
  { key: 'categoryName', label: '供应商分类', defaultValue: '00 未分类' },
  { key: 'contactName', label: '联系人', placeholder: '请输入联系人' },
  { key: 'contactMobile', label: '电话号码', placeholder: '请输入电话号码' },
  { key: 'address', label: '到货地址', placeholder: '请输入详细地址' },
  { key: 'bankName', label: '开户银行', placeholder: '请输入开户银行' },
  { key: 'bankAccountNo', label: '银行账号', placeholder: '请输入银行账号' },
  { key: 'taxNo', label: '社会信用代码', placeholder: '请输入社会信用代码' }
]
const customerFields = [
  { key: 'partnerCode', label: '客户编码', placeholder: '留空按规则自动编号' },
  { key: 'partnerName', label: '客户名称', required: true, placeholder: '请输入往来单位名称' },
  { key: 'contactName', label: '联系人', placeholder: '请输入联系人' },
  { key: 'contactMobile', label: '电话号码', placeholder: '请输入电话号码' },
  { key: 'address', label: '到货地址', placeholder: '请输入详细地址' }
]
const empFields = [
  { key: 'empCode', label: '员工编码', placeholder: '留空按规则自动编号' },
  { key: 'empName', label: '员工姓名', required: true, placeholder: '请输入员工姓名' },
  { key: 'mobile', label: '手机号', placeholder: '请输入手机号' }
]
const warehouseFields = [
  { key: 'warehouseCode', label: '仓库编码', placeholder: '留空按规则自动编号' },
  { key: 'warehouseName', label: '仓库名称', required: true, placeholder: '请输入仓库名称' },
  { key: 'address', label: '仓库地址', placeholder: '请输入仓库地址' }
]
const logisticsFields = [
  { key: 'companyName', label: '物流公司', required: true, placeholder: '请输入物流公司' },
  { key: 'branchName', label: '网点名称', placeholder: '不填则与公司同名' },
  { key: 'contactName', label: '联系人', placeholder: '请输入联系人' },
  { key: 'contactMobile', label: '电话号码', placeholder: '请输入电话号码' }
]
const skuFields = computed(() => [
  { key: 'skuCode', label: '商品编码', placeholder: '留空按规则自动编号' },
  { key: 'skuName', label: '商品名称', required: true, placeholder: '请输入商品名称' },
  { key: 'spec', label: '规格型号', placeholder: '请输入规格型号' },
  { key: 'baseUnitId', label: '计量单位', type: 'select' as const, options: units.value.map((u) => ({ label: u.unitName, value: u.id })) }
])

function today() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
function blankLine() {
  return { skuId: null, unitId: null, qty: '', price: '', receivedQty: '' }
}
function emptyLines() {
  return Array.from({ length: 8 }, blankLine)
}

const form = reactive<any>({
  id: null, version: 0, status: 'DRAFT', docNo: '', bizDate: today(),
  bizType: 'NORMAL', partnerId: null, warehouseId: null, handlerId: null, expectedDate: '',
  receivePartnerId: null, receiveCustomer: '', logisticsId: null, logisticsName: '', customerAddress: '', remark: '',
  lines: emptyLines()
})

const readonly = computed(() => form.status === 'POSTED' || form.status === 'PENDING_AUDIT' || form.status === 'CLOSED')
const statusText = computed(() => statusLabel(form.status))
const statusTag = computed(() => (form.status === 'POSTED' || form.status === 'CLOSED' ? 'success' : 'info'))
const filledLines = computed(() => form.lines.filter((l: any) => l.skuId))
const skuCount = computed(() => new Set(filledLines.value.map((l: any) => l.skuId)).size)
const totalAmount = computed(() => filledLines.value.reduce((sum: number, l: any) => sum + (Number(l.qty) * Number(l.price) || 0), 0).toFixed(2))

function statusLabel(status: string) {
  return ({ DRAFT: '草稿', PENDING_AUDIT: '待审核', POSTED: '已生效', CLOSED: '已完成' } as Record<string, string>)[status] || '草稿'
}
function skuOf(id: number) { return skus.value.find((s) => s.id === id) }
function unitName(id: number) { return units.value.find((u) => u.id === id)?.unitName || '' }
function partnerLabel(row: any) { return `${row.partnerCode || ''} ${row.partnerName || ''}`.trim() }
function empLabel(row: any) { return `${row.empCode || ''} ${row.empName || ''}`.trim() }
function warehouseLabel(row: any) { return `${row.warehouseCode || ''} ${row.warehouseName || ''}`.trim() }
function logisticsLabel(row: any) { return row.companyName || row.branchName || '' }
function skuLabel(row: any) { return `${row.skuCode || ''} ${row.skuName || ''}`.trim() }
function rememberPartner(row: any) { if (!partners.value.some((p) => p.id === row.id)) partners.value.unshift(row) }
function rememberEmployee(row: any) { if (!employees.value.some((e) => e.id === row.id)) employees.value.unshift(row) }
function rememberWarehouse(row: any) { if (!warehouses.value.some((w) => w.id === row.id)) warehouses.value.unshift(row) }
function onCustomer(row: any) {
  form.receiveCustomer = row.partnerName || ''
  if (!form.customerAddress && row.address) form.customerAddress = row.address
}
function onLogistics(row: any) { form.logisticsName = row.companyName || row.branchName || '' }
async function fetchPartners(role: string, keyword: string) {
  const resp = await http.get<ApiResponse<PageResult<any>>>('/partners', { params: { role, status: 'ENABLED', keyword, page: 1, size: 50 } })
  return resp.data.data.items || []
}
const fetchSuppliers = (keyword: string) => fetchPartners('SUPPLIER', keyword)
const fetchCustomers = (keyword: string) => fetchPartners('CUSTOMER', keyword)
async function fetchEmployees(keyword: string) {
  const resp = await http.get<ApiResponse<any[]>>('/employees')
  const q = keyword.trim().toLowerCase()
  return (resp.data.data || []).filter((e) => e.status === 'ENABLED' && (!q || [e.empCode, e.empName, e.mobile].some((v) => String(v || '').toLowerCase().includes(q))))
}
async function fetchWarehouses(keyword: string) {
  const resp = await http.get<ApiResponse<any[]>>('/warehouses')
  const q = keyword.trim().toLowerCase()
  return (resp.data.data || []).filter((w) => !q || [w.warehouseCode, w.warehouseName].some((v) => String(v || '').toLowerCase().includes(q)))
}
async function fetchLogistics(keyword: string) {
  const resp = await http.get<ApiResponse<any[]>>('/logistics-branches', { params: { keyword } })
  return (resp.data.data || []).filter((row) => row.status !== 'DISABLED')
}
async function fetchSkus(keyword: string) {
  const resp = await http.get<ApiResponse<PageResult<any>>>('/skus', { params: { page: 1, size: 50, status: 'ENABLED', keyword } })
  let items = resp.data.data.items || []
  if (form.bizType === 'DIRECT') items = items.filter((s) => s.skuType === 'SERVICE')
  for (const sku of items) if (!skus.value.some((s) => s.id === sku.id)) skus.value.push(sku)
  return items
}
async function createPartner(role: string, input: Record<string, string>) {
  const resp = await http.post<ApiResponse<any>>('/partners', { ...input, partnerRole: role, partnerCode: input.partnerCode || null })
  return resp.data.data
}
const createSupplier = (input: Record<string, string>) => createPartner('SUPPLIER', input)
const createCustomer = (input: Record<string, string>) => createPartner('CUSTOMER', input)
async function createEmployee(input: Record<string, string>) {
  const resp = await http.post<ApiResponse<any>>('/employees', { empCode: input.empCode || null, empName: input.empName, mobile: input.mobile, isSalesman: true })
  return resp.data.data
}
async function createWarehouse(input: Record<string, string>) {
  const resp = await http.post<ApiResponse<any>>('/warehouses', { warehouseCode: input.warehouseCode || null, warehouseName: input.warehouseName, address: input.address })
  return resp.data.data
}
async function createLogistics(input: Record<string, string>) {
  const resp = await http.post<ApiResponse<any>>('/logistics-branches', {
    companyName: input.companyName, branchName: input.branchName || input.companyName,
    contactName: input.contactName, contactMobile: input.contactMobile, waybillType: '自有协议月结'
  })
  return resp.data.data
}
async function createSku(input: Record<string, string>) {
  const resp = await http.post<ApiResponse<any>>('/skus', {
    skuCode: input.skuCode || null, skuName: input.skuName, spec: input.spec,
    baseUnitId: input.baseUnitId || null, skuType: form.bizType === 'DIRECT' ? 'SERVICE' : 'GOODS'
  })
  const sku = resp.data.data
  if (!skus.value.some((s) => s.id === sku.id)) skus.value.unshift(sku)
  return sku
}
function partnerName(id: number) {
  const p = partners.value.find((x) => x.id === id)
  return p ? `${p.partnerCode} ${p.partnerName}` : ''
}
function empName(id: number) { return employees.value.find((e) => e.id === id)?.empName || '' }
function lineAmount(row: any) {
  const n = Number(row.qty) * Number(row.price)
  return row.skuId && n ? n.toFixed(2) : ''
}
function onBizType() {
  if (form.bizType !== 'DIRECT') return
  form.warehouseId = null
  for (const line of form.lines) {
    if (line.skuId && skuOf(line.skuId)?.skuType !== 'SERVICE') {
      line.skuId = null
      line.unitId = null
      line.qty = ''
      line.price = ''
    }
  }
}
function assignSku(row: any, sku: any) {
  row.skuId = sku.id
  row.unitId = sku.baseUnitId
  if (!row.price && sku.refPurchasePrice != null) row.price = sku.refPurchasePrice
  if (!skus.value.some((s) => s.id === sku.id)) skus.value.unshift(sku)
}
function removeLine(index: number) {
  form.lines.splice(index, 1)
  form.lines.push(blankLine())
}
function footerMethod() {
  const qty = filledLines.value.reduce((s: number, l: any) => s + (Number(l.qty) || 0), 0)
  return [['小计', '', '', '', '', qty ? qty.toFixed(2) : '0.00', '', totalAmount.value, '', '']]
}

function resetForm() {
  Object.assign(form, {
    id: null, version: 0, status: 'DRAFT', docNo: '', bizDate: today(),
    bizType: 'NORMAL', partnerId: null, warehouseId: null,
    handlerId: null, expectedDate: '', receivePartnerId: null, receiveCustomer: '', logisticsId: null, logisticsName: '', customerAddress: '', remark: '',
    lines: emptyLines()
  })
}
async function reserveDocNo() {
  const resp = await http.get<ApiResponse<{ codingMode: string; docNo: string }>>('/purchase-orders/next-no', { params: { bizDate: form.bizDate } })
  docCodingMode.value = resp.data.data.codingMode || 'AUTO'
  if (!form.id) form.docNo = resp.data.data.docNo || ''
}
function startNew() {
  showHistory.value = false
  resetForm()
  reserveDocNo().catch(() => {})
}
function abandon() {
  if (form.id) openDoc({ id: form.id })
  else startNew()
}

async function openHistory() {
  showHistory.value = true
  await loadHistory()
}
async function loadHistory() {
  loading.value = true
  try {
    const resp = await http.get<ApiResponse<PageResult<any>>>('/purchase-orders', { params: { page: 1, size: 50 } })
    history.value = resp.data.data.items || []
  } finally {
    loading.value = false
  }
}
async function openDoc(row: any) {
  const resp = await http.get<ApiResponse<any>>(`/purchase-orders/${row.id}`)
  const detail = resp.data.data
  const header = detail.header
  const lines = (detail.lines || []).map((l: any) => ({
    skuId: l.skuId, unitId: l.unitId, qty: l.qty, price: l.price, receivedQty: l.receivedQty
  }))
  while (lines.length < 8) lines.push(blankLine())
  Object.assign(form, {
    id: header.id, version: header.version, status: header.status, docNo: header.docNo, bizDate: header.bizDate,
    bizType: header.bizType || 'NORMAL', partnerId: header.partnerId, warehouseId: header.warehouseId, handlerId: header.handlerId,
    expectedDate: header.expectedDate || '', receivePartnerId: header.receivePartnerId, receiveCustomer: header.receiveCustomer || '',
    logisticsId: header.logisticsId, logisticsName: header.logisticsName || '', customerAddress: header.customerAddress || '',
    remark: header.remark || '', lines
  })
  showHistory.value = false
}

function payload() {
  return {
    docNo: form.docNo || undefined,
    bizDate: form.bizDate,
    partnerId: form.partnerId,
    bizType: form.bizType || 'NORMAL',
    warehouseId: form.bizType === 'DIRECT' ? null : form.warehouseId,
    handlerId: form.handlerId,
    expectedDate: form.expectedDate || null,
    receiveCustomer: form.receiveCustomer,
    receivePartnerId: form.receivePartnerId,
    logisticsName: form.logisticsName,
    logisticsId: form.logisticsId,
    customerAddress: form.customerAddress,
    remark: form.remark,
    version: form.id ? form.version : undefined,
    lines: filledLines.value.map((l: any) => ({
      skuId: l.skuId, unitId: l.unitId, qty: Number(l.qty), price: Number(l.price)
    }))
  }
}

async function save(post: boolean) {
  if (!filledLines.value.length) {
    ElMessage.warning('请录入商品明细')
    return
  }
  saving.value = true
  try {
    const resp = form.id
      ? await http.put<ApiResponse<any>>(`/purchase-orders/${form.id}`, payload())
      : await http.post<ApiResponse<any>>('/purchase-orders', payload())
    const id = resp.data.data.header.id
    if (post) {
      await http.post(`/purchase-orders/${id}/submit`, {}, { headers: { 'Idempotency-Key': newIdempotencyKey() } })
      ElMessage.success('采购订单已保存')
    } else {
      ElMessage.success('草稿已保存')
    }
    await openDoc({ id })
  } finally {
    saving.value = false
  }
}
async function unpost() {
  await http.post(`/purchase-orders/${form.id}/unpost`, {}, { headers: { 'Idempotency-Key': newIdempotencyKey() } })
  ElMessage.success('已反审核')
  await openDoc({ id: form.id })
}

async function loadMasters() {
  const [p, w, e, s, u, options] = await Promise.all([
    http.get<ApiResponse<PageResult<any>>>('/partners', { params: { role: 'SUPPLIER', page: 1, size: 200, status: 'ENABLED' } }),
    http.get<ApiResponse<any[]>>('/warehouses'),
    http.get<ApiResponse<any[]>>('/employees'),
    http.get<ApiResponse<PageResult<any>>>('/skus', { params: { page: 1, size: 300, status: 'ENABLED' } }),
    http.get<ApiResponse<any[]>>('/units'),
    http.get<ApiResponse<any[]>>('/system/options')
  ])
  directShipEnabled.value = (options.data.data || []).some((o) => o.optionKey === 'direct_shipment_enabled' && o.optionValue === 'true')
  if (!directShipEnabled.value && form.bizType === 'DIRECT' && !readonly.value) {
    form.bizType = 'NORMAL'
  }
  partners.value = p.data.data.items || []
  warehouses.value = w.data.data || []
  employees.value = (e.data.data || []).filter((item) => item.status === 'ENABLED')
  skus.value = s.data.data.items || []
  units.value = u.data.data || []
}

onActivated(() => { loadMasters().catch(() => {}) })

onMounted(async () => {
  loading.value = true
  try {
    await loadMasters()
    resetForm()
    await reserveDocNo()
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.po-page { background: #fff; min-height: calc(100vh - 120px); padding: 8px 12px 16px; }
.po-toolbar, .po-title, .po-actions, .po-footer, .save-actions, .totals { display: flex; align-items: center; gap: 8px; }
.po-toolbar { justify-content: space-between; margin-bottom: 8px; }
.po-header { display: grid; grid-template-columns: 88px 1fr 88px 1fr 88px 1fr; gap: 8px 10px; align-items: center; margin-bottom: 8px; }
.po-header label { text-align: right; color: #344054; }
.po-header i { color: #e11d48; margin-right: 2px; font-style: normal; }
.po-footer { justify-content: space-between; margin-top: 10px; }
.totals b { color: #e11d48; font-size: 18px; margin-left: 8px; }
</style>
