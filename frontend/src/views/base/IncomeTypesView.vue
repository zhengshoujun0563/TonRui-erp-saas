<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">收入类型</div>
      <el-button type="primary" size="small" @click="openDialog()">新增收入类型</el-button>
    </div>

    <div class="hsy-split">
      <aside class="hsy-left-tree">
        <div class="hsy-tree-head"><span>收入分类</span></div>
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
            <el-input v-model="keyword" clearable size="small" placeholder="搜索收入编码 / 名称" style="width: 240px" />
            <el-checkbox v-model="showDisabled" size="small">显示停用收入类型</el-checkbox>
          </div>
          <span class="sub-cnt">共 {{ filteredRows.length }} 项收入类型</span>
        </div>

        <el-table :data="filteredRows" border stripe>
          <el-table-column prop="incomeCode" label="收入编码" width="120" />
          <el-table-column prop="incomeName" label="收入名称" min-width="180" />
          <el-table-column prop="categoryName" label="收入分类" width="130" />
          <el-table-column label="税率%" width="85" align="right">
            <template #default="{ row }"><span class="num">{{ Number(row.taxRate || 0).toFixed(2) }}%</span></template>
          </el-table-column>
          <el-table-column prop="subjectCode" label="财务科目" width="120">
            <template #default="{ row }">{{ row.subjectCode || '-' }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
          <el-table-column label="状态" width="80" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status !== 'DISABLED' ? 'success' : 'info'">
                {{ row.status !== 'DISABLED' ? '启用' : '停用' }}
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

    <el-dialog v-model="dlg" :title="form.id ? '编辑收入类型' : '新增收入类型'" width="500px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="收入编码"><el-input v-model="form.incomeCode" placeholder="留空自动编号" /></el-form-item>
        <el-form-item label="收入名称" required><el-input v-model="form.incomeName" placeholder="如：租金收入 / 废料回收" /></el-form-item>
        <el-form-item label="收入分类"><el-input v-model="form.categoryName" placeholder="00 未分类" /></el-form-item>
        <el-form-item label="默认税率%">
          <el-input-number v-model="form.taxRate" :min="0" :max="100" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="财务科目编码"><el-input v-model="form.subjectCode" placeholder="如：6051" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="2" /></el-form-item>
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
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'IncomeTypesView' })

const loading = ref(false)
const rows = ref<any[]>([])
const activeCategory = ref('ALL')
const keyword = ref('')
const showDisabled = ref(false)
const dlg = ref(false)
const form = reactive<any>({
  id: null, incomeCode: '', incomeName: '', categoryName: '00 未分类',
  taxRate: 0, subjectCode: '', remark: '', status: 'ENABLED'
})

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
      String(r.incomeCode || '').toLowerCase().includes(kw) ||
      String(r.incomeName || '').toLowerCase().includes(kw)
    )
  })
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/income-types')
    rows.value = data.data || []
  } finally {
    loading.value = false
  }
}

function openDialog(row?: any) {
  Object.assign(
    form,
    row
      ? { ...row, taxRate: Number(row.taxRate || 0) }
      : {
          id: null, incomeCode: '', incomeName: '', categoryName: '00 未分类',
          taxRate: 0, subjectCode: '', remark: '', status: 'ENABLED'
        }
  )
  dlg.value = true
}

async function save() {
  if (!form.incomeName?.trim()) return ElMessage.warning('请输入收入名称')
  if (form.id) await http.put(`/income-types/${form.id}`, form)
  else await http.post('/income-types', form)
  ElMessage.success('收入类型已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/income-types/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.sub-cnt { font-size: 13px; color: #6b7280; }
.num { font-variant-numeric: tabular-nums; }
</style>
