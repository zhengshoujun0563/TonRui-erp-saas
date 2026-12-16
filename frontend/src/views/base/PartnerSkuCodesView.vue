<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">往来单位商品编码</div>
      <el-button type="primary" size="small" @click="openDialog()">新增对应关系</el-button>
    </div>

    <div class="psc-body">
      <el-tabs v-model="activeMode">
        <el-tab-pane label="按往来单位 + 商品" name="PARTNER" />
        <el-tab-pane label="按往来单位分类 + 商品" name="PARTNER_CATEGORY" />
      </el-tabs>

      <div class="hsy-toolbar" style="padding: 0 0 10px">
        <div class="hsy-toolbar-left">
          <el-input v-model="keyword" clearable size="small" placeholder="搜索往来单位 / 商品 / 对方商品编码" style="width: 280px" />
        </div>
        <span class="sub-cnt">共 {{ filteredRows.length }} 条映射关系</span>
      </div>

      <el-table :data="filteredRows" border stripe>
        <el-table-column type="index" label="序号" width="58" align="center" />
        <el-table-column :label="activeMode === 'PARTNER' ? '往来单位' : '往来单位分类'" width="160">
          <template #default="{ row }">
            {{ activeMode === 'PARTNER' ? partnerNameOf(row.partnerId) : (row.partnerCatName || '00 未分类') }}
          </template>
        </el-table-column>
        <el-table-column label="商品" min-width="150">
          <template #default="{ row }">{{ skuOf(row.skuId)?.skuName || '-' }}</template>
        </el-table-column>
        <el-table-column label="商品编码" width="110">
          <template #default="{ row }">{{ skuOf(row.skuId)?.skuCode || '-' }}</template>
        </el-table-column>
        <el-table-column label="规格型号" width="100">
          <template #default="{ row }">{{ skuOf(row.skuId)?.spec || '-' }}</template>
        </el-table-column>
        <el-table-column label="计量单位" width="80" align="center">
          <template #default="{ row }">{{ row.unitName || unitNameOf(skuOf(row.skuId)?.baseUnitId) }}</template>
        </el-table-column>
        <el-table-column prop="partnerSkuCode" label="对方商品编码" width="130" />
        <el-table-column prop="partnerSkuName" label="对方商品名称" min-width="140" />
        <el-table-column prop="partnerSkuSpec" label="对方规格" width="110">
          <template #default="{ row }">{{ row.partnerSkuSpec || '-' }}</template>
        </el-table-column>
        <el-table-column prop="partnerBarcode" label="对方条形码" width="130">
          <template #default="{ row }">{{ row.partnerBarcode || '-' }}</template>
        </el-table-column>
        <el-table-column label="协议单价" width="100" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.agreedPrice != null ? Number(row.agreedPrice).toFixed(2) : '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip />
        <el-table-column label="操作" width="120" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDialog(row)">编辑</el-button>
            <el-button link type="danger" @click="removeRow(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑映射' : '新增往来单位商品编码'" width="560px">
      <el-form :model="form" label-width="130px">
        <el-form-item label="映射维度">
          <el-radio-group v-model="form.mappingMode">
            <el-radio value="PARTNER">按往来单位</el-radio>
            <el-radio value="PARTNER_CATEGORY">按往来单位分类</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.mappingMode === 'PARTNER'" label="往来单位" required>
          <el-select v-model="form.partnerId" filterable style="width: 100%">
            <el-option v-for="p in partners" :key="p.id" :label="`${p.partnerCode} ${p.partnerName}`" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item v-else label="往来单位分类" required>
          <el-input v-model="form.partnerCatName" placeholder="如：商超连锁 / 批发客户" />
        </el-form-item>
        <el-form-item label="对应商品" required>
          <el-select v-model="form.skuId" filterable style="width: 100%">
            <el-option v-for="s in skus" :key="s.id" :label="`${s.skuCode} ${s.skuName}`" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="对方商品编码" required>
          <el-input v-model="form.partnerSkuCode" placeholder="客户/供应商内部SKU编码" />
        </el-form-item>
        <el-form-item label="对方商品名称">
          <el-input v-model="form.partnerSkuName" placeholder="可选，用于打印对方货号清单" />
        </el-form-item>
        <el-form-item label="对方规格型号">
          <el-input v-model="form.partnerSkuSpec" placeholder="对方系统中的规格描述" />
        </el-form-item>
        <el-form-item label="对方条形码">
          <el-input v-model="form.partnerBarcode" placeholder="对方内部条码" />
        </el-form-item>
        <el-form-item label="协议单价">
          <el-input-number v-model="form.agreedPrice" :min="0" :precision="4" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'PartnerSkuCodesView' })

const loading = ref(false)
const activeMode = ref<'PARTNER' | 'PARTNER_CATEGORY'>('PARTNER')
const keyword = ref('')
const rows = ref<any[]>([])
const partners = ref<any[]>([])
const skus = ref<any[]>([])
const units = ref<any[]>([])
const dlg = ref(false)

const form = reactive<any>({
  id: null, mappingMode: 'PARTNER', partnerId: null, partnerCatName: '', skuId: null,
  unitName: '', partnerSkuCode: '', partnerSkuName: '', partnerSkuSpec: '',
  partnerBarcode: '', agreedPrice: null, remark: ''
})

function partnerNameOf(id?: number) {
  return partners.value.find((p) => p.id === id)?.partnerName || '-'
}
function skuOf(id?: number) {
  return skus.value.find((s) => s.id === id)
}
function unitNameOf(id?: number) {
  return units.value.find((u) => u.id === id)?.unitName || '-'
}

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if ((r.mappingMode || 'PARTNER') !== activeMode.value) return false
    if (!kw) return true
    const s = skuOf(r.skuId)
    return (
      String(r.partnerSkuCode || '').toLowerCase().includes(kw) ||
      String(r.partnerSkuName || '').toLowerCase().includes(kw) ||
      String(r.partnerBarcode || '').toLowerCase().includes(kw) ||
      String(s?.skuName || '').toLowerCase().includes(kw) ||
      partnerNameOf(r.partnerId).toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const [mRes, pRes, sRes, uRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/partner-sku-codes'),
      http.get<ApiResponse<any>>('/partners?page=1&size=500'),
      http.get<ApiResponse<any>>('/skus?page=1&size=500'),
      http.get<ApiResponse<any[]>>('/units')
    ])
    rows.value = mRes.data.data || []
    partners.value = pRes.data.data?.items || []
    skus.value = sRes.data.data?.items || []
    units.value = uRes.data.data || []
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
          agreedPrice: row.agreedPrice != null ? Number(row.agreedPrice) : null
        }
      : {
          id: null, mappingMode: activeMode.value, partnerId: partners.value[0]?.id ?? null,
          partnerCatName: '', skuId: skus.value[0]?.id ?? null, unitName: '',
          partnerSkuCode: '', partnerSkuName: '', partnerSkuSpec: '',
          partnerBarcode: '', agreedPrice: null, remark: ''
        }
  )
  dlg.value = true
}

async function save() {
  if (!form.skuId || !form.partnerSkuCode?.trim()) return ElMessage.warning('请选择商品并填写对方商品编码')
  const s = skuOf(form.skuId)
  form.unitName = unitNameOf(s?.baseUnitId)
  if (form.id) await http.put(`/partner-sku-codes/${form.id}`, form)
  else await http.post('/partner-sku-codes', form)
  ElMessage.success('映射关系已保存')
  dlg.value = false
  await load()
}

async function removeRow(row: any) {
  await ElMessageBox.confirm('确认删除该往来单位商品编码映射？', '删除确认', { type: 'warning' })
  await http.delete(`/partner-sku-codes/${row.id}`)
  ElMessage.success('已删除')
  await load()
}

onMounted(load)
</script>

<style scoped>
.psc-body { flex: 1; padding: 10px 18px 18px; overflow-y: auto; }
.sub-cnt { font-size: 13px; color: #6b7280; }
.num { font-variant-numeric: tabular-nums; }
</style>
