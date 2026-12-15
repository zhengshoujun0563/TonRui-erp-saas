<template>
  <div class="page-stack">
    <section class="syt-card main-card">
      <el-tabs v-model="activeTab">
        <!-- 1. 业务选项设置 -->
        <el-tab-pane label="业务选项设置" name="options">
          <div class="bar">
            <span class="tip">按账套生效的核心核算与业务开关；标注「启用后已冻结」的选项在账套正式启用后严禁变更</span>
            <el-button type="primary" size="small" :loading="saving" @click="saveOptions">保存选项变更</el-button>
          </div>
          <el-table :data="options">
            <el-table-column prop="optionGroup" label="分组" width="120" />
            <el-table-column prop="optionKey" label="参数键" width="220" />
            <el-table-column prop="remark" label="说明" min-width="240" />
            <el-table-column label="当前值" width="220">
              <template #default="{ row }">
                <el-input v-model="optionEdits[row.optionKey]" :disabled="row.isFrozen" size="small" />
              </template>
            </el-table-column>
            <el-table-column label="锁定状态" width="130" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.isFrozen" type="danger" size="small">已冻结不可改</el-tag>
                <el-tag v-else-if="row.freezeTrigger === 'AFTER_INIT'" type="warning" size="small">启用后将冻结</el-tag>
                <el-tag v-else type="success" size="small">随时可调</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 2. 审核流程开关 -->
        <el-tab-pane label="审核流程开关" name="audit">
          <div class="bar">
            <span class="tip">开启审核后，草稿单据提交将进入「待审核」；若尚存待审核单据则拦截关闭审核开关</span>
            <el-button type="primary" size="small" :loading="saving" @click="saveAuditSettings">保存审核设置</el-button>
          </div>
          <el-table :data="auditSettings">
            <el-table-column prop="docType" label="单据编码" width="180" />
            <el-table-column prop="docName" label="单据名称" min-width="180" />
            <el-table-column label="开启提交审核" width="150" align="center">
              <template #default="{ row }"><el-switch v-model="row.auditEnabled" /></template>
            </el-table-column>
            <el-table-column label="允许审核人=制单人" width="170" align="center">
              <template #default="{ row }"><el-switch v-model="row.allowSelfAudit" /></template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 3. 单据模板配置 -->
        <el-tab-pane label="单据模板配置" name="template">
          <div class="bar">
            <div class="filters">
              <el-select v-model="tplDocType" style="width: 220px" @change="loadTemplate">
                <el-option label="其他入库单 (INV_OTHER_IN)" value="INV_OTHER_IN" />
                <el-option label="采购进货单 (PUR_RECEIPT)" value="PUR_RECEIPT" />
                <el-option label="销售出库单 (SAL_DELIVERY)" value="SAL_DELIVERY" />
              </el-select>
              <el-tag type="info">当前模板版本 v{{ templateVersion }}</el-tag>
            </div>
            <el-button type="primary" size="small" :loading="saving" @click="saveTemplate">发布新模板版本</el-button>
          </div>
          <el-table :data="templateFields">
            <el-table-column prop="section" label="区域" width="100" />
            <el-table-column prop="fieldKey" label="字段键" width="160" />
            <el-table-column label="显示标题" min-width="160">
              <template #default="{ row }"><el-input v-model="row.displayName" size="small" /></template>
            </el-table-column>
            <el-table-column label="是否显示" width="100" align="center">
              <template #default="{ row }"><el-switch v-model="row.visible" :disabled="row.isCore" /></template>
            </el-table-column>
            <el-table-column label="是否必填" width="100" align="center">
              <template #default="{ row }"><el-switch v-model="row.required" :disabled="row.isCore" /></template>
            </el-table-column>
            <el-table-column label="保护级" width="120" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.isCore" type="danger" size="small">核心受保护</el-tag>
                <el-tag v-else type="info" size="small">可自定义</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 4. 编码规则引擎 -->
        <el-tab-pane label="编码规则引擎" name="codeRules">
          <div class="bar">
            <span class="tip">支持主数据与单据自动取号（独立事务 + 行锁防并发重号），修改即时预览</span>
          </div>
          <el-table :data="codeRules">
            <el-table-column prop="targetName" label="规则对象" width="160" />
            <el-table-column label="前缀" width="120">
              <template #default="{ row }"><el-input v-model="row.prefix1Val" size="small" /></template>
            </el-table-column>
            <el-table-column label="日期段" width="140">
              <template #default="{ row }">
                <el-select v-model="row.prefix2Type" size="small">
                  <el-option label="YYYYMMDD" value="YYYYMMDD" />
                  <el-option label="YYYYMM" value="YYYYMM" />
                  <el-option label="无日期" value="NONE" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="流水位数" width="120">
              <template #default="{ row }"><el-input-number v-model="row.seqLength" :min="3" :max="8" size="small" style="width: 96px" /></template>
            </el-table-column>
            <el-table-column label="实时预览" min-width="190">
              <template #default="{ row }"><strong class="num" style="color: #1d4ed8">{{ row.preview }}</strong></template>
            </el-table-column>
            <el-table-column label="操作" width="90" align="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="saveCodeRule(row)">保存</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 5. 枚举字典 -->
        <el-tab-pane label="业务枚举字典" name="enums">
          <div class="bar">
            <span class="tip">统一维护客户等级、结算账期、其他入库原因等可扩展业务字典</span>
            <el-button type="primary" size="small" @click="enumDlg = true">+ 新增枚举项</el-button>
          </div>
          <div v-for="group in enumGroups" :key="group.typeCode" class="enum-group">
            <div class="enum-head">
              <strong>{{ group.typeName }}</strong>
              <span class="num">{{ group.typeCode }}</span>
            </div>
            <div class="enum-tags">
              <el-tag
                v-for="item in group.items"
                :key="item.id"
                :type="item.status === 'ENABLED' ? 'primary' : 'info'"
                :closable="item.status === 'ENABLED' && !item.isSystem"
                @close="disableEnum(item.id)"
              >
                {{ item.itemName }} ({{ item.itemCode }})
              </el-tag>
            </div>
          </div>
        </el-tab-pane>

        <!-- 6. 安全登录策略 -->
        <el-tab-pane label="安全登录策略" name="security">
          <div class="security-box">
            <el-form :model="secForm" label-width="140px" style="max-width: 540px">
              <el-form-item label="开启登录时间窗">
                <el-switch v-model="secForm.enabled" />
                <span class="field-hint">开启后，仅允许在指定工作日和时段登录（老板账号可豁免）</span>
              </el-form-item>
              <el-form-item label="允许工作日">
                <el-input v-model="secForm.weekdaysMask" placeholder="如 1,2,3,4,5" />
              </el-form-item>
              <el-form-item label="允许登录时段">
                <div style="display: flex; gap: 10px; align-items: center">
                  <el-input v-model="secForm.startTime" placeholder="08:30" style="width: 110px" />
                  <span>至</span>
                  <el-input v-model="secForm.endTime" placeholder="18:30" style="width: 110px" />
                </div>
              </el-form-item>
              <el-form-item label="会话超时(分钟)">
                <el-input-number v-model="secForm.sessionTimeoutMin" :min="15" :max="1440" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="saving" @click="saveSecurity">保存安全登录策略</el-button>
              </el-form-item>
            </el-form>
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>

    <el-dialog v-model="enumDlg" title="新增枚举项" width="420px">
      <el-form :model="enumForm" label-width="92px">
        <el-form-item label="字典分组" required>
          <el-select v-model="enumForm.typeCode" style="width: 100%">
            <el-option v-for="g in enumGroups" :key="g.typeCode" :label="`${g.typeName} (${g.typeCode})`" :value="g.typeCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="枚举编码" required><el-input v-model="enumForm.itemCode" placeholder="英文大写，如 VIP_GOLD" /></el-form-item>
        <el-form-item label="显示名称" required><el-input v-model="enumForm.itemName" placeholder="如 黄金大客户" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="enumDlg = false">取消</el-button>
        <el-button type="primary" @click="createEnum">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../api/http'

const activeTab = ref('options')
const saving = ref(false)

const options = ref<any[]>([])
const optionEdits = reactive<Record<string, string>>({})
const auditSettings = ref<any[]>([])
const tplDocType = ref('INV_OTHER_IN')
const templateVersion = ref(1)
const templateFields = ref<any[]>([])
const codeRules = ref<any[]>([])
const enumGroups = ref<any[]>([])
const enumDlg = ref(false)
const enumForm = reactive({ typeCode: '', itemCode: '', itemName: '', sortOrder: 10 })

const secForm = reactive({
  enabled: false,
  weekdaysMask: '1,2,3,4,5,6,7',
  startTime: '00:00',
  endTime: '23:59',
  applyMode: 'ALL',
  sessionTimeoutMin: 120
})

async function loadOptions() {
  const res = await http.get<ApiResponse<any[]>>('/system/options')
  options.value = res.data.data
  for (const o of options.value) {
    optionEdits[o.optionKey] = o.optionValue
  }
}

async function saveOptions() {
  saving.value = true
  try {
    const payload: Record<string, string> = {}
    for (const o of options.value) {
      if (!o.isFrozen && optionEdits[o.optionKey] !== o.optionValue) {
        payload[o.optionKey] = optionEdits[o.optionKey]
      }
    }
    await http.put('/system/options', { options: payload })
    ElMessage.success('系统选项已保存')
    await loadOptions()
  } finally {
    saving.value = false
  }
}

async function loadAuditSettings() {
  const res = await http.get<ApiResponse<any[]>>('/system/audit-settings')
  auditSettings.value = res.data.data
}

async function saveAuditSettings() {
  saving.value = true
  try {
    await http.put('/system/audit-settings', { items: auditSettings.value })
    ElMessage.success('审核流程开关已更新')
    await loadAuditSettings()
  } finally {
    saving.value = false
  }
}

async function loadTemplate() {
  const res = await http.get<ApiResponse<any>>(`/system/doc-templates/${tplDocType.value}`)
  templateVersion.value = res.data.data.templateVersion || 1
  templateFields.value = res.data.data.fields
}

async function saveTemplate() {
  saving.value = true
  try {
    await http.put(`/system/doc-templates/${tplDocType.value}`, { fields: templateFields.value })
    ElMessage.success('单据模板已发布新版本')
    await loadTemplate()
  } finally {
    saving.value = false
  }
}

async function loadCodeRules() {
  const res = await http.get<ApiResponse<any[]>>('/system/code-rules')
  codeRules.value = res.data.data
}

async function saveCodeRule(row: any) {
  await http.put('/system/code-rules', row)
  ElMessage.success('编码规则已更新')
  await loadCodeRules()
}

async function loadEnums() {
  const res = await http.get<ApiResponse<any[]>>('/system/enums')
  enumGroups.value = res.data.data
  if (!enumForm.typeCode && enumGroups.value.length > 0) {
    enumForm.typeCode = enumGroups.value[0].typeCode
  }
}

async function createEnum() {
  await http.post('/system/enums', enumForm)
  ElMessage.success('枚举项已添加')
  enumDlg.value = false
  enumForm.itemCode = ''
  enumForm.itemName = ''
  await loadEnums()
}

async function disableEnum(id: string) {
  await http.post(`/system/enums/${id}/disable`)
  ElMessage.success('枚举项已停用')
  await loadEnums()
}

async function loadSecurity() {
  const res = await http.get<ApiResponse<any>>('/system/security-login')
  Object.assign(secForm, res.data.data)
}

async function saveSecurity() {
  saving.value = true
  try {
    await http.put('/system/security-login', secForm)
    ElMessage.success('安全登录策略已保存')
  } finally {
    saving.value = false
  }
}

onMounted(() => {
  loadOptions()
  loadAuditSettings()
  loadTemplate()
  loadCodeRules()
  loadEnums()
  loadSecurity()
})
</script>

<style scoped>
.page-stack { display: flex; flex-direction: column; gap: 16px; }
.main-card { padding: 18px 22px; }
.bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; gap: 12px; flex-wrap: wrap; }
.filters { display: flex; align-items: center; gap: 10px; }
.tip { font-size: 13px; color: #64748b; }
.enum-group { padding: 14px 16px; border-radius: 12px; background: #f8fafc; border: 1px solid #eef2f7; margin-bottom: 12px; }
.enum-head { display: flex; justify-content: space-between; margin-bottom: 10px; font-size: 14px; color: #0f172a; }
.enum-head span { font-size: 12px; color: #94a3b8; }
.enum-tags { display: flex; flex-wrap: wrap; gap: 8px; }
.security-box { padding: 10px 4px; }
.field-hint { margin-left: 12px; font-size: 12px; color: #94a3b8; }
</style>
