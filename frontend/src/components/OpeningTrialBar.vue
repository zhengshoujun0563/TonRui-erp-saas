<template>
  <div class="trial-bar">
    <div class="trial-left">
      <div class="status-line">
        <el-tag :type="isEnabled ? 'success' : 'warning'" effect="dark" size="small">
          {{ isEnabled ? '账套已正式启用（期初已锁定）' : '待初始化建账' }}
        </el-tag>
        <span class="cutoff-hint" v-if="isEnabled && summary.initCutoffDate">
          期初截止日：{{ summary.initCutoffDate }}（次日起正式入账）
        </span>
        <span class="cutoff-hint" v-else>
          录完「往来期初」「库存期初」「现金银行期初」后，选择建账截止日点击正式启用，次日起入账生效
        </span>
      </div>

      <div class="metrics">
        <div class="metric">
          <span>库存期初总额</span>
          <strong class="num">¥ {{ fmt(summary.inventoryTotalCost) }}</strong>
        </div>
        <div class="metric">
          <span>期初应收 / 预收</span>
          <strong class="num">¥ {{ fmt(summary.arTotal) }} / {{ fmt(summary.preArTotal) }}</strong>
        </div>
        <div class="metric">
          <span>期初应付 / 预付</span>
          <strong class="num">¥ {{ fmt(summary.apTotal) }} / {{ fmt(summary.preApTotal) }}</strong>
        </div>
        <div class="metric">
          <span>现金银行期初</span>
          <strong class="num">¥ {{ fmt(summary.cashTotalBalance) }}</strong>
        </div>
      </div>
    </div>

    <div class="trial-right" v-if="!isEnabled">
      <el-date-picker
        v-model="cutoffDate"
        type="date"
        value-format="YYYY-MM-DD"
        size="small"
        placeholder="建账截止日"
        style="width: 145px"
      />
      <el-button type="primary" :loading="enabling" @click="handleEnable">
        正式启用账套
      </el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, newIdempotencyKey, type ApiResponse } from '../api/http'
import { useAuthStore } from '../stores/auth'

const emit = defineEmits<{ (e: 'status-change', enabled: boolean): void }>()

const auth = useAuthStore()
const enabling = ref(false)
const cutoffDate = ref(new Date().toISOString().slice(0, 10))
const summary = reactive({
  initStatus: 'UNINITIALIZED',
  initCutoffDate: '',
  inventoryTotalCost: 0,
  arTotal: 0,
  preArTotal: 0,
  apTotal: 0,
  preApTotal: 0,
  cashTotalBalance: 0
})

const isEnabled = computed(() => summary.initStatus === 'ENABLED')

function fmt(v: number | string | null | undefined) {
  return Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

async function refresh() {
  const { data } = await http.get<ApiResponse<any>>('/system/init/trial-balance')
  if (data.data) {
    Object.assign(summary, data.data)
    if (data.data.initCutoffDate) cutoffDate.value = data.data.initCutoffDate
    emit('status-change', data.data.initStatus === 'ENABLED')
  }
}

async function handleEnable() {
  await ElMessageBox.confirm(
    `确认以「${cutoffDate.value}」为期初截止日正式启用账套？启用后三类期初将原子落入正式库存与资金往来台账并永久锁定不可修改，次日起正式业务单据开始入账。`,
    '正式启用账套确认',
    { type: 'warning', confirmButtonText: '确认启用', cancelButtonText: '再检查一下' }
  )
  enabling.value = true
  try {
    await http.post(
      '/system/init/enable',
      { initCutoffDate: cutoffDate.value },
      { headers: { 'Idempotency-Key': newIdempotencyKey() } }
    )
    ElMessage.success('账套正式启用成功！三类期初已全部落入正式台账并锁定')
    await auth.fetchMe()
    await refresh()
  } finally {
    enabling.value = false
  }
}

defineExpose({ refresh, isEnabled })
onMounted(refresh)
</script>

<style scoped>
.trial-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  padding: 14px 18px;
  margin-bottom: 16px;
  background: linear-gradient(135deg, #ffffff 0%, #f5f9ff 100%);
  border: 1px solid #dbeafe;
  border-radius: 12px;
}
.status-line {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.cutoff-hint {
  font-size: 12.5px;
  color: #475569;
}
.metrics {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
}
.metric {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.metric span {
  font-size: 11.5px;
  color: #64748b;
}
.metric strong {
  font-size: 14.5px;
  color: #0f172a;
}
.trial-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
</style>
