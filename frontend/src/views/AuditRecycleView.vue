<template>
  <div class="page-stack">
    <section class="syt-card main-card">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="单据草稿回收站（180天保留）" name="recycle">
          <div class="bar">
            <span class="tip">仅容纳草稿态软删单据，已过账单据严禁删除；支持一键恢复回草稿或彻底清理</span>
            <el-button size="small" @click="loadRecycle">刷新</el-button>
          </div>
          <el-table :data="recycleRows" v-loading="loadingRecycle" empty-text="回收站干干净净，暂无被删除草稿">
            <el-table-column prop="docNo" label="单据编号" min-width="180" />
            <el-table-column prop="docType" label="单据类型" width="140" />
            <el-table-column prop="bizDate" label="业务日期" width="120" />
            <el-table-column label="金额" width="130" align="right">
              <template #default="{ row }"><span class="num">¥ {{ Number(row.totalAmount || 0).toFixed(2) }}</span></template>
            </el-table-column>
            <el-table-column prop="deletedByName" label="删除人" width="110" />
            <el-table-column prop="deletedAt" label="删除时间" width="180" />
            <el-table-column label="操作" width="170" align="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="restoreDoc(row.id)">恢复草稿</el-button>
                <el-button link type="danger" @click="purgeDoc(row.id)">彻底清理</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="系统不可变审计日志" name="audit">
          <div class="bar">
            <div class="filters">
              <el-select v-model="moduleCode" clearable placeholder="全部模块" style="width: 150px" @change="loadAudit">
                <el-option label="SYSTEM" value="SYSTEM" />
                <el-option label="MASTER" value="MASTER" />
                <el-option label="INVENTORY" value="INVENTORY" />
                <el-option label="DOCUMENT" value="DOCUMENT" />
              </el-select>
              <el-input v-model="keyword" placeholder="搜索操作、对象或单号" clearable style="width: 220px" @keyup.enter="loadAudit" />
              <el-button size="small" @click="loadAudit">检索</el-button>
            </div>
            <span class="tip">Append-Only 审计流水，严禁修改与删除</span>
          </div>
          <el-table :data="auditRows" v-loading="loadingAudit">
            <el-table-column prop="createdAt" label="操作时间" width="180" />
            <el-table-column prop="moduleCode" label="模块" width="110" />
            <el-table-column prop="action" label="动作" width="160" />
            <el-table-column prop="entityType" label="实体类型" width="140" />
            <el-table-column prop="entityCode" label="单号/编码" min-width="180" />
            <el-table-column prop="operatorName" label="操作人" width="120" />
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse, type PageResult } from '../api/http'

const activeTab = ref('recycle')
const recycleRows = ref<any[]>([])
const auditRows = ref<any[]>([])
const loadingRecycle = ref(false)
const loadingAudit = ref(false)
const moduleCode = ref('')
const keyword = ref('')

async function loadRecycle() {
  loadingRecycle.value = true
  try {
    const res = await http.get<ApiResponse<any[]>>('/recycle-bin')
    recycleRows.value = res.data.data
  } finally {
    loadingRecycle.value = false
  }
}

async function restoreDoc(id: string) {
  await http.post(`/recycle-bin/${id}/restore`)
  ElMessage.success('草稿已恢复至原业务列表')
  await loadRecycle()
}

async function purgeDoc(id: string) {
  await ElMessageBox.confirm('彻底清理后将永久删除该草稿，无法恢复，是否继续？', '彻底清理确认', { type: 'warning' })
  await http.delete(`/recycle-bin/${id}/purge`)
  ElMessage.success('草稿已彻底清理')
  await loadRecycle()
}

async function loadAudit() {
  loadingAudit.value = true
  try {
    const res = await http.get<ApiResponse<PageResult<any>>>('/system/audit-logs', {
      params: { page: 1, size: 50, moduleCode: moduleCode.value || undefined, keyword: keyword.value || undefined }
    })
    auditRows.value = res.data.data.items
  } finally {
    loadingAudit.value = false
  }
}

onMounted(() => {
  loadRecycle()
  loadAudit()
})
</script>

<style scoped>
.page-stack { display: flex; flex-direction: column; gap: 16px; }
.main-card { padding: 18px 22px; }
.bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; gap: 12px; flex-wrap: wrap; }
.filters { display: flex; align-items: center; gap: 10px; }
.tip { font-size: 13px; color: #64748b; }
</style>
