<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">系统操作日志</div>
      <el-button size="small" @click="exportCsv">导出</el-button>
    </div>

    <div class="log-filter-box">
      <div class="filter-row">
        <span class="lbl">操作时间</span>
        <el-radio-group v-model="quickRange" size="small" @change="applyQuickRange">
          <el-radio-button value="YESTERDAY">昨天</el-radio-button>
          <el-radio-button value="TODAY">今天</el-radio-button>
          <el-radio-button value="7D">近7天</el-radio-button>
          <el-radio-button value="30D">近1月</el-radio-button>
          <el-radio-button value="ALL">全部</el-radio-button>
        </el-radio-group>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          size="small"
          style="width: 240px"
        />
      </div>

      <div class="filter-row">
        <el-select v-model="moduleCode" clearable size="small" placeholder="模块" style="width: 130px">
          <el-option label="系统管理" value="SYSTEM" />
          <el-option label="基础信息" value="MASTER" />
          <el-option label="库存核算" value="INVENTORY" />
          <el-option label="安全审计" value="SECURITY" />
          <el-option label="平台运营" value="PLATFORM" />
        </el-select>
        <el-input v-model="keyword" clearable size="small" placeholder="编号 / 功能 / 备注" style="width: 190px" />
        <el-input v-model="actionCode" clearable size="small" placeholder="操作类型" style="width: 140px" />
        <el-input v-model="operatorName" clearable size="small" placeholder="用户" style="width: 130px" />
        <el-button type="primary" size="small" @click="onSearch">查询</el-button>
        <el-button size="small" @click="resetFilter">重置</el-button>
      </div>
    </div>

    <div class="log-table-wrap">
      <el-table :data="rows" border stripe>
        <el-table-column type="index" label="序号" width="58" align="center" />
        <el-table-column label="模块" width="100" align="center">
          <template #default="{ row }">{{ MODULE_MAP[row.moduleCode] || row.moduleCode }}</template>
        </el-table-column>
        <el-table-column prop="resourceType" label="功能/单据" width="130" />
        <el-table-column prop="resourceNo" label="编号" width="160" show-overflow-tooltip />
        <el-table-column prop="actionCode" label="操作类型" width="150" />
        <el-table-column prop="operatorName" label="用户" width="110" />
        <el-table-column label="用户IP" width="130">
          <template #default="{ row }">{{ row.clientIp || '127.0.0.1' }}</template>
        </el-table-column>
        <el-table-column label="设备名称" width="110">
          <template #default>电脑端 Web</template>
        </el-table-column>
        <el-table-column prop="summary" label="备注" min-width="200" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="操作时间" width="175" />
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openSnapshot(row)">快照</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager-row">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :total="total"
          :page-sizes="[20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="load"
          @size-change="load"
        />
      </div>
    </div>

    <el-drawer v-model="drawer" title="操作前后数据快照" size="520px">
      <div v-if="activeRow" class="snap-wrap">
        <div class="snap-head">{{ activeRow.moduleCode }} · {{ activeRow.actionCode }} · {{ activeRow.resourceNo }}</div>
        <h4>变更前 (before_json)</h4>
        <pre class="json-box">{{ formatJson(activeRow.beforeJson) }}</pre>
        <h4>变更后 (after_json)</h4>
        <pre class="json-box">{{ formatJson(activeRow.afterJson) }}</pre>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'AuditLogsView' })

const MODULE_MAP: Record<string, string> = {
  SYSTEM: '系统管理',
  MASTER: '基础信息',
  INVENTORY: '库存核算',
  SECURITY: '安全审计',
  PLATFORM: '平台管理'
}

const loading = ref(false)
const rows = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const quickRange = ref('ALL')
const dateRange = ref<[string, string] | null>(null)
const moduleCode = ref('')
const keyword = ref('')
const actionCode = ref('')
const operatorName = ref('')
const drawer = ref(false)
const activeRow = ref<any | null>(null)

function fmtDate(d: Date) {
  return d.toISOString().slice(0, 10)
}

function applyQuickRange() {
  const now = new Date()
  if (quickRange.value === 'ALL') {
    dateRange.value = null
  } else if (quickRange.value === 'TODAY') {
    const t = fmtDate(now)
    dateRange.value = [t, t]
  } else if (quickRange.value === 'YESTERDAY') {
    const y = new Date(now.getTime() - 86400000)
    const s = fmtDate(y)
    dateRange.value = [s, s]
  } else if (quickRange.value === '7D') {
    dateRange.value = [fmtDate(new Date(now.getTime() - 6 * 86400000)), fmtDate(now)]
  } else if (quickRange.value === '30D') {
    dateRange.value = [fmtDate(new Date(now.getTime() - 29 * 86400000)), fmtDate(now)]
  }
  onSearch()
}

function onSearch() {
  page.value = 1
  load()
}

function resetFilter() {
  quickRange.value = 'ALL'
  dateRange.value = null
  moduleCode.value = ''
  keyword.value = ''
  actionCode.value = ''
  operatorName.value = ''
  onSearch()
}

async function load() {
  loading.value = true
  try {
    const params: Record<string, any> = { page: page.value, size: size.value }
    if (moduleCode.value) params.moduleCode = moduleCode.value
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    if (actionCode.value.trim()) params.actionCode = actionCode.value.trim()
    if (operatorName.value.trim()) params.operatorName = operatorName.value.trim()
    if (dateRange.value) {
      params.dateFrom = dateRange.value[0]
      params.dateTo = dateRange.value[1]
    }
    const { data } = await http.get<ApiResponse<any>>('/system/audit-logs', { params })
    rows.value = data.data?.items || []
    total.value = data.data?.total || 0
  } finally {
    loading.value = false
  }
}

function openSnapshot(row: any) {
  activeRow.value = row
  drawer.value = true
}

function formatJson(raw: string | null) {
  if (!raw) return '（无快照内容）'
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

function exportCsv() {
  const header = ['模块', '功能/单据', '编号', '操作类型', '用户', 'IP', '操作时间', '备注']
  const lines = [header.join(',')]
  for (const r of rows.value) {
    lines.push([r.moduleCode, r.resourceType, r.resourceNo, r.actionCode, r.operatorName, r.clientIp || '', r.createdAt, (r.summary || '').replace(/,/g, ' ')].join(','))
  }
  const blob = new Blob(['\uFEFF' + lines.join('\n')], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = '系统操作日志.csv'
  a.click()
  URL.revokeObjectURL(url)
}

onMounted(load)
</script>

<style scoped>
.log-filter-box { padding: 12px 18px; border-bottom: 1px solid #edf1f7; display: flex; flex-direction: column; gap: 10px; }
.filter-row { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.lbl { font-size: 13px; color: #4b5563; font-weight: 600; }
.log-table-wrap { flex: 1; padding: 12px 18px 18px; overflow-y: auto; }
.pager-row { display: flex; justify-content: flex-end; margin-top: 12px; }
.snap-head { font-weight: 700; margin-bottom: 10px; color: #1f2937; }
.json-box { background: #f8fafc; border: 1px solid #e5eaf3; border-radius: 6px; padding: 10px; font-size: 12px; overflow-x: auto; }
</style>
