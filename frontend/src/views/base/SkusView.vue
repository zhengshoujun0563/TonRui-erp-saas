<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">商品</div>
      <div class="hsy-toolbar-right">
        <el-button size="small" @click="openCatDialog">新增分类</el-button>
        <el-button type="primary" size="small" @click="openDialog()">新增商品</el-button>
      </div>
    </div>

    <div class="hsy-split">
      <!-- 左侧商品分类树 -->
      <aside class="hsy-left-tree">
        <div class="hsy-tree-head">
          <span>商品分类</span>
          <el-button link type="primary" size="small" @click="openCatDialog">+新增</el-button>
        </div>
        <div class="hsy-tree-item" :class="{ active: activeCatId === null }" @click="activeCatId = null">
          <span>全部分类</span>
        </div>
        <div class="hsy-tree-item" :class="{ active: activeCatId === 0 }" @click="activeCatId = 0">
          <span>00 未分类</span>
        </div>
        <div
          v-for="c in categories"
          :key="c.id"
          class="hsy-tree-item"
          :class="{ active: activeCatId === c.id }"
          @click="activeCatId = c.id"
        >
          <span>{{ c.categoryCode }} {{ c.categoryName }}</span>
        </div>
      </aside>

      <!-- 右侧商品明细表 -->
      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input
              v-model="keyword"
              clearable
              size="small"
              placeholder="条码 / 编码 / 名称 / 规格型号 / 别名 / 助记码"
              style="width: 280px"
              @keyup.enter="load"
            />
            <el-checkbox v-model="showDisabled" size="small">显示停用商品</el-checkbox>
            <el-button size="small" @click="load">查询</el-button>
          </div>
          <span class="sub-cnt">共 {{ filteredRows.length }} 个商品</span>
        </div>

        <el-table :data="filteredRows" border stripe>
          <el-table-column prop="barcode" label="商品条码" width="135">
            <template #default="{ row }">{{ row.barcode || '-' }}</template>
          </el-table-column>
          <el-table-column prop="skuCode" label="商品编码" width="115" />
          <el-table-column prop="skuName" label="商品名称" min-width="180" show-overflow-tooltip />
          <el-table-column prop="spec" label="规格型号" width="120" show-overflow-tooltip />
          <el-table-column label="品牌" width="95" show-overflow-tooltip>
            <template #default="{ row }">{{ brandNameOf(row.brandId) }}</template>
          </el-table-column>
          <el-table-column label="商品类型" width="90">
            <template #default="{ row }">{{ SKU_TYPE_MAP[row.skuType] || '库存商品' }}</template>
          </el-table-column>
          <el-table-column label="商品分类" width="105">
            <template #default="{ row }">{{ categoryNameOf(row.categoryId) }}</template>
          </el-table-column>
          <el-table-column label="计价方式" width="105">
            <template #default="{ row }">{{ COST_MAP[row.costingMethod] || '移动平均法' }}</template>
          </el-table-column>
          <el-table-column label="主计量单位" width="90" align="center">
            <template #default="{ row }">{{ unitNameOf(row.baseUnitId) }}</template>
          </el-table-column>
          <el-table-column label="辅助单位/换算" width="125" align="center">
            <template #default="{ row }">
              <span v-if="row.auxUnitName">
                {{ row.auxUnitName }}<template v-if="row.auxConvertRate">(1={{ Number(row.auxConvertRate) }})</template>
              </span>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="销售单位" width="85" align="center">
            <template #default="{ row }">{{ row.saleUnitName || unitNameOf(row.baseUnitId) }}</template>
          </el-table-column>
          <el-table-column label="参考进价" width="90" align="right">
            <template #default="{ row }"><span class="num">{{ row.refPurchasePrice == null ? '***' : Number(row.refPurchasePrice).toFixed(2) }}</span></template>
          </el-table-column>
          <el-table-column label="参考售价" width="90" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.refSalePrice || 0).toFixed(2) }}</span></template>
          </el-table-column>
          <el-table-column label="批发价" width="88" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.wholesalePrice || 0).toFixed(2) }}</span></template>
          </el-table-column>
          <el-table-column label="会员价" width="88" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.memberPrice || 0).toFixed(2) }}</span></template>
          </el-table-column>
          <el-table-column label="参考成本" width="90" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.refCost || 0).toFixed(2) }}</span></template>
          </el-table-column>
          <el-table-column label="税率%" width="75" align="right">
            <template #default="{ row }"><span class="num">{{ (Number(row.taxRate || 0) * 100).toFixed(0) }}%</span></template>
          </el-table-column>
          <el-table-column label="默认仓库" width="105" show-overflow-tooltip>
            <template #default="{ row }">{{ warehouseNameOf(row.defaultWhId) }}</template>
          </el-table-column>
          <el-table-column label="安全库存(下/上)" width="120" align="center">
            <template #default="{ row }">
              <span v-if="row.minStockQty != null || row.maxStockQty != null" class="num">
                {{ row.minStockQty ?? '-' }} / {{ row.maxStockQty ?? '-' }}
              </span>
              <span v-else>-</span>
            </template>
          </el-table-column>
          <el-table-column label="管理特性" width="120" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.batchManaged" size="small" effect="plain" style="margin-right: 3px">批号</el-tag>
              <el-tag v-if="row.shelfLifeManaged" size="small" type="warning" effect="plain" style="margin-right: 3px">保质期</el-tag>
              <el-tag v-if="row.serialManaged" size="small" type="success" effect="plain">序列号</el-tag>
              <span v-if="!row.batchManaged && !row.shelfLifeManaged && !row.serialManaged">-</span>
            </template>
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

    <!-- 新增/编辑商品（分 Tab 完整字段） -->
    <el-dialog v-model="dlg" :title="form.id ? '编辑商品' : '新增商品'" width="820px" top="5vh">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="基本信息" name="basic">
          <el-form :model="form" label-width="110px" class="two-col-form">
            <el-form-item v-if="archiveCodeMode !== 'MINIMAL'" label="商品编码">
              <el-input v-model="form.skuCode" :disabled="archiveCodeMode !== 'MANUAL'" :placeholder="archiveCodeMode === 'MANUAL' ? '请输入商品编码' : ''" />
            </el-form-item>
            <el-form-item label="商品名称" required><el-input v-model="form.skuName" /></el-form-item>
            <el-form-item label="规格型号"><el-input v-model="form.spec" placeholder="如：550ml*24瓶" /></el-form-item>
            <el-form-item label="商品别名"><el-input v-model="form.aliasName" /></el-form-item>
            <el-form-item label="助记码"><el-input v-model="form.mnemonicCode" placeholder="拼音首字母，便于开单速查" /></el-form-item>
            <el-form-item label="商品分类">
              <el-select v-model="form.categoryId" clearable style="width: 100%" placeholder="选择商品分类">
                <el-option v-for="c in categories" :key="c.id" :label="`${c.categoryCode} ${c.categoryName}`" :value="c.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="商品品牌">
              <el-select v-model="form.brandId" clearable filterable style="width: 100%" placeholder="选择品牌">
                <el-option v-for="b in brands" :key="b.id" :label="`${b.brandCode} ${b.brandName}`" :value="b.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="商品类型">
              <el-select v-model="form.skuType" style="width: 100%">
                <el-option label="库存商品" value="GOODS" />
                <el-option label="服务/劳务商品" value="SERVICE" />
                <el-option label="组合商品" value="BUNDLE" />
                <el-option label="赠品" value="GIFT" />
              </el-select>
            </el-form-item>
            <el-form-item label="计价方式">
              <el-select v-model="form.costingMethod" style="width: 100%">
                <el-option label="移动平均法" value="MOVING_AVG" />
                <el-option label="全月平均法" value="MONTH_AVG" />
                <el-option label="先进先出法" value="FIFO" />
                <el-option label="个别计价法" value="SPECIFIC" />
              </el-select>
            </el-form-item>
            <el-form-item label="默认供应商">
              <el-select v-model="form.defaultSupplierId" clearable filterable style="width: 100%" placeholder="选择常用供应商">
                <el-option v-for="s in suppliers" :key="s.id" :label="`${s.partnerCode} ${s.partnerName}`" :value="s.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="产地"><el-input v-model="form.originPlace" placeholder="如：浙江杭州" /></el-form-item>
            <el-form-item label="默认税率(%)">
              <el-input-number v-model="form.taxRatePct" :min="0" :max="100" :precision="2" style="width: 100%" />
            </el-form-item>
            <el-form-item label="税收分类编码"><el-input v-model="form.taxCategoryCode" placeholder="电子发票19位税收编码" /></el-form-item>
            <el-form-item label="商品备注" style="grid-column: 1 / -1">
              <el-input v-model="form.remark" type="textarea" :rows="2" />
            </el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="单位与条码" name="unit">
          <el-form :model="form" label-width="115px" class="two-col-form">
            <el-form-item label="主计量单位" required>
              <el-select v-model="form.baseUnitId" filterable style="width: 100%">
                <el-option v-for="u in units" :key="u.id" :label="u.unitCode ? `${u.unitCode} ${u.unitName}` : u.unitName" :value="u.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="启用多计量单位">
              <el-switch v-model="form.multiUnitEnabled" />
            </el-form-item>
            <el-form-item label="辅助计量单位1">
              <el-select v-model="form.auxUnitName" clearable filterable allow-create style="width: 100%" placeholder="如：箱">
                <el-option v-for="u in units" :key="u.id" :label="u.unitName" :value="u.unitName" />
              </el-select>
            </el-form-item>
            <el-form-item label="换算率(1辅=N主)">
              <el-input-number v-model="form.auxConvertRate" :min="0" :precision="4" style="width: 100%" placeholder="如：24" />
            </el-form-item>
            <el-form-item label="常用采购单位"><el-input v-model="form.purchaseUnitName" placeholder="留空同主单位" /></el-form-item>
            <el-form-item label="常用销售单位"><el-input v-model="form.saleUnitName" placeholder="留空同主单位" /></el-form-item>
            <el-form-item label="常用库存单位"><el-input v-model="form.stockUnitName" placeholder="留空同主单位" /></el-form-item>
            <el-form-item label="条码类型">
              <el-select v-model="form.barcodeType" style="width: 100%">
                <el-option label="EAN-13 国际商品条码" value="EAN13" />
                <el-option label="EAN-8 短条码" value="EAN8" />
                <el-option label="Code128 内部条码" value="CODE128" />
                <el-option label="自定义条码" value="CUSTOM" />
              </el-select>
            </el-form-item>
            <el-form-item label="主商品条码"><el-input v-model="form.barcode" placeholder="EAN-13 / 自定义条码" /></el-form-item>
            <el-form-item label="辅助条码"><el-input v-model="form.auxBarcode" placeholder="箱码 / 副条码" /></el-form-item>
            <el-form-item label="单品重量(kg)"><el-input-number v-model="form.weight" :min="0" :precision="4" style="width: 100%" /></el-form-item>
            <el-form-item label="单品体积(m³)"><el-input-number v-model="form.volume" :min="0" :precision="4" style="width: 100%" /></el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="价格信息" name="price">
          <el-form :model="form" label-width="115px" class="two-col-form">
            <el-form-item label="参考进价"><el-input-number v-model="form.refPurchasePrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="最近进价"><el-input-number v-model="form.lastPurchasePrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="参考成本"><el-input-number v-model="form.refCost" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="参考零售价"><el-input-number v-model="form.refSalePrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="批发价"><el-input-number v-model="form.wholesalePrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="一级代理价"><el-input-number v-model="form.tier1Price" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="二级代理价"><el-input-number v-model="form.tier2Price" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="会员价"><el-input-number v-model="form.memberPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="最低售价"><el-input-number v-model="form.minSalePrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="库存与批次" name="stock">
          <el-form :model="form" label-width="115px" class="two-col-form">
            <el-form-item label="默认仓库">
              <el-select v-model="form.defaultWhId" clearable filterable style="width: 100%" placeholder="选择默认收发仓库">
                <el-option v-for="w in warehouses" :key="w.id" :label="`${w.warehouseCode} ${w.warehouseName}`" :value="w.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="默认货位"><el-input v-model="form.binLocation" placeholder="如：A区-01-03" /></el-form-item>
            <el-form-item label="最低库存预警"><el-input-number v-model="form.minStockQty" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="最高库存预警"><el-input-number v-model="form.maxStockQty" :min="0" :precision="2" style="width: 100%" /></el-form-item>
            <el-form-item label="启用批次管理"><el-switch v-model="form.batchManaged" /></el-form-item>
            <el-form-item label="启用保质期管理"><el-switch v-model="form.shelfLifeManaged" /></el-form-item>
            <el-form-item v-if="form.shelfLifeManaged" label="保质期(天)">
              <el-input-number v-model="form.shelfLifeDays" :min="1" :precision="0" style="width: 100%" />
            </el-form-item>
            <el-form-item v-if="form.shelfLifeManaged" label="临期预警(天)">
              <el-input-number v-model="form.warningDays" :min="0" :precision="0" style="width: 100%" />
            </el-form-item>
            <el-form-item label="启用序列号(SN)"><el-switch v-model="form.serialManaged" /></el-form-item>
          </el-form>
        </el-tab-pane>

        <el-tab-pane v-if="customFields.length > 0" label="自定义属性" name="custom">
          <el-form label-width="115px" class="two-col-form">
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

    <!-- 新增商品分类 -->
    <el-dialog v-model="catDlg" title="新增商品分类" width="400px">
      <el-form :model="catForm" label-width="85px">
        <el-form-item v-if="catCodeMode !== 'MINIMAL'" label="分类编码">
          <el-input v-model="catForm.categoryCode" :disabled="catCodeMode !== 'MANUAL'" :placeholder="catCodeMode === 'MANUAL' ? '请输入分类编码' : ''" />
        </el-form-item>
        <el-form-item label="分类名称" required><el-input v-model="catForm.categoryName" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="catDlg = false">取消</el-button>
        <el-button type="primary" @click="saveCat">保存</el-button>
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

defineOptions({ name: 'SkusView' })

const {
  fields: customFields,
  listFields: customListFields,
  enumMap: customEnumMap,
  load: loadCustomFields,
  applyDefaults: applyCustomDefaults,
  validate: validateCustomFields,
  formatCell: formatCustomCell
} = useCustomFields('SKU')
const extForm = reactive<Record<string, any>>({})

const SKU_TYPE_MAP: Record<string, string> = {
  GOODS: '库存商品',
  INVENTORY: '库存商品',
  SERVICE: '服务商品',
  BUNDLE: '组合商品',
  GIFT: '赠品'
}
const COST_MAP: Record<string, string> = {
  MOVING_AVG: '移动平均法',
  MONTH_AVG: '全月平均法',
  MONTHLY_AVG: '全月平均法',
  FIFO: '先进先出法',
  SPECIFIC: '个别计价法'
}

const loading = ref(false)
const rows = ref<any[]>([])
const categories = ref<any[]>([])
const units = ref<any[]>([])
const brands = ref<any[]>([])
const warehouses = ref<any[]>([])
const suppliers = ref<any[]>([])
const activeCatId = ref<number | null>(null)
const keyword = ref('')
const showDisabled = ref(false)

const dlg = ref(false)
const activeTab = ref('basic')
const form = reactive<any>({})

const catDlg = ref(false)
const catForm = reactive<any>({ categoryCode: '', categoryName: '' })

function categoryNameOf(id?: number) {
  return categories.value.find((c) => c.id === id)?.categoryName || '00 未分类'
}
function unitNameOf(id?: number) {
  return units.value.find((u) => u.id === id)?.unitName || '-'
}
function brandNameOf(id?: number) {
  return brands.value.find((b) => b.id === id)?.brandName || '-'
}
function warehouseNameOf(id?: number) {
  return warehouses.value.find((w) => w.id === id)?.warehouseName || '-'
}

const filteredRows = computed(() =>
  rows.value.filter((r) => {
    if (!showDisabled.value && r.status === 'DISABLED') return false
    if (activeCatId.value === 0 && r.categoryId) return false
    if (activeCatId.value && activeCatId.value > 0 && r.categoryId !== activeCatId.value) return false
    return true
  })
)

async function load() {
  loading.value = true
  try {
    const [skuRes, catRes, unitRes, brandRes, whRes, supRes] = await Promise.all([
      http.get<ApiResponse<any>>('/skus', { params: { keyword: keyword.value || undefined, page: 1, size: 500 } }),
      http.get<ApiResponse<any[]>>('/sku-categories'),
      http.get<ApiResponse<any[]>>('/units', { params: { includeDisabled: false } }),
      http.get<ApiResponse<any[]>>('/brands'),
      http.get<ApiResponse<any[]>>('/warehouses', { params: { includeDisabled: false } }),
      http.get<ApiResponse<any>>('/partners', { params: { role: 'SUPPLIER', page: 1, size: 200 } })
    ])
    rows.value = skuRes.data.data?.items || []
    categories.value = catRes.data.data || []
    units.value = unitRes.data.data || []
    brands.value = brandRes.data.data || []
    warehouses.value = whRes.data.data || []
    suppliers.value = supRes.data.data?.items || []
  } finally {
    loading.value = false
  }
}

function defaultForm() {
  return {
    id: null, skuCode: '', skuName: '', spec: '', aliasName: '', mnemonicCode: '',
    barcode: '', auxBarcode: '', barcodeType: 'EAN13',
    categoryId: activeCatId.value && activeCatId.value > 0 ? activeCatId.value : (categories.value[0]?.id ?? null),
    brandId: null, skuType: 'GOODS', costingMethod: 'MOVING_AVG', originPlace: '', defaultSupplierId: null,
    baseUnitId: units.value[0]?.id ?? null, multiUnitEnabled: false, auxUnitId: null, auxConvertRate: null,
    auxUnitName: '', purchaseUnitName: '', saleUnitName: '', stockUnitName: '', weight: null, volume: null,
    refPurchasePrice: 0, lastPurchasePrice: 0, refSalePrice: 0, wholesalePrice: 0,
    tier1Price: 0, tier2Price: 0, memberPrice: 0, refCost: 0, minSalePrice: 0,
    taxRatePct: 0, taxCategoryCode: '', defaultWhId: warehouses.value[0]?.id ?? null, binLocation: '',
    minStockQty: null, maxStockQty: null, batchManaged: false, shelfLifeManaged: false,
    shelfLifeDays: null, warningDays: null, serialManaged: false, remark: '', status: 'ENABLED', version: null
  }
}

const archiveCodeMode = ref('AUTO')
const catCodeMode = ref('AUTO')

async function openDialog(row?: any) {
  activeTab.value = 'basic'
  Object.assign(
    form,
    row
      ? {
          ...defaultForm(),
          ...row,
          refPurchasePrice: Number(row.refPurchasePrice || 0),
          lastPurchasePrice: Number(row.lastPurchasePrice || 0),
          refSalePrice: Number(row.refSalePrice || 0),
          wholesalePrice: Number(row.wholesalePrice || 0),
          tier1Price: Number(row.tier1Price || 0),
          tier2Price: Number(row.tier2Price || 0),
          memberPrice: Number(row.memberPrice || 0),
          refCost: Number(row.refCost || 0),
          minSalePrice: Number(row.minSalePrice || 0),
          taxRatePct: Number((Number(row.taxRate || 0) * 100).toFixed(2)),
          auxConvertRate: row.auxConvertRate != null ? Number(row.auxConvertRate) : null,
          weight: row.weight != null ? Number(row.weight) : null,
          volume: row.volume != null ? Number(row.volume) : null,
          minStockQty: row.minStockQty != null ? Number(row.minStockQty) : null,
          maxStockQty: row.maxStockQty != null ? Number(row.maxStockQty) : null,
          multiUnitEnabled: Boolean(row.multiUnitEnabled),
          batchManaged: Boolean(row.batchManaged),
          shelfLifeManaged: Boolean(row.shelfLifeManaged),
          serialManaged: Boolean(row.serialManaged)
        }
      : defaultForm()
  )
  Object.keys(extForm).forEach((k) => delete extForm[k])
  if (row?.extJson) Object.assign(extForm, parseExtJson(row.extJson))
  applyCustomDefaults(extForm)
  dlg.value = true
  archiveCodeMode.value = await applyArchiveCode(form, 'skuCode', 'SKU', !row)
}

async function save() {
  if (!form.skuName?.trim()) return ElMessage.warning('请输入商品名称')
  if (!form.baseUnitId) return ElMessage.warning('请选择主计量单位')
  const cfErr = validateCustomFields(extForm)
  if (cfErr) return ElMessage.warning(cfErr)
  const payload = {
    ...form,
    taxRate: Number(((Number(form.taxRatePct || 0)) / 100).toFixed(6)),
    extJson: stringifyExtJson(extForm)
  }
  if (form.id) await http.put(`/skus/${form.id}`, payload)
  else await http.post('/skus', payload)
  ElMessage.success('商品已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/skus/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用商品' : '已启用商品')
  await load()
}

async function openCatDialog() {
  catForm.categoryCode = ''
  catForm.categoryName = ''
  catDlg.value = true
  catCodeMode.value = await applyArchiveCode(catForm, 'categoryCode', 'SKU_CATEGORY', true)
}

async function saveCat() {
  if (!catForm.categoryName.trim()) return ElMessage.warning('请输入分类名称')
  await http.post('/sku-categories', catForm)
  ElMessage.success('分类已新增')
  catDlg.value = false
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
