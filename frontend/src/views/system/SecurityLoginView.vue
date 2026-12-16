<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">安全登录设置</div>
      <el-button type="primary" :loading="saving" @click="save">保存策略</el-button>
    </div>

    <div class="hsy-split">
      <!-- 左侧企业账套列表（1:1 复刻好生意安全登录设置） -->
      <aside class="hsy-left-tree">
        <div class="tree-head">企业账套 (1)</div>
        <div class="hsy-tree-item active">
          <span>{{ auth.user?.tenantName || '当前企业账套' }}</span>
        </div>
      </aside>

      <section class="hsy-right-main sec-right">
        <div class="sec-desc">
          设置当前账套下的指定控制对象与访问时间限制（老板角色始终豁免时间限制，防止误锁账套）。
        </div>

        <!-- 1. 登录时间控制 -->
        <div class="sec-card">
          <div class="sec-card-head">
            <div class="sec-card-title">
              <span>登录时间控制</span>
              <el-switch v-model="form.enabled" style="margin-left: 12px" />
            </div>
            <el-button size="small" type="primary" plain @click="ruleDialog = true">编辑规则</el-button>
          </div>

          <el-table :data="ruleRows" border size="small">
            <el-table-column type="index" label="序号" width="60" align="center" />
            <el-table-column prop="applyScope" label="适用用户" width="160" />
            <el-table-column prop="weekdays" label="允许登录星期" min-width="180" />
            <el-table-column prop="timeRange" label="允许登录时段" width="150" align="center" />
            <el-table-column prop="exceptUser" label="例外用户" width="130" />
            <el-table-column label="状态" width="90" align="center">
              <template #default>
                <el-tag size="small" :type="form.enabled ? 'success' : 'info'">
                  {{ form.enabled ? '已启用' : '未启用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90" align="center">
              <template #default>
                <el-button link type="primary" @click="ruleDialog = true">修改</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <!-- 2. 会话空闲超时控制 -->
        <div class="sec-card">
          <div class="sec-card-head">
            <div class="sec-card-title">会话空闲超时自动登出</div>
          </div>
          <div class="sec-inline">
            <span>连续无操作超过</span>
            <el-input-number v-model="form.sessionTimeoutMin" :min="15" :max="1440" :step="15" size="small" />
            <span>分钟后自动退出登录（保障公共终端与财务数据安全）。</span>
          </div>
        </div>

        <!-- 3. 登录IP管理 & 浏览器设备管理 -->
        <div class="sec-card">
          <div class="sec-card-head">
            <div class="sec-card-title">登录IP管理 &amp; 浏览器设备管理</div>
          </div>
          <div class="sec-hint-list">
            <div>• 所有登录与关键操作均自动记录客户端 IP 与设备信息，可在 <el-button link type="primary" @click="router.push('/system/audit-logs')">系统操作日志</el-button> 追溯审计。</div>
            <div>• 如遇员工离职或终端遗失，可前往 <el-button link type="primary" @click="router.push('/system/enterprise-license')">企业授权管理</el-button> 一键强踢下线，实时吊销会话。</div>
          </div>
        </div>
      </section>
    </div>

    <!-- 编辑登录时间规则弹窗 -->
    <el-dialog v-model="ruleDialog" title="登录时间控制规则" width="520px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="启用控制">
          <el-switch v-model="form.enabled" />
        </el-form-item>
        <el-form-item label="适用用户">
          <el-radio-group v-model="form.applyMode">
            <el-radio value="ALL_EXCEPT_OWNER">除老板外全部成员</el-radio>
            <el-radio value="ALL">全部成员</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="允许星期">
          <el-checkbox-group v-model="selectedDays">
            <el-checkbox v-for="d in DAYS" :key="d.val" :value="d.val">{{ d.label }}</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="允许时段">
          <div style="display: flex; align-items: center; gap: 8px">
            <el-time-select v-model="form.startTime" start="00:00" step="00:30" end="23:30" style="width: 140px" />
            <span>至</span>
            <el-time-select v-model="form.endTime" start="00:30" step="00:30" end="23:59" style="width: 140px" />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="ruleDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveAndClose">保存生效</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'
import { useAuthStore } from '../../stores/auth'

defineOptions({ name: 'SecurityLoginView' })

const auth = useAuthStore()
const router = useRouter()

const DAYS = [
  { val: '1', label: '周一' },
  { val: '2', label: '周二' },
  { val: '3', label: '周三' },
  { val: '4', label: '周四' },
  { val: '5', label: '周五' },
  { val: '6', label: '周六' },
  { val: '7', label: '周日' }
]

const loading = ref(false)
const saving = ref(false)
const ruleDialog = ref(false)
const selectedDays = ref<string[]>(['1', '2', '3', '4', '5'])

const form = reactive({
  enabled: false,
  startTime: '08:30',
  endTime: '19:30',
  applyMode: 'ALL_EXCEPT_OWNER',
  sessionTimeoutMin: 120
})

const ruleRows = computed(() => [
  {
    applyScope: form.applyMode === 'ALL_EXCEPT_OWNER' ? '除老板外全部成员' : '全部成员',
    weekdays: selectedDays.value
      .map((d) => DAYS.find((x) => x.val === d)?.label || d)
      .join('、') || '未勾选',
    timeRange: `${form.startTime} ~ ${form.endTime}`,
    exceptUser: form.applyMode === 'ALL_EXCEPT_OWNER' ? '老板（系统内置豁免）' : '无'
  }
])

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any>>('/system/security-login')
    const r = data.data
    if (r) {
      form.enabled = Boolean(r.enabled)
      form.startTime = r.startTime || '08:30'
      form.endTime = r.endTime || '19:30'
      form.applyMode = r.applyMode || 'ALL_EXCEPT_OWNER'
      form.sessionTimeoutMin = Number(r.sessionTimeoutMin || 120)
      selectedDays.value = String(r.weekdaysMask || '1,2,3,4,5').split(',').filter(Boolean)
    }
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  try {
    await http.put('/system/security-login', {
      enabled: form.enabled,
      weekdaysMask: selectedDays.value.join(','),
      startTime: form.startTime,
      endTime: form.endTime,
      applyMode: form.applyMode,
      sessionTimeoutMin: form.sessionTimeoutMin
    })
    ElMessage.success('安全登录设置已保存生效')
    await load()
  } finally {
    saving.value = false
  }
}

async function saveAndClose() {
  await save()
  ruleDialog.value = false
}

onMounted(load)
</script>

<style scoped>
.tree-head { font-size: 12.5px; font-weight: 700; color: #6b7280; padding: 4px 10px; }
.sec-right { gap: 14px; }
.sec-desc { font-size: 13px; color: #4b5563; }
.sec-card { border: 1px solid #edf1f7; border-radius: 6px; padding: 14px 16px; background: #fff; }
.sec-card-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.sec-card-title { font-size: 14px; font-weight: 700; color: #1f2937; display: flex; align-items: center; }
.sec-inline { display: flex; align-items: center; gap: 8px; font-size: 13px; color: #374151; }
.sec-hint-list { display: flex; flex-direction: column; gap: 6px; font-size: 13px; color: #4b5563; }
</style>
