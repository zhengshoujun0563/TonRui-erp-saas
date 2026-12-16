<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">企业授权管理</div>
      <div class="hsy-toolbar-right">
        <el-tag type="primary" effect="plain">
          {{ info.planCode === 'STANDARD' ? '生意通 · 标准版' : info.planCode }} · 已用 {{ info.usedSeats }} / {{ info.maxSeats }} 席
        </el-tag>
        <el-button size="small" @click="load">刷新</el-button>
      </div>
    </div>

    <div class="hsy-split">
      <!-- 左侧 1:1 对齐好生意类型切页：全部类型 / 标准用户 / 代客下单 -->
      <aside class="hsy-left-tree">
        <div
          v-for="t in USER_TYPES"
          :key="t.key"
          class="hsy-tree-item"
          :class="{ active: activeType === t.key }"
          @click="activeType = t.key"
        >
          <span>{{ t.label }}</span>
        </div>
      </aside>

      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input
              v-model="keyword"
              clearable
              size="small"
              placeholder="搜索用户名称/手机号"
              style="width: 240px"
            />
          </div>
          <div class="hsy-toolbar-right">
            <span class="muted">共 {{ filteredItems.length }} 条授权记录</span>
          </div>
        </div>

        <el-table :data="filteredItems" border stripe>
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column label="头像" width="68" align="center">
            <template #default="{ row }">
              <div class="hsy-avatar">{{ (row.displayName || '用').slice(-2) }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="displayName" label="用户名称" min-width="140" />
          <el-table-column label="手机号" width="140">
            <template #default="{ row }">{{ row.mobile || '-' }}</template>
          </el-table-column>
          <el-table-column label="用户类型" width="110" align="center">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ row.seatType === 'STANDARD' ? '标准用户' : row.seatType }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="授权角色" min-width="180">
            <template #default="{ row }">
              <el-tag v-for="r in row.roleNames" :key="r" size="small" style="margin-right: 4px">{{ r }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="viewDetail(row)">查看授权明细</el-button>
              <el-button link type="danger" :disabled="row.isOwner" @click="kickMember(row)">强踢下线</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <el-drawer v-model="detailDrawer" title="用户授权明细" size="420px">
      <div v-if="detailRow" class="detail-box">
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item label="用户名称">{{ detailRow.displayName }}</el-descriptions-item>
          <el-descriptions-item label="登录账号">{{ detailRow.username }}</el-descriptions-item>
          <el-descriptions-item label="用户类型">标准用户</el-descriptions-item>
          <el-descriptions-item label="授权角色">{{ (detailRow.roleNames || []).join('、') || '-' }}</el-descriptions-item>
          <el-descriptions-item label="账号状态">{{ detailRow.status === 'ACTIVE' ? '正常授权中' : '已停用' }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'EnterpriseLicenseView' })

const USER_TYPES = [
  { key: 'ALL', label: '全部类型' },
  { key: 'STANDARD', label: '标准用户' },
  { key: 'AGENT_ORDER', label: '代客下单' }
]

const loading = ref(false)
const activeType = ref('ALL')
const keyword = ref('')
const detailDrawer = ref(false)
const detailRow = ref<any | null>(null)

const info = reactive({
  planCode: 'STANDARD',
  maxSeats: 0,
  usedSeats: 0,
  remainingSeats: 0,
  items: [] as any[]
})

const filteredItems = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return info.items.filter((it) => {
    if (activeType.value === 'AGENT_ORDER') return false
    if (kw) {
      return (
        String(it.displayName || '').toLowerCase().includes(kw) ||
        String(it.username || '').toLowerCase().includes(kw) ||
        String(it.mobile || '').toLowerCase().includes(kw)
      )
    }
    return true
  })
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any>>('/system/members')
    Object.assign(info, data.data || {})
  } finally {
    loading.value = false
  }
}

function viewDetail(row: any) {
  detailRow.value = row
  detailDrawer.value = true
}

async function kickMember(row: any) {
  await ElMessageBox.confirm(`确认强制吊销「${row.displayName}（${row.username}）」的全部在线会话？`, '强制下线确认', {
    type: 'warning'
  })
  await http.post(`/auth/sessions/${row.memberId}/kick`)
  ElMessage.success(`已强制踢下线 ${row.displayName}`)
}

onMounted(load)
</script>

<style scoped>
.hsy-avatar {
  width: 28px; height: 28px; border-radius: 50%; margin: 0 auto;
  background: #1a8cff; color: #fff; font-size: 11px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.muted { font-size: 12.5px; color: #8c95a6; }
</style>
