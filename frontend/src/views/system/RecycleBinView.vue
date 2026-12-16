<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">单据回收站</div>
      <el-button size="small" @click="load">刷新</el-button>
    </div>

    <div class="hsy-tip-banner warn">
      <span>⚠</span>
      <span>单据回收站仅保留近六个月的数据，过期后数据会自动清除（已审核过账单据禁止删除，仅草稿单可移入回收站）。</span>
    </div>

    <div class="hsy-split" style="margin-top: 10px">
      <!-- 左侧全部单据树（1:1 复刻好生意单据回收站） -->
      <aside class="hsy-left-tree rb-tree">
        <div
          class="hsy-tree-item"
          :class="{ active: activeDocType === 'ALL' }"
          @click="activeDocType = 'ALL'"
        >
          <span>全部单据</span>
          <span class="cnt">{{ rows.length }}</span>
        </div>
        <div v-for="grp in DOC_TREE" :key="grp.module" class="tree-group">
          <div class="tree-group-title">{{ grp.module }}</div>
          <div
            v-for="d in grp.items"
            :key="d.code"
            class="hsy-tree-item"
            :class="{ active: activeDocType === d.code }"
            @click="activeDocType = d.code"
          >
            <span>{{ d.label }}</span>
          </div>
        </div>
      </aside>

      <!-- 右侧回收站筛选与明细表 -->
      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input v-model="keyword" clearable size="small" placeholder="单据编号" style="width: 200px" />
            <el-button type="primary" size="small" @click="load">查询</el-button>
          </div>
        </div>

        <el-table :data="filteredRows" border stripe empty-text="回收站当前为空">
          <el-table-column label="单据类型" width="140">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ docLabelOf(row.docType) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="docNo" label="单据编号" width="200" />
          <el-table-column prop="deletedAt" label="删除时间" width="180" />
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag size="small" type="warning">{{ row.status === 'RECYCLED' ? '回收站' : row.status }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" min-width="180" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="restoreDoc(row)">恢复为草稿</el-button>
              <el-button link type="danger" @click="purgeDoc(row)">彻底删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'RecycleBinView' })

const DOC_TREE = [
  {
    module: '采购管理',
    items: [
      { code: 'PR', label: '采购申请单' },
      { code: 'PO', label: '采购订单' },
      { code: 'PUR_RECEIPT', label: '进货单' }
    ]
  },
  {
    module: '销售管理',
    items: [
      { code: 'SAL_QUOTE', label: '销售报价单' },
      { code: 'SO', label: '销售订单' },
      { code: 'SAL_DELIVERY', label: '销货单' }
    ]
  },
  {
    module: '库存核算',
    items: [
      { code: 'INV_OTHER_IN', label: '其他入库单' },
      { code: 'INV_OTHER_OUT', label: '其他出库单' },
      { code: 'INV_TRANSFER', label: '调拨单' },
      { code: 'INV_STOCKTAKE', label: '盘点单' },
      { code: 'INV_COST_ADJ', label: '成本调整单' }
    ]
  }
]

const loading = ref(false)
const rows = ref<any[]>([])
const activeDocType = ref('ALL')
const keyword = ref('')

function docLabelOf(code: string) {
  for (const g of DOC_TREE) {
    const f = g.items.find((i) => i.code === code)
    if (f) return f.label
  }
  return code
}

const filteredRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return rows.value.filter((r) => {
    if (activeDocType.value !== 'ALL' && r.docType !== activeDocType.value) return false
    if (kw && !String(r.docNo || '').toLowerCase().includes(kw)) return false
    return true
  })
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/recycle-bin')
    rows.value = data.data || []
  } finally {
    loading.value = false
  }
}

async function restoreDoc(row: any) {
  await http.post(`/recycle-bin/${row.id}/restore`)
  ElMessage.success(`单据 ${row.docNo} 已恢复为草稿状态`)
  await load()
}

async function purgeDoc(row: any) {
  await ElMessageBox.confirm(`彻底删除后单据 ${row.docNo} 将无法恢复，确认继续？`, '彻底删除确认', { type: 'warning' })
  await http.delete(`/recycle-bin/${row.id}`)
  ElMessage.success(`已彻底清理 ${row.docNo}`)
  await load()
}

onMounted(load)
</script>

<style scoped>
.rb-tree { overflow-y: auto; }
.tree-group { margin-top: 8px; }
.tree-group-title { font-size: 12px; font-weight: 700; color: #8c95a6; padding: 4px 10px; }
.cnt { font-size: 11px; color: #9ca3af; }
</style>
