<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">单据编码设置</div>
    </div>

    <div class="hsy-split">
      <!-- 左侧按模块分单据树（1:1 复刻好生意单据编码设置） -->
      <aside class="hsy-left-tree rule-tree">
        <div v-for="grp in DOC_GROUPS" :key="grp.module" class="tree-group">
          <div class="tree-group-title">{{ grp.module }}</div>
          <div
            v-for="item in grp.items"
            :key="item.type"
            class="hsy-tree-item"
            :class="{ active: selectedRule?.targetType === item.type }"
            @click="selectByType(item.type)"
          >
            <span>{{ item.label }}</span>
          </div>
        </div>
      </aside>

      <!-- 右侧单据编码设置面板 -->
      <section class="hsy-right-main rule-editor" v-if="selectedRule">
        <div class="editor-title">{{ labelOf(selectedRule.targetType) }}编码设置</div>

        <el-form label-width="115px" style="max-width: 740px">
          <el-form-item label="编码方式">
            <el-radio-group v-model="draft.codingMode">
              <el-radio value="AUTO">自动编码</el-radio>
              <el-radio value="MANUAL">手工编码</el-radio>
            </el-radio-group>
            <div class="form-desc">
              新增单据时，“单据编码”自动生成，不可编辑。并发开单由数据库原子序列行锁保障绝不重号。
            </div>
          </el-form-item>

          <el-form-item label="当前编码示例">
            <div class="sample-box">
              <span class="sample-code num">{{ livePreview }}</span>
              <span class="sample-desc">（单据代码{{ draft.sepChar || '' }}单据日期{{ draft.sepChar || '' }}流水号）</span>
            </div>
          </el-form-item>

          <template v-if="draft.codingMode === 'AUTO'">
            <el-form-item label="补空号策略">
              <el-checkbox v-model="draft.autoFillGap" disabled>新增单据自动补空号（为防止单据回收站恢复撞号，默认关闭）</el-checkbox>
            </el-form-item>

            <el-form-item label="编码前缀1">
              <div class="prefix-row">
                <el-select v-model="draft.prefix1Type" size="small" style="width: 130px">
                  <el-option label="固定单据代码" value="FIXED" />
                  <el-option label="单据日期" value="DATE" />
                  <el-option label="不使用" value="EMPTY" />
                </el-select>
                <el-input
                  v-if="draft.prefix1Type === 'FIXED'"
                  v-model="draft.prefix1Val"
                  size="small"
                  placeholder="如 PQ / PO / PS"
                  style="width: 140px"
                />
                <el-select v-else-if="draft.prefix1Type === 'DATE'" v-model="draft.prefix1Val" size="small" style="width: 140px">
                  <el-option label="YYYYMMDD" value="YYYYMMDD" />
                  <el-option label="YYYYMM" value="YYYYMM" />
                </el-select>
              </div>
            </el-form-item>

            <el-form-item label="编码前缀2">
              <div class="prefix-row">
                <el-select v-model="draft.prefix2Type" size="small" style="width: 130px">
                  <el-option label="单据日期" value="DATE" />
                  <el-option label="固定文字" value="FIXED" />
                  <el-option label="不使用" value="EMPTY" />
                </el-select>
                <el-select v-if="draft.prefix2Type === 'DATE'" v-model="draft.prefix2Val" size="small" style="width: 140px">
                  <el-option label="YYYYMMDD" value="YYYYMMDD" />
                  <el-option label="YYYYMM" value="YYYYMM" />
                </el-select>
                <el-input v-else-if="draft.prefix2Type === 'FIXED'" v-model="draft.prefix2Val" size="small" style="width: 140px" />
              </div>
            </el-form-item>

            <el-form-item label="编码前缀3">
              <div class="prefix-row">
                <el-select v-model="draft.prefix3Type" size="small" style="width: 130px">
                  <el-option label="不使用" value="EMPTY" />
                  <el-option label="固定文字" value="FIXED" />
                </el-select>
                <el-input v-if="draft.prefix3Type === 'FIXED'" v-model="draft.prefix3Val" size="small" style="width: 140px" />
              </div>
            </el-form-item>

            <el-form-item label="流水号设置">
              <div class="prefix-row">
                <span>流水号长度</span>
                <el-input-number v-model="draft.seqLength" :min="3" :max="6" size="small" />
                <span style="margin-left: 12px">起始值</span>
                <el-input-number v-model="draft.seqStart" :min="1" :max="999" size="small" />
                <span style="margin-left: 12px">流水依据</span>
                <el-select v-model="draft.resetCycle" size="small" style="width: 110px">
                  <el-option label="按日重置" value="DAY" />
                  <el-option label="按月重置" value="MONTH" />
                  <el-option label="连续递增" value="NEVER" />
                </el-select>
              </div>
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

defineOptions({ name: 'DocCodeRulesView' })

const DOC_GROUPS = [
  {
    module: '采购管理',
    items: [
      { type: 'PR', label: '采购申请单' },
      { type: 'PO', label: '采购订单' },
      { type: 'PUR_RECEIPT', label: '进货单' },
      { type: 'PUR_APPORTION', label: '采购费用分摊单' }
    ]
  },
  {
    module: '销售管理',
    items: [
      { type: 'SAL_QUOTE', label: '销售报价单' },
      { type: 'SO', label: '销售订单' },
      { type: 'SAL_DELIVERY', label: '销货单' }
    ]
  },
  {
    module: '库存核算',
    items: [
      { type: 'INV_OTHER_IN', label: '其他入库单' },
      { type: 'INV_OTHER_OUT', label: '其他出库单' },
      { type: 'INV_TRANSFER', label: '调拨单' },
      { type: 'INV_STOCKTAKE', label: '盘点单' },
      { type: 'INV_COST_ADJ', label: '成本调整单' }
    ]
  },
  {
    module: '资金往来',
    items: [
      { type: 'FIN_RECEIPT', label: '收款单' },
      { type: 'FIN_PAYMENT', label: '付款单' }
    ]
  }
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
  prefix2Type: 'DATE',
  prefix2Val: 'YYYYMMDD',
  prefix3Type: 'EMPTY',
  prefix3Val: '',
  seqLength: 4,
  seqStart: 1,
  resetCycle: 'DAY',
  sepChar: '-',
  autoFillGap: false
})

function labelOf(type: string) {
  for (const g of DOC_GROUPS) {
    const f = g.items.find((i) => i.type === type)
    if (f) return f.label
  }
  return type
}

const livePreview = computed(() => {
  if (draft.codingMode === 'MANUAL') return '（手工录入单据编号）'
  const parts: string[] = []
  const now = new Date()
  const y = now.getFullYear()
  const m = String(now.getMonth() + 1).padStart(2, '0')
  const d = String(now.getDate()).padStart(2, '0')
  const append = (t: string, v: string) => {
    if (t === 'FIXED' && v) parts.push(v.trim().toUpperCase())
    else if (t === 'DATE') parts.push(v === 'YYYYMM' ? `${y}${m}` : `${y}${m}${d}`)
  }
  append(draft.prefix1Type, draft.prefix1Val)
  append(draft.prefix2Type, draft.prefix2Val)
  append(draft.prefix3Type, draft.prefix3Val)
  parts.push(String(draft.seqStart || 1).padStart(draft.seqLength || 4, '0'))
  return parts.join(draft.sepChar || '')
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
    prefix2Type: r.prefix2Type || 'DATE',
    prefix2Val: r.prefix2Val || 'YYYYMMDD',
    prefix3Type: r.prefix3Type || 'EMPTY',
    prefix3Val: r.prefix3Val || '',
    seqLength: r.seqLength || 4,
    seqStart: r.seqStart || 1,
    resetCycle: r.resetCycle || 'DAY',
    sepChar: r.sepChar ?? '-',
    autoFillGap: Boolean(r.autoFillGap)
  })
}

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/system/code-rules?category=DOCUMENT')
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
.rule-tree { overflow-y: auto; }
.tree-group { margin-bottom: 10px; }
.tree-group-title { font-size: 12px; font-weight: 700; color: #8c95a6; padding: 4px 10px; }
.rule-editor { padding: 18px 24px; }
.editor-title { font-size: 15px; font-weight: 700; color: #1f2937; margin-bottom: 16px; padding-bottom: 10px; border-bottom: 1px solid #edf1f7; }
.form-desc { font-size: 12px; color: #6b7280; line-height: 1.5; margin-top: 4px; width: 100%; }
.sample-box { display: flex; align-items: baseline; gap: 10px; padding: 8px 14px; background: #edf6ff; border-radius: 6px; }
.sample-code { font-size: 18px; font-weight: 700; color: #096dd9; letter-spacing: 0.04em; }
.sample-desc { font-size: 12px; color: #6b7280; }
.prefix-row { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
</style>
