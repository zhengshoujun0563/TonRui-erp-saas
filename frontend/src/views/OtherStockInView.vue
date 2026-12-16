<template>
  <div class="stock-in-page" v-loading="tplLoading">
    <!-- 录单主卡（100% 由「单据模板设置 · 其他入库单」实时驱动） -->
    <section class="syt-card editor-card">
      <div class="card-head">
        <div>
          <div class="title-line">
            <h3>其他入库单</h3>
            <span class="tpl-ver-tag">模板 v{{ templateVersion }}</span>
          </div>
          <p>表头、表体列顺序/宽/必录/默认值、自定义字段、关联带出属性与汇总行均由「单据模板设置」实时控制</p>
        </div>
        <div class="head-actions">
          <el-button size="small" @click="goTemplateConfig">⚙ 单据模板设置</el-button>
          <el-button size="small" @click="goPrintConfig">🖨 打印模板</el-button>
          <el-button size="small" @click="addLine">+ 添加商品行</el-button>
          <el-button size="small" :loading="submitting" @click="saveDraft(false)">仅存草稿</el-button>
          <el-button size="small" type="primary" :loading="submitting" @click="saveDraft(true)">保存并立即过账</el-button>
        </div>
      </div>

      <!-- 动态表头区（按 layoutConfig.headerCols 与字段 colSpan/sortOrder 渲染） -->
      <div
        class="doc-header-grid"
        :style="{ gridTemplateColumns: `repeat(${layoutConfig.headerCols || 4}, minmax(0, 1fr))` }"
      >
        <div
          v-for="f in headerFields"
          :key="f.fieldKey"
          class="field-box"
          :style="{ gridColumn: `span ${Math.min(f.colSpan || 1, layoutConfig.headerCols || 4)}` }"
        >
          <label>
            <span v-if="f.required" class="req-star">*</span>
            <span>{{ f.displayName }}</span>
            <el-tooltip v-if="f.helpTip" :content="f.helpTip" placement="top">
              <span class="q-tip">?</span>
            </el-tooltip>
          </label>

          <!-- 标准核心与业务字段 -->
          <el-input
            v-if="f.fieldKey === 'docNo'"
            v-model="header.docNo"
            :disabled="docCodingMode !== 'MANUAL'"
            :placeholder="docCodingMode === 'MANUAL' ? '请输入单据编码' : ''"
          />
          <el-date-picker
            v-else-if="f.fieldKey === 'bizDate'"
            v-model="header.bizDate"
            type="date"
            value-format="YYYY-MM-DD"
            :disabled="f.readonly"
            style="width: 100%"
          />
          <el-select
            v-else-if="f.fieldKey === 'warehouseId'"
            v-model="header.warehouseId"
            filterable
            :disabled="f.readonly"
            placeholder="请选择入库仓库"
            style="width: 100%"
          >
            <el-option v-for="w in warehouses" :key="w.id" :label="`${w.warehouseCode} · ${w.warehouseName}`" :value="w.id" />
          </el-select>
          <el-select
            v-else-if="f.fieldKey === 'reasonEnumCode'"
            v-model="header.reasonEnumCode"
            :disabled="f.readonly"
            style="width: 100%"
          >
            <el-option
              v-for="op in reasonOptions"
              :key="op.itemCode"
              :label="op.itemName"
              :value="op.itemCode"
            />
          </el-select>
          <el-select
            v-else-if="f.fieldKey === 'deptId'"
            v-model="header.deptId"
            clearable
            filterable
            :disabled="f.readonly"
            placeholder="选择业务部门"
            style="width: 100%"
          >
            <el-option v-for="d in depts" :key="d.id" :label="`${d.deptCode} · ${d.deptName}`" :value="d.id" />
          </el-select>
          <el-select
            v-else-if="f.fieldKey === 'handlerId'"
            v-model="header.handlerId"
            clearable
            filterable
            :disabled="f.readonly"
            placeholder="选择经手人"
            style="width: 100%"
          >
            <el-option v-for="e in employees" :key="e.id" :label="`${e.empCode} · ${e.empName}`" :value="e.id" />
          </el-select>
          <el-select
            v-else-if="f.fieldKey === 'projectId'"
            v-model="header.projectId"
            clearable
            filterable
            :disabled="f.readonly"
            placeholder="选择项目"
            style="width: 100%"
          >
            <el-option v-for="p in projects" :key="p.id" :label="`${p.projectCode} · ${p.projectName}`" :value="p.id" />
          </el-select>
          <el-input
            v-else-if="f.fieldKey === 'remark'"
            v-model="header.remark"
            :disabled="f.readonly"
            placeholder="选填，如供应商搭赠样品"
          />
          <!-- (+) 展开的关联引用只读字段 -->
          <el-input
            v-else-if="f.parentFieldKey"
            :model-value="resolveHeaderRefAttr(f)"
            disabled
            placeholder="选择主档后自动带出"
          />
          <!-- 自定义扩展字段（持久化至 header.extJson） -->
          <DynamicFieldInput
            v-else
            v-model="headerExt[f.fieldKey]"
            :field="f"
            :enum-map="enumMap"
          />
        </div>
      </div>

      <!-- 动态表体明细区（按 bodyFields 顺序、列宽、固定列与合计配置渲染） -->
      <vxe-table
        border
        :show-footer="memoryConfig.showFooterSummary"
        :footer-data="footerData"
        :data="lines"
        :size="layoutConfig.tableDensity === 'compact' ? 'mini' : layoutConfig.tableDensity === 'loose' ? 'medium' : 'small'"
        class="doc-grid"
      >
        <vxe-column type="seq" title="#" width="52" align="center" fixed="left" />

        <vxe-column
          v-for="col in bodyFields"
          :key="col.fieldKey"
          :field="col.fieldKey"
          :title="col.required ? `* ${col.displayName}` : col.displayName"
          :width="col.colWidth || 130"
          :fixed="col.fixedPos === 'LEFT' ? 'left' : col.fixedPos === 'RIGHT' ? 'right' : undefined"
          :align="col.dataType === 'DECIMAL' ? 'right' : 'left'"
        >
          <template #default="{ row }">
            <el-select
              v-if="col.fieldKey === 'skuId'"
              v-model="row.skuId"
              filterable
              size="small"
              :disabled="col.readonly"
              placeholder="输入或选择商品"
              style="width: 100%"
              @change="onSkuSelect(row)"
            >
              <el-option
                v-for="s in skus"
                :key="s.id"
                :label="`${s.skuCode} · ${s.skuName}`"
                :value="s.id"
              />
            </el-select>
            <span v-else-if="col.fieldKey === 'skuCode'">{{ skuOf(row.skuId)?.skuCode || '-' }}</span>
            <span v-else-if="col.fieldKey === 'spec'">{{ skuOf(row.skuId)?.spec || '-' }}</span>
            <span v-else-if="col.fieldKey === 'unitName'">{{ unitNameOf(row.unitId || skuOf(row.skuId)?.baseUnitId) }}</span>
            <el-input
              v-else-if="col.fieldKey === 'qty'"
              v-model="row.qty"
              size="small"
              :disabled="col.readonly"
              class="num-input"
            />
            <el-input
              v-else-if="col.fieldKey === 'unitCost'"
              v-model="row.unitCost"
              size="small"
              :disabled="col.readonly"
              class="num-input"
            />
            <span v-else-if="col.fieldKey === 'amount'" class="line-amount num">¥ {{ calcLineAmount(row) }}</span>
            <el-input
              v-else-if="col.fieldKey === 'remark'"
              v-model="row.remark"
              size="small"
              :disabled="col.readonly"
              placeholder="行备注"
            />
            <span v-else-if="col.parentFieldKey">{{ resolveBodyRefAttr(row, col) }}</span>
            <DynamicFieldInput
              v-else
              v-model="row.ext[col.fieldKey]"
              :field="col"
              :enum-map="enumMap"
              size="small"
            />
          </template>
        </vxe-column>

        <vxe-column title="操作" width="76" align="center" fixed="right">
          <template #default="{ rowIndex }">
            <el-button link type="danger" :disabled="lines.length <= 1" @click="lines.splice(rowIndex, 1)">删除</el-button>
          </template>
        </vxe-column>
      </vxe-table>

      <!-- 动态表尾区 -->
      <div
        v-if="footerFields.length > 0"
        class="doc-footer-grid"
        :style="{ gridTemplateColumns: `repeat(${layoutConfig.footerCols || 4}, minmax(0, 1fr))` }"
      >
        <div
          v-for="f in footerFields"
          :key="f.fieldKey"
          class="footer-field-item"
          :style="{ gridColumn: `span ${Math.min(f.colSpan || 1, layoutConfig.footerCols || 4)}` }"
        >
          <span class="ff-label">{{ f.displayName }}：</span>
          <template v-if="f.fieldKey === 'remark'">
            <el-input v-model="header.remark" size="small" :disabled="f.readonly" placeholder="表尾备注" style="flex: 1" />
          </template>
          <template v-else-if="f.fieldKey === 'createdByName'">
            <span class="ff-val">{{ auth.user?.displayName || '演示管理员' }}</span>
          </template>
          <template v-else-if="f.isCustom">
            <DynamicFieldInput v-model="headerExt[f.fieldKey]" :field="f" :enum-map="enumMap" size="small" style="flex: 1" />
          </template>
          <template v-else>
            <span class="ff-val">—</span>
          </template>
        </div>
      </div>
    </section>

    <!-- 下方双栏：历史单据 & 实时库存结存 -->
    <div class="bottom-grid">
      <section class="syt-card list-card">
        <div class="card-head compact">
          <div>
            <h3>其他入库单历史</h3>
            <p>支持草稿过账、已过账单反审核与草稿移入回收站</p>
          </div>
          <el-button size="small" @click="loadAll">刷新</el-button>
        </div>

        <el-table :data="docs" v-loading="loading" empty-text="还没有入库单，在上方录一张试试">
          <el-table-column label="单据编号 / 日期" min-width="200">
            <template #default="{ row }">
              <div class="doc-no num">{{ row.docNo }}</div>
              <div class="doc-date">{{ row.bizDate }} · {{ warehouseName(row.warehouseId) }}</div>
            </template>
          </el-table-column>
          <el-table-column label="数量 / 金额" width="140" align="right">
            <template #default="{ row }">
              <div class="amt-bold num">¥ {{ Number(row.totalAmount).toFixed(2) }}</div>
              <div class="qty-sub num">{{ Number(row.totalQty).toFixed(2) }} 件</div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="96" align="center">
            <template #default="{ row }">
              <span
                class="doc-status"
                :class="row.status === 'POSTED' ? 'posted' : row.status === 'PENDING_AUDIT' ? 'pending' : 'draft'"
              >
                {{ row.status === 'POSTED' ? '已过账' : row.status === 'PENDING_AUDIT' ? '待审核' : '草稿' }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="215" align="right">
            <template #default="{ row }">
              <el-button link type="info" @click="printDoc(row.id)">打印</el-button>
              <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="submitDoc(row.id)">提交</el-button>
              <el-button v-if="row.status === 'PENDING_AUDIT'" link type="success" @click="postDoc(row.id)">审通过账</el-button>
              <el-button v-if="row.status === 'POSTED'" link type="warning" @click="unpostDoc(row.id)">反审核</el-button>
              <el-button v-if="row.status === 'DRAFT'" link type="danger" @click="deleteDraft(row.id)">回收站</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>

      <section class="syt-card list-card">
        <div class="card-head compact">
          <div>
            <h3>实时库存结存</h3>
            <p>按仓库 × 商品实时计算移动加权平均成本</p>
          </div>
          <span class="cost-total-pill num">总额 ¥ {{ totalStockCost }}</span>
        </div>

        <el-table :data="balances" v-loading="loading" empty-text="过账第一张入库单后，这里将即时显示现存量与移动加权成本">
          <el-table-column label="仓库 / 商品" min-width="200">
            <template #default="{ row }">
              <div class="bal-sku">{{ skuName(row.skuId) }}</div>
              <div class="bal-wh">
                <span class="wh-tag">{{ warehouseName(row.warehouseId) }}</span>
                <span class="num">{{ skuCode(row.skuId) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="现存量" width="100" align="right">
            <template #default="{ row }">
              <strong class="num">{{ Number(row.onHandQty).toFixed(2) }}</strong>
            </template>
          </el-table-column>
          <el-table-column label="加权单价" width="115" align="right">
            <template #default="{ row }">
              <span class="num">¥ {{ Number(row.avgUnitCost).toFixed(4) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="库存总成本" width="120" align="right">
            <template #default="{ row }">
              <strong class="cost-strong num">¥ {{ Number(row.totalCost).toFixed(2) }}</strong>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { reserveDocumentNo } from '../api/docNo'
import { http, newIdempotencyKey, type ApiResponse } from '../api/http'
import { useAuthStore } from '../stores/auth'
import DynamicFieldInput from '../components/DynamicFieldInput.vue'
import { openPrintWindow, type SysPrintTemplateDTO } from '../utils/printEngine'
import { parseExtJson } from '../composables/useCustomFields'
import {
  loadDocMemory,
  resolveTemplateDefault,
  saveDocMemory,
  useDocTemplate,
  type DocTemplateField
} from '../composables/useDocTemplate'

defineOptions({ name: 'OtherStockInView' })

const router = useRouter()
const auth = useAuthStore()

// 接入全系统统一单据模板消费引擎
const {
  loading: tplLoading,
  enumMap,
  templateVersion,
  headerFields,
  bodyFields,
  footerFields,
  memoryConfig,
  layoutConfig,
  load: loadTemplate,
  validateForm
} = useDocTemplate('INV_OTHER_IN')

const warehouses = ref<any[]>([])
const skus = ref<any[]>([])
const units = ref<any[]>([])
const depts = ref<any[]>([])
const employees = ref<any[]>([])
const projects = ref<any[]>([])
const docs = ref<any[]>([])
const balances = ref<any[]>([])
const loading = ref(false)
const submitting = ref(false)
const docCodingMode = ref('AUTO')

const header = reactive<Record<string, any>>({
  docNo: '',
  bizDate: new Date().toISOString().slice(0, 10),
  warehouseId: '',
  reasonEnumCode: 'GIFT_IN',
  deptId: null,
  handlerId: null,
  projectId: null,
  remark: ''
})

const headerExt = reactive<Record<string, any>>({})

interface DraftLine {
  skuId: string
  unitId: string
  qty: string
  unitCost: string
  remark: string
  ext: Record<string, any>
}

function makeEmptyLine(): DraftLine {
  const ext: Record<string, any> = {}
  for (const col of bodyFields.value) {
    if (col.isCustom && col.defaultValue) {
      ext[col.fieldKey] = resolveTemplateDefault(col.defaultValue, auth.user?.displayName)
    }
  }
  return { skuId: '', unitId: '', qty: '1', unitCost: '0.00', remark: '', ext }
}

const lines = ref<DraftLine[]>([{ skuId: '', unitId: '', qty: '10', unitCost: '50.00', remark: '', ext: {} }])

const reasonOptions = computed(() => {
  const fromEnum = enumMap.value['OTHER_IN_REASON']
  if (fromEnum && fromEnum.length > 0) return fromEnum
  return [
    { itemCode: 'GIFT_IN', itemName: '获赠入库' },
    { itemCode: 'GAIN_IN', itemName: '盘盈补录' },
    { itemCode: 'OTHER_IN', itemName: '其他调整入库' }
  ]
})

function warehouseOf(id: any) {
  return warehouses.value.find((w) => String(w.id) === String(id))
}
function warehouseName(id: any) {
  return warehouseOf(id)?.warehouseName || `仓库#${id}`
}
function skuOf(id: any) {
  return skus.value.find((s) => String(s.id) === String(id))
}
function skuName(id: any) {
  return skuOf(id)?.skuName || `商品#${id}`
}
function skuCode(id: any) {
  return skuOf(id)?.skuCode || ''
}
function unitNameOf(id: any) {
  return units.value.find((u) => String(u.id) === String(id))?.unitName || '-'
}

function resolveHeaderRefAttr(f: DocTemplateField): string {
  const parent = f.parentFieldKey || ''
  const attr = f.fieldKey.replace(`${parent}_`, '')
  if (parent === 'warehouseId') return warehouseOf(header.warehouseId)?.[attr] || ''
  if (parent === 'deptId') return depts.value.find((d) => d.id === header.deptId)?.[attr] || ''
  if (parent === 'handlerId') return employees.value.find((e) => e.id === header.handlerId)?.[attr] || ''
  if (parent === 'projectId') return projects.value.find((p) => p.id === header.projectId)?.[attr] || ''
  return ''
}

function resolveBodyRefAttr(row: DraftLine, col: DocTemplateField): string {
  const parent = col.parentFieldKey || ''
  const attr = col.fieldKey.replace(`${parent}_`, '')
  if (parent === 'skuId') {
    const val = skuOf(row.skuId)?.[attr]
    return val !== undefined && val !== null ? String(val) : '-'
  }
  return '-'
}

function calcLineAmount(row: DraftLine): string {
  return (Number(row.qty || 0) * Number(row.unitCost || 0)).toFixed(2)
}

const footerData = computed(() => {
  const row: Record<string, string> = {}
  const firstCol = bodyFields.value[0]?.fieldKey || 'skuId'
  row[firstCol] = '本单合计'
  for (const col of bodyFields.value) {
    if (!col.showSum) continue
    if (col.fieldKey === 'qty' && memoryConfig.value.showQtySum) {
      row.qty = lines.value.reduce((acc, r) => acc + Number(r.qty || 0), 0).toFixed(2)
    } else if (col.fieldKey === 'amount' && memoryConfig.value.showAmountSum) {
      const amt = lines.value.reduce((acc, r) => acc + Number(calcLineAmount(r)), 0).toFixed(2)
      row.amount = `¥ ${amt}`
    } else if (col.isCustom && col.dataType === 'DECIMAL') {
      row[col.fieldKey] = lines.value.reduce((acc, r) => acc + Number(r.ext?.[col.fieldKey] || 0), 0).toFixed(2)
    }
  }
  return [row]
})

const totalStockCost = computed(() =>
  balances.value.reduce((acc, b) => acc + Number(b.totalCost || 0), 0).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
)

function goTemplateConfig() {
  router.push({ path: '/system/voucher-config', query: { docType: 'INV_OTHER_IN' } })
}

function goPrintConfig() {
  router.push({ path: '/system/print-templates', query: { docType: 'INV_OTHER_IN' } })
}

async function printDoc(id: string) {
  const [tplRes, detailRes] = await Promise.all([
    http.get<ApiResponse<SysPrintTemplateDTO[]>>('/system/print-templates', { params: { docType: 'INV_OTHER_IN' } }),
    http.get<ApiResponse<{ header: any; lines: any[] }>>(`/other-stock-ins/${id}`)
  ])
  const templates = tplRes.data.data || []
  const tpl = templates.find((t) => t.isDefault) || templates[0]
  if (!tpl) return ElMessage.warning('尚未配置该单据的打印模板')
  const h = detailRes.data.data?.header || {}
  const ext = parseExtJson(h.extJson)
  const reasonHit = reasonOptions.value.find((op) => op.itemCode === h.reasonEnumCode)
  const payload = {
    companyName: auth.user?.tenantName || '生意通演示商贸有限公司',
    header: {
      ...ext,
      docNo: h.docNo,
      bizDate: h.bizDate,
      warehouseId: warehouseName(h.warehouseId),
      reasonEnumCode: reasonHit?.itemName || h.reasonEnumCode || '',
      deptId: depts.value.find((d) => String(d.id) === String(ext.deptId))?.deptName || '',
      handlerId: employees.value.find((e) => String(e.id) === String(h.handlerId))?.empName || '',
      projectId: projects.value.find((p) => String(p.id) === String(ext.projectId))?.projectName || '',
      remark: h.remark || ''
    },
    lines: (detailRes.data.data?.lines || []).map((l: any) => ({
      ...parseExtJson(l.extJson),
      skuId: skuName(l.skuId),
      skuCode: skuCode(l.skuId),
      spec: skuOf(l.skuId)?.spec || '',
      unitName: unitNameOf(l.unitId),
      qty: Number(l.qty || 0).toFixed(2),
      unitCost: Number(l.unitCost || 0).toFixed(2),
      amount: Number(l.amount || 0).toFixed(2),
      remark: l.remark || ''
    })),
    footer: {
      createdByName: auth.user?.displayName || '演示管理员',
      createdAt: h.createdAt || '',
      approvedByName: h.status === 'POSTED' ? auth.user?.displayName || '已审核' : '待审核',
      approvedAt: h.postedAt || '',
      signReceiver: '________________',
      remark: h.remark || ''
    },
    totalAmount: Number(h.totalAmount || 0)
  }
  const ok = openPrintWindow(tpl, payload)
  if (!ok) ElMessage.warning('浏览器拦截了弹出打印窗口，请允许弹窗后重试')
}

function addLine() {
  lines.value.push(makeEmptyLine())
}

function onSkuSelect(row: DraftLine) {
  const matched = skuOf(row.skuId)
  if (matched) {
    row.unitId = matched.baseUnitId
    if (matched.refPurchasePrice) {
      row.unitCost = Number(matched.refPurchasePrice).toFixed(2)
    }
  }
}

function applyTemplateDefaultsAndMemory() {
  const mem = loadDocMemory('INV_OTHER_IN')
  if (memoryConfig.value.rememberWarehouse && mem.warehouseId) {
    header.warehouseId = mem.warehouseId
  }
  if (memoryConfig.value.rememberHandler && mem.handlerId) {
    header.handlerId = mem.handlerId
  }
  if (memoryConfig.value.rememberDept && mem.deptId) {
    header.deptId = mem.deptId
  }
  for (const f of headerFields.value) {
    if (!f.defaultValue) continue
    const val = resolveTemplateDefault(f.defaultValue, auth.user?.displayName)
    if (f.isCustom) {
      if (headerExt[f.fieldKey] === undefined) headerExt[f.fieldKey] = val
    } else if (!header[f.fieldKey]) {
      header[f.fieldKey] = val
    }
  }
}

async function saveDraft(postImmediately: boolean) {
  const validLines = lines.value.filter((l) => l.skuId && Number(l.qty) > 0)
  if (validLines.length === 0) {
    return ElMessage.warning('请至少选择 1 个商品且数量大于 0')
  }
  const err = validateForm(header, headerExt, validLines)
  if (err) {
    return ElMessage.warning(err)
  }

  submitting.value = true
  try {
    const extPayload: Record<string, any> = { ...headerExt }
    if (header.deptId) extPayload.deptId = header.deptId
    if (header.projectId) extPayload.projectId = header.projectId

    const res = await http.post<ApiResponse<{ header: { id: string } }>>('/other-stock-ins', {
      docNo: header.docNo || undefined,
      bizDate: header.bizDate,
      warehouseId: header.warehouseId,
      reasonEnumCode: header.reasonEnumCode || 'OTHER_IN',
      handlerId: header.handlerId || undefined,
      remark: header.remark || undefined,
      templateVersion: templateVersion.value,
      extJson: Object.keys(extPayload).length ? JSON.stringify(extPayload) : undefined,
      lines: validLines.map((l) => ({
        skuId: l.skuId,
        unitId: l.unitId || skuOf(l.skuId)?.baseUnitId,
        qty: l.qty,
        unitCost: l.unitCost,
        remark: l.remark || undefined,
        extJson: Object.keys(l.ext || {}).length ? JSON.stringify(l.ext) : undefined
      }))
    })

    // 按「记忆和汇总设置」写入本次偏好
    saveDocMemory('INV_OTHER_IN', {
      warehouseId: header.warehouseId,
      handlerId: header.handlerId,
      deptId: header.deptId
    })

    const newId = res.data.data?.header?.id
    if (postImmediately && newId) {
      await http.post(`/other-stock-ins/${newId}/post`, null, {
        headers: { 'Idempotency-Key': newIdempotencyKey() }
      })
      ElMessage.success('入库单已保存并过账生效，库存结存已更新！')
    } else {
      ElMessage.success('草稿单保存成功')
    }
    header.docNo = ''
    header.remark = ''
    lines.value = [makeEmptyLine()]
    await reserveNo()
    await loadAll()
  } finally {
    submitting.value = false
  }
}

async function submitDoc(id: string) {
  const res = await http.post<ApiResponse<{ header: { status: string } }>>(`/other-stock-ins/${id}/submit`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  const st = res.data.data?.header?.status
  ElMessage.success(st === 'PENDING_AUDIT' ? '已提交进入待审核状态' : '单据已自动过账生效')
  await loadAll()
}

async function postDoc(id: string) {
  await http.post(`/other-stock-ins/${id}/post`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  ElMessage.success('过账生效成功，移动加权成本已重算')
  await loadAll()
}

async function unpostDoc(id: string) {
  await http.post(`/other-stock-ins/${id}/unpost`, null, {
    headers: { 'Idempotency-Key': newIdempotencyKey() }
  })
  ElMessage.success('反审核成功，库存已回冲')
  await loadAll()
}

async function deleteDraft(id: string) {
  await http.delete(`/other-stock-ins/${id}`)
  ElMessage.success('草稿已移入单据回收站')
  await loadAll()
}

async function loadAll() {
  loading.value = true
  try {
    const [wRes, sRes, uRes, deptRes, empRes, projRes, dRes, bRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/warehouses'),
      http.get<ApiResponse<any>>('/skus', { params: { page: 1, size: 200 } }),
      http.get<ApiResponse<any[]>>('/units'),
      http.get<ApiResponse<any[]>>('/departments'),
      http.get<ApiResponse<any[]>>('/employees'),
      http.get<ApiResponse<any[]>>('/projects'),
      http.get<ApiResponse<any>>('/other-stock-ins', { params: { page: 1, size: 50 } }),
      http.get<ApiResponse<any[]>>('/stock-balances')
    ])
    warehouses.value = wRes.data.data || []
    skus.value = sRes.data.data?.items || []
    units.value = uRes.data.data || []
    depts.value = deptRes.data.data || []
    employees.value = empRes.data.data || []
    projects.value = projRes.data.data || []
    docs.value = dRes.data.data?.items || []
    balances.value = bRes.data.data || []
    if (!header.warehouseId && warehouses.value.length > 0) {
      header.warehouseId = warehouses.value[0].id
    }
  } finally {
    loading.value = false
  }
}

async function reserveNo() {
  const reserved = await reserveDocumentNo('INV_OTHER_IN', header.bizDate)
  docCodingMode.value = reserved.codingMode || 'AUTO'
  header.docNo = reserved.docNo || ''
}

onMounted(async () => {
  await loadTemplate()
  await loadAll()
  applyTemplateDefaultsAndMemory()
  await reserveNo()
})
</script>

<style scoped>
.stock-in-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.editor-card,
.list-card {
  padding: 18px 20px;
}
.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}
.card-head.compact {
  margin-bottom: 12px;
}
.title-line {
  display: flex;
  align-items: center;
  gap: 8px;
}
.card-head h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}
.tpl-ver-tag {
  font-size: 11px;
  color: #1890ff;
  background: #edf6ff;
  padding: 1px 8px;
  border-radius: 10px;
  font-weight: 600;
}
.card-head p {
  margin: 4px 0 0;
  font-size: 12px;
  color: #64748b;
}
.head-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.doc-header-grid {
  display: grid;
  gap: 12px 14px;
  margin-bottom: 14px;
  padding: 14px 16px;
  border-radius: 8px;
  background: #f8fafc;
  border: 1px solid #e6ebf3;
}
.field-box label {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin-bottom: 5px;
}
.req-star {
  color: #ef4444;
}
.q-tip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 14px;
  height: 14px;
  border-radius: 50%;
  border: 1px solid #94a3b8;
  color: #64748b;
  font-size: 10px;
  cursor: help;
}
.doc-footer-grid {
  display: grid;
  gap: 10px 16px;
  margin-top: 12px;
  padding: 10px 14px;
  background: #fafbfd;
  border: 1px solid #edf1f7;
  border-radius: 6px;
}
.footer-field-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
}
.ff-label {
  color: #6b7280;
  white-space: nowrap;
}
.ff-val {
  color: #1f2937;
  font-weight: 500;
}
.num-input :deep(.el-input__inner) {
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.line-amount {
  font-weight: 700;
  color: #1d4ed8;
}
.bottom-grid {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  gap: 16px;
  align-items: start;
}
.doc-no { font-weight: 700; color: #0f172a; font-size: 13px; }
.doc-date { font-size: 12px; color: #94a3b8; margin-top: 2px; }
.amt-bold { font-weight: 700; color: #0f172a; }
.qty-sub { font-size: 12px; color: #94a3b8; }
.doc-status {
  display: inline-block; padding: 2px 10px; border-radius: 999px; font-size: 12px; font-weight: 600;
}
.doc-status.posted { background: #ecfdf5; color: #059669; }
.doc-status.pending { background: #fff7ed; color: #d97706; }
.doc-status.draft { background: #f1f5f9; color: #475569; }
.cost-total-pill {
  background: #edf6ff; color: #096dd9; padding: 4px 10px; border-radius: 6px; font-size: 12.5px; font-weight: 700;
}
.bal-sku { font-weight: 600; color: #0f172a; }
.bal-wh { display: flex; align-items: center; gap: 6px; margin-top: 2px; font-size: 12px; color: #64748b; }
.wh-tag { background: #f1f5f9; padding: 1px 6px; border-radius: 4px; color: #334155; }
.cost-strong { color: #096dd9; }
</style>
