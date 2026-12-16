<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">档案编码设置</div>
    </div>

    <div class="hsy-split">
      <!-- 左侧档案清单（1:1 复刻好生意档案编码设置） -->
      <aside class="hsy-left-tree">
        <div
          v-for="item in MASTER_ITEMS"
          :key="item.type"
          class="hsy-tree-item"
          :class="{ active: selectedRule?.targetType === item.type }"
          @click="selectByType(item.type)"
        >
          <span>{{ item.label }}</span>
        </div>
      </aside>

      <!-- 右侧档案编码规则编辑器 -->
      <section class="hsy-right-main rule-editor" v-if="selectedRule">
        <div class="editor-title">{{ labelOf(selectedRule.targetType) }}编码设置</div>

        <el-form label-width="115px" style="max-width: 680px">
          <el-form-item label="编码方式">
            <el-radio-group v-model="draft.codingMode">
              <el-radio value="AUTO">自动编码</el-radio>
              <el-radio value="MANUAL">手动编码</el-radio>
              <el-radio value="MINIMAL">极简模式</el-radio>
            </el-radio-group>
            <div class="form-desc">
              <span v-if="draft.codingMode === 'AUTO'">新增档案时系统按前缀+流水自动递增编号，并发保存防重号。</span>
              <span v-else-if="draft.codingMode === 'MANUAL'">新增和编辑档案时，可以手工编辑“编码”输入框中的内容。</span>
              <span v-else>极简模式：系统隐藏编码输入框，在保存档案时后台静默分配连续流水码，降低录单门槛。</span>
            </div>
          </el-form-item>

          <el-form-item label="当前编码示例">
            <div class="sample-box">
              <span class="sample-code num">{{ livePreview }}</span>
            </div>
          </el-form-item>

          <template v-if="draft.codingMode !== 'MANUAL'">
            <el-form-item label="编码前缀">
              <el-input v-model="draft.prefix1Val" size="small" placeholder="如 SKU / KH / GYS / WH" style="width: 180px" />
            </el-form-item>
            <el-form-item label="流水号长度">
              <el-input-number v-model="draft.seqLength" :min="3" :max="6" size="small" />
              <span style="margin-left: 16px; margin-right: 8px">起始值</span>
              <el-input-number v-model="draft.seqStart" :min="1" :max="999" size="small" />
            </el-form-item>
            <el-form-item label="分隔符">
              <el-radio-group v-model="draft.sepChar">
                <el-radio value="">无</el-radio>
                <el-radio value="-">-</el-radio>
                <el-radio value=".">.</el-radio>
              </el-radio-group>
            </el-form-item>
          </template>
        </el-form>
      </section>
    </div>

    <div class="hsy-footer-bar">
      <el-button type="primary" :loading="saving" @click="saveRule">保存</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'MasterCodeRulesView' })

const MASTER_ITEMS = [
  { type: 'SKU', label: '商品' },
  { type: 'PROJECT', label: '项目' },
  { type: 'SKU_CATEGORY', label: '商品分类' },
  { type: 'PARTNER_CATEGORY', label: '往来单位分类' },
  { type: 'CUSTOMER', label: '客户' },
  { type: 'SUPPLIER', label: '供应商' },
  { type: 'WAREHOUSE', label: '仓库' },
  { type: 'EMPLOYEE', label: '部门员工' },
  { type: 'ACCOUNT', label: '结算账号' }
]

const loading = ref(false)
const saving = ref(false)
const rules = ref<any[]>([])
const selectedRule = ref<any | null>(null)

const draft = reactive({
  id: 0,
  codingMode: 'AUTO',
  prefix1Type: 'FIXED',
  prefix1Val: '',
  prefix2Type: 'EMPTY',
  prefix2Val: '',
  prefix3Type: 'EMPTY',
  prefix3Val: '',
  seqLength: 4,
  seqStart: 1,
  resetCycle: 'NEVER',
  sepChar: '-'
})

function labelOf(type: string) {
  return MASTER_ITEMS.find((i) => i.type === type)?.label || type
}

const livePreview = computed(() => {
  if (draft.codingMode === 'MANUAL') return '（由用户手工录入编码）'
  const p = (draft.prefix1Val || '').trim().toUpperCase()
  const seq = String(draft.seqStart || 1).padStart(draft.seqLength || 4, '0')
  return p ? `${p}${draft.sepChar || ''}${seq}` : seq
})

function selectByType(type: string) {
  const r = rules.value.find((x) => x.targetType === type)
  if (!r) return
  selectedRule.value = r
  Object.assign(draft, {
    id: r.id,
    codingMode: r.codingMode || 'AUTO',
    prefix1Type: r.prefix1Type || 'FIXED',
    prefix1Val: r.prefix1Val || '',
    prefix2Type: r.prefix2Type || 'EMPTY',
    prefix2Val: r.prefix2Val || '',
    prefix3Type: r.prefix3Type || 'EMPTY',
    prefix3Val: r.prefix3Val || '',
    seqLength: r.seqLength || 4,
    seqStart: r.seqStart || 1,
    resetCycle: r.resetCycle || 'NEVER',
    sepChar: r.sepChar ?? '-'
  })
}

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/system/code-rules?category=MASTER')
    rules.value = data.data || []
    if (rules.value.length > 0) {
      selectByType(selectedRule.value?.targetType || rules.value[0].targetType)
    }
  } finally {
    loading.value = false
  }
}

async function saveRule() {
  if (!draft.id) return
  saving.value = true
  try {
    await http.put('/system/code-rules', draft)
    ElMessage.success(`「${labelOf(selectedRule.value.targetType)}」编码规则已保存`)
    await load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.rule-editor { padding: 18px 24px; }
.editor-title { font-size: 15px; font-weight: 700; color: #1f2937; margin-bottom: 16px; padding-bottom: 10px; border-bottom: 1px solid #edf1f7; }
.form-desc { font-size: 12px; color: #6b7280; margin-top: 4px; width: 100%; }
.sample-box { display: inline-block; padding: 7px 14px; background: #edf6ff; border-radius: 6px; }
.sample-code { font-size: 18px; font-weight: 700; color: #096dd9; }
</style>
