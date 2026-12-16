<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">条码管理</div>
      <div class="hsy-toolbar-right">
        <el-button size="small" @click="autoFillMissing">一键为无条码商品生成内部条码</el-button>
      </div>
    </div>

    <div class="hsy-tip-banner" style="margin-top: 10px">
      <span>ℹ</span>
      <span>支持按条码、商品编码、名称、规格型号与别名快速检索并维护商品条形码，维护完成后扫码开单与出入库即刻生效。</span>
    </div>

    <div class="bc-body">
      <div class="hsy-toolbar" style="padding: 0 0 12px">
        <div class="hsy-toolbar-left">
          <el-input
            v-model="keyword"
            clearable
            size="small"
            placeholder="搜索条码 / 商品编码 / 商品名称 / 规格型号 / 别名"
            style="width: 320px"
            @keyup.enter="load"
          />
          <el-checkbox v-model="onlyMissing" size="small">仅看未设置条码</el-checkbox>
          <el-button size="small" @click="load">查询</el-button>
        </div>
        <span class="sub-cnt">共 {{ filteredRows.length }} 条商品条码记录</span>
      </div>

      <el-table :data="filteredRows" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column label="主条形码" width="170">
          <template #default="{ row }">
            <code v-if="row.barcode" class="bc-code">{{ row.barcode }}</code>
            <span v-else class="bc-empty">未设置</span>
          </template>
        </el-table-column>
        <el-table-column label="辅助条码" width="150">
          <template #default="{ row }">
            <code v-if="row.auxBarcode" class="bc-code">{{ row.auxBarcode }}</code>
            <span v-else class="bc-empty">-</span>
          </template>
        </el-table-column>
        <el-table-column label="条码类型" width="100" align="center">
          <template #default="{ row }">{{ BARCODE_TYPE_MAP[row.barcodeType] || row.barcodeType || 'EAN13' }}</template>
        </el-table-column>
        <el-table-column prop="skuCode" label="商品编码" width="120" />
        <el-table-column prop="skuName" label="商品名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="spec" label="规格型号" width="120" />
        <el-table-column label="计量单位" width="90" align="center">
          <template #default="{ row }">{{ unitNameOf(row.baseUnitId) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">维护条码</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" title="维护商品条形码" width="480px">
      <el-form label-width="100px">
        <el-form-item label="商品">{{ activeSku?.skuCode }} · {{ activeSku?.skuName }}</el-form-item>
        <el-form-item label="主条形码">
          <el-input v-model="editBarcode" placeholder="输入 EAN-13 或自定义条码" />
        </el-form-item>
        <el-form-item label="辅助条码">
          <el-input v-model="editAuxBarcode" placeholder="箱码 / 副条码，可选" />
        </el-form-item>
        <el-form-item label="条码类型">
          <el-select v-model="editBarcodeType" style="width: 100%">
            <el-option label="EAN-13" value="EAN13" />
            <el-option label="EAN-8" value="EAN8" />
            <el-option label="CODE128" value="CODE128" />
            <el-option label="自定义" value="CUSTOM" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="saveBarcode">保存条码</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'BarcodesView' })

const BARCODE_TYPE_MAP: Record<string, string> = {
  EAN13: 'EAN-13',
  EAN8: 'EAN-8',
  CODE128: 'CODE128',
  CUSTOM: '自定义'
}

const loading = ref(false)
const rows = ref<any[]>([])
const units = ref<any[]>([])
const keyword = ref('')
const onlyMissing = ref(false)
const dlg = ref(false)
const activeSku = ref<any | null>(null)
const editBarcode = ref('')
const editAuxBarcode = ref('')
const editBarcodeType = ref('EAN13')

function unitNameOf(id?: number) {
  return units.value.find((u) => u.id === id)?.unitName || '-'
}

const filteredRows = computed(() =>
  rows.value.filter((r) => (onlyMissing.value ? !r.barcode : true))
)

async function load() {
  loading.value = true
  try {
    const [skuRes, uRes] = await Promise.all([
      http.get<ApiResponse<any>>('/skus', { params: { keyword: keyword.value || undefined, page: 1, size: 500 } }),
      http.get<ApiResponse<any[]>>('/units')
    ])
    rows.value = skuRes.data.data?.items || []
    units.value = uRes.data.data || []
  } finally {
    loading.value = false
  }
}

function openEdit(row: any) {
  activeSku.value = row
  editBarcode.value = row.barcode || ''
  editAuxBarcode.value = row.auxBarcode || ''
  editBarcodeType.value = row.barcodeType || 'EAN13'
  dlg.value = true
}

async function saveBarcode() {
  if (!activeSku.value) return
  await http.put(`/skus/${activeSku.value.id}/barcode`, {
    barcode: editBarcode.value.trim(),
    auxBarcode: editAuxBarcode.value.trim() || null,
    barcodeType: editBarcodeType.value
  })
  ElMessage.success('条形码已更新')
  dlg.value = false
  await load()
}

async function autoFillMissing() {
  const missing = rows.value.filter((r) => !r.barcode)
  if (!missing.length) return ElMessage.info('当前所有商品均已维护条形码')
  for (const s of missing) {
    const generated = '690' + String(1000000000 + Number(s.id)).slice(-10)
    await http.put(`/skus/${s.id}/barcode`, { barcode: generated, barcodeType: 'CUSTOM' })
  }
  ElMessage.success(`已为 ${missing.length} 个商品自动生成内部条码`)
  await load()
}

onMounted(load)
</script>

<style scoped>
.bc-body { flex: 1; padding: 12px 18px 18px; overflow-y: auto; }
.bc-code { background: #f3f6fb; padding: 2px 8px; border-radius: 4px; font-family: ui-monospace, monospace; color: #1f2937; }
.bc-empty { color: #b0b8c5; font-size: 12px; }
.sub-cnt { font-size: 13px; color: #6b7280; }
</style>
