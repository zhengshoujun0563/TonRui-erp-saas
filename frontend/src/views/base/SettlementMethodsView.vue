<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">结算方式</div>
      <div class="hsy-toolbar-right">
        <el-checkbox v-model="showDisabled" size="small">显示停用结算方式</el-checkbox>
        <el-button type="primary" size="small" @click="openDialog()">添加结算方式</el-button>
      </div>
    </div>

    <!-- 1:1 复刻好生意结算方式卡片网格 -->
    <div class="sm-grid-wrap">
      <div class="sm-grid">
        <div v-for="m in visibleRows" :key="m.id" class="sm-card" :class="{ disabled: m.status === 'DISABLED' }">
          <div class="sm-card-head">
            <div class="sm-badge">{{ m.methodCode }}</div>
            <div class="sm-title">{{ m.methodName }}</div>
            <el-tag v-if="m.status === 'DISABLED'" size="small" type="info">停用</el-tag>
          </div>
          <div class="sm-card-body">
            <div class="sm-kv">
              <span class="k">默认账号：</span>
              <span class="v">{{ accountNameOf(m.defaultAccountId) }}</span>
            </div>
            <div class="sm-kv">
              <span class="k">手续费率：</span>
              <span class="v">{{ Number(m.feeRate || 0).toFixed(3) }}%</span>
            </div>
            <div class="sm-kv">
              <span class="k">收/付款：</span>
              <span class="v">{{ m.supportReceipt !== false ? '收' : '' }}{{ m.supportReceipt !== false && m.supportPayment !== false ? '/' : '' }}{{ m.supportPayment !== false ? '付' : '' }}</span>
            </div>
            <div class="sm-kv">
              <span class="k">备注：</span>
              <span class="v">{{ m.remark || '—' }}</span>
            </div>
          </div>
          <div class="sm-card-foot">
            <el-button link type="primary" size="small" @click="openDialog(m)">编辑</el-button>
            <el-button link :type="m.status !== 'DISABLED' ? 'warning' : 'success'" size="small" @click="toggleStatus(m)">
              {{ m.status !== 'DISABLED' ? '停用' : '启用' }}
            </el-button>
          </div>
        </div>

        <!-- 末尾添加虚线卡片 -->
        <div class="sm-card add-card" @click="openDialog()">
          <div class="add-plus">+</div>
          <div class="add-text">添加结算方式</div>
        </div>
      </div>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑结算方式' : '添加结算方式'" width="460px">
      <el-form :model="form" label-width="95px">
        <el-form-item label="编码"><el-input v-model="form.methodCode" placeholder="留空自动编号，如 08" /></el-form-item>
        <el-form-item label="名称" required><el-input v-model="form.methodName" placeholder="如：云闪付 / 承兑汇票" /></el-form-item>
        <el-form-item label="默认账号">
          <el-select v-model="form.defaultAccountId" clearable style="width: 100%" placeholder="选择默认收付款账号">
            <el-option v-for="a in accounts" :key="a.id" :label="`${a.accountCode} ${a.accountName}`" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="手续费率(%)">
          <el-input-number v-model="form.feeRate" :min="0" :max="100" :precision="3" style="width: 100%" />
        </el-form-item>
        <el-form-item label="支持收款"><el-switch v-model="form.supportReceipt" /></el-form-item>
        <el-form-item label="支持付款"><el-switch v-model="form.supportPayment" /></el-form-item>
        <el-form-item label="显示排序"><el-input-number v-model="form.sortOrder" :min="0" style="width: 100%" /></el-form-item>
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

defineOptions({ name: 'SettlementMethodsView' })

const loading = ref(false)
const rows = ref<any[]>([])
const accounts = ref<any[]>([])
const showDisabled = ref(false)
const dlg = ref(false)
const form = reactive<any>({
  id: null, methodCode: '', methodName: '', defaultAccountId: null, feeRate: 0,
  supportReceipt: true, supportPayment: true, sortOrder: 10, remark: '', status: 'ENABLED'
})

const visibleRows = computed(() => rows.value.filter((r) => (showDisabled.value ? true : r.status !== 'DISABLED')))

function accountNameOf(id?: number) {
  return accounts.value.find((a) => a.id === id)?.accountName || '未指定默认账号'
}

async function load() {
  loading.value = true
  try {
    const [mRes, aRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/settlement-methods'),
      http.get<ApiResponse<any[]>>('/accounts')
    ])
    rows.value = mRes.data.data || []
    accounts.value = aRes.data.data || []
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
          feeRate: Number(row.feeRate || 0),
          supportReceipt: row.supportReceipt !== false,
          supportPayment: row.supportPayment !== false,
          sortOrder: Number(row.sortOrder ?? 10)
        }
      : {
          id: null, methodCode: '', methodName: '', defaultAccountId: null, feeRate: 0,
          supportReceipt: true, supportPayment: true, sortOrder: 10, remark: '', status: 'ENABLED'
        }
  )
  dlg.value = true
}

async function save() {
  if (!form.methodName?.trim()) return ElMessage.warning('请输入结算方式名称')
  if (form.id) await http.put(`/settlement-methods/${form.id}`, form)
  else await http.post('/settlement-methods', form)
  ElMessage.success('结算方式已保存')
  dlg.value = false
  await load()
}

async function toggleStatus(row: any) {
  const next = row.status !== 'DISABLED' ? 'DISABLED' : 'ENABLED'
  await http.put(`/settlement-methods/${row.id}`, { ...row, status: next })
  ElMessage.success(next === 'DISABLED' ? '已停用' : '已启用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.sm-grid-wrap { flex: 1; padding: 18px; overflow-y: auto; }
.sm-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 16px;
}
.sm-card {
  border: 1px solid #e5eaf3;
  border-radius: 8px;
  background: #fff;
  padding: 16px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  min-height: 148px;
  transition: box-shadow .16s, border-color .16s;
}
.sm-card:hover { border-color: #91caff; box-shadow: 0 4px 14px rgba(24, 144, 255, .1); }
.sm-card.disabled { opacity: 0.65; background: #fafafa; }
.sm-card-head { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.sm-badge {
  min-width: 34px; height: 28px; padding: 0 8px; border-radius: 6px; background: #edf6ff; color: #1890ff;
  font-weight: 700; font-size: 13px; display: inline-flex; align-items: center; justify-content: center;
  flex-shrink: 0;
}
.sm-title { font-size: 16px; font-weight: 700; color: #1f2937; flex: 1; }
.sm-card-body { display: flex; flex-direction: column; gap: 6px; font-size: 13.5px; color: #6b7280; }
.sm-kv .k { color: #8c95a6; }
.sm-kv .v { color: #374151; }
.sm-card-foot {
  margin-top: 12px; padding-top: 8px; border-top: 1px dashed #edf1f7;
  display: flex; justify-content: flex-end; gap: 8px;
}
.add-card {
  border: 1.5px dashed #bfd8f5; background: #fafcff; cursor: pointer;
  align-items: center; justify-content: center; color: #1890ff;
}
.add-card:hover { background: #edf6ff; border-color: #1890ff; }
.add-plus { font-size: 28px; line-height: 1; font-weight: 300; }
.add-text { font-size: 13.5px; margin-top: 6px; font-weight: 600; }
</style>
