<template>
  <div class="pt-shell" v-loading="loading">
    <!-- 左侧单据树（可折叠，对齐单据模板设置） -->
    <aside class="pt-tree" :class="{ collapsed: treeCollapsed }">
      <div class="pt-tree-head">
        <span v-if="!treeCollapsed">打印单据目录</span>
        <button type="button" class="collapse-btn" @click="treeCollapsed = !treeCollapsed">
          {{ treeCollapsed ? '»' : '«' }}
        </button>
      </div>
      <div v-if="!treeCollapsed" class="pt-tree-scroll">
        <div v-for="grp in catalogGroups" :key="grp.code" class="pt-group">
          <div class="pt-group-hd" @click="toggleGroup(grp.code)">
            <span>{{ openGroups.has(grp.code) ? '⌄' : '›' }}</span>
            <span>{{ grp.label }}</span>
          </div>
          <div v-if="openGroups.has(grp.code)">
            <div
              v-for="item in grp.items"
              :key="item.docType"
              class="pt-doc-item"
              :class="{ active: activeDocType === item.docType }"
              @click="selectDocType(item.docType)"
            >
              {{ item.label }}
            </div>
          </div>
        </div>
      </div>
    </aside>

    <!-- 右侧设计器工作台 -->
    <main class="pt-main">
      <!-- 顶栏：当前单据 + 模板切换胶囊 + 操作按钮 -->
      <div class="pt-topbar">
        <div class="pt-top-left">
          <span class="lbl">当前单据：</span>
          <strong>{{ currentDocLabel }}</strong>
          <div class="tpl-pills">
            <button
              v-for="t in templates"
              :key="t.id"
              type="button"
              class="tpl-pill"
              :class="{ active: activeTemplate?.id === t.id }"
              @click="selectTemplate(t)"
            >
              <span>{{ t.templateName }}</span>
              <span v-if="t.isDefault" class="def-badge">默认</span>
            </button>
          </div>
        </div>
        <div class="pt-top-actions">
          <el-button size="small" @click="openNewDialog">+ 新建模板</el-button>
          <el-button size="small" :disabled="!activeTemplate" @click="duplicateCurrent">复制当前</el-button>
          <el-button
            size="small"
            :disabled="!activeTemplate || activeTemplate.isDefault"
            @click="setAsDefault"
          >
            设为默认
          </el-button>
          <el-button size="small" :disabled="!activeTemplate" @click="syncFromDocTemplate">
            同步单据模板字段
          </el-button>
          <el-button size="small" type="warning" plain :disabled="!activeTemplate" @click="doPreviewPrint">
            🖨 预览并打印
          </el-button>
          <el-button
            size="small"
            type="danger"
            plain
            :disabled="!activeTemplate || activeTemplate.isSystem"
            @click="deleteCurrent"
          >
            删除
          </el-button>
          <el-button size="small" type="primary" :loading="saving" :disabled="!activeTemplate" @click="saveCurrent">
            保存模板
          </el-button>
        </div>
      </div>

      <!-- 主体分屏：左配置面板 + 右实时纸张画布 -->
      <div class="pt-workspace" v-if="activeTemplate">
        <section class="pt-config-pane">
          <div class="cfg-tabs">
            <button type="button" :class="{ active: cfgTab === 'paper' }" @click="cfgTab = 'paper'">纸张与样式</button>
            <button type="button" :class="{ active: cfgTab === 'header' }" @click="cfgTab = 'header'">表头字段</button>
            <button type="button" :class="{ active: cfgTab === 'body' }" @click="cfgTab = 'body'">表体明细列</button>
            <button type="button" :class="{ active: cfgTab === 'footer' }" @click="cfgTab = 'footer'">表尾与签字</button>
          </div>

          <div class="cfg-scroll">
            <!-- 1. 纸张与样式 -->
            <el-form v-if="cfgTab === 'paper'" label-width="88px" size="small">
              <el-form-item label="模板名称">
                <el-input v-model="draftMeta.templateName" />
              </el-form-item>
              <el-form-item label="纸张规格">
                <el-select v-model="draftMeta.paperType" style="width: 100%" @change="onPaperPresetChange">
                  <el-option v-for="p in paperPresets" :key="p.code" :label="p.label" :value="p.code" />
                </el-select>
              </el-form-item>
              <el-form-item label="宽 × 高(mm)">
                <div class="pair-row">
                  <el-input-number v-model="draftMeta.paperWidthMm" :min="58" :max="420" :controls="false" style="width: 68px" />
                  <span>×</span>
                  <el-input-number v-model="draftMeta.paperHeightMm" :min="60" :max="500" :controls="false" style="width: 68px" />
                  <el-radio-group v-model="draftMeta.orientation" size="small" style="flex-shrink: 0">
                    <el-radio-button value="PORTRAIT">纵向</el-radio-button>
                    <el-radio-button value="LANDSCAPE">横向</el-radio-button>
                  </el-radio-group>
                </div>
              </el-form-item>
              <el-form-item label="边距(mm)">
                <div class="margin-grid">
                  <div><span>上</span><el-input-number v-model="draftMeta.marginTopMm" :min="0" :max="40" :controls="false" /></div>
                  <div><span>下</span><el-input-number v-model="draftMeta.marginBottomMm" :min="0" :max="40" :controls="false" /></div>
                  <div><span>左</span><el-input-number v-model="draftMeta.marginLeftMm" :min="0" :max="40" :controls="false" /></div>
                  <div><span>右</span><el-input-number v-model="draftMeta.marginRightMm" :min="0" :max="40" :controls="false" /></div>
                </div>
              </el-form-item>
              <el-divider style="margin: 10px 0" />
              <el-form-item label="单据标题">
                <el-input v-model="design.titleText" />
              </el-form-item>
              <el-form-item label="字号(px)">
                <div class="pair-row">
                  <span>标题</span>
                  <el-input-number v-model="design.titleFontSize" :min="14" :max="28" size="small" style="width: 86px" />
                  <span>正文</span>
                  <el-input-number v-model="design.fontSize" :min="9" :max="16" size="small" style="width: 86px" />
                </div>
              </el-form-item>
              <el-form-item label="表头栏数">
                <el-radio-group v-model="design.headerCols">
                  <el-radio-button :value="2">2 栏</el-radio-button>
                  <el-radio-button :value="3">3 栏</el-radio-button>
                  <el-radio-button :value="4">4 栏</el-radio-button>
                </el-radio-group>
              </el-form-item>
              <el-form-item label="补齐空行">
                <el-input-number v-model="design.minBodyRows" :min="0" :max="20" size="small" />
                <span class="sub-hint">行数不足时补空行（适配联单套打）</span>
              </el-form-item>
              <el-form-item label="打印选项">
                <div class="chk-grid">
                  <el-checkbox v-model="design.showCompanyName">显示企业名称</el-checkbox>
                  <el-checkbox v-model="design.showSeq">显示明细序号</el-checkbox>
                  <el-checkbox v-model="design.showTableBorder">显示表格框线</el-checkbox>
                  <el-checkbox v-model="design.showSummaryRow">显示表尾合计行</el-checkbox>
                  <el-checkbox v-model="design.showAmountChinese">金额人民币大写</el-checkbox>
                  <el-checkbox v-model="design.showPrintTime">显示打印时间</el-checkbox>
                  <el-checkbox v-model="design.showPageNumber">显示页码</el-checkbox>
                </div>
              </el-form-item>
              <el-form-item label="背景水印">
                <el-input v-model="design.watermarkText" placeholder="选填，如：内部存档 / 客户联" />
              </el-form-item>
              <el-form-item label="页脚声明">
                <el-input v-model="design.footerNote" type="textarea" :rows="2" placeholder="如：收款银行账号、验收条款等" />
              </el-form-item>
            </el-form>

            <!-- 2. 表头字段 -->
            <div v-else-if="cfgTab === 'header'" class="field-list">
              <div class="list-hint">勾选需要在打印纸表头出现的字段，支持修改打印名称与上下调序：</div>
              <div v-for="(f, idx) in design.headerFields" :key="f.fieldKey" class="field-item-row">
                <el-checkbox v-model="f.visible" />
                <el-input v-model="f.label" size="small" style="flex: 1" />
                <span class="fkey">{{ f.fieldKey }}</span>
                <button type="button" class="ord-btn" :disabled="idx === 0" @click="moveItem(design.headerFields, idx, -1)">↑</button>
                <button type="button" class="ord-btn" :disabled="idx === design.headerFields.length - 1" @click="moveItem(design.headerFields, idx, 1)">↓</button>
              </div>
            </div>

            <!-- 3. 表体明细列 -->
            <div v-else-if="cfgTab === 'body'" class="field-list">
              <div class="list-hint">配置明细打印列、列宽(px)、对齐与是否自动合计：</div>
              <div v-for="(c, idx) in design.bodyColumns" :key="c.fieldKey" class="col-item-card">
                <div class="col-top">
                  <el-checkbox v-model="c.visible" />
                  <el-input v-model="c.label" size="small" style="flex: 1" />
                  <button type="button" class="ord-btn" :disabled="idx === 0" @click="moveItem(design.bodyColumns, idx, -1)">↑</button>
                  <button type="button" class="ord-btn" :disabled="idx === design.bodyColumns.length - 1" @click="moveItem(design.bodyColumns, idx, 1)">↓</button>
                </div>
                <div class="col-sub">
                  <span>宽</span>
                  <el-input-number v-model="c.width" :min="50" :max="320" :step="10" size="small" :controls="false" style="width: 58px" />
                  <el-select v-model="c.align" size="small" style="width: 76px">
                    <el-option label="左对齐" value="left" />
                    <el-option label="居中" value="center" />
                    <el-option label="右对齐" value="right" />
                  </el-select>
                  <el-checkbox v-model="c.showSum">合计</el-checkbox>
                </div>
              </div>
            </div>

            <!-- 4. 表尾与签字 -->
            <div v-else class="field-list">
              <div class="list-hint">配置打印纸底部制单人、审核人、客户/仓管签收栏：</div>
              <div v-for="(f, idx) in design.footerFields" :key="f.fieldKey" class="field-item-row">
                <el-checkbox v-model="f.visible" />
                <el-input v-model="f.label" size="small" style="flex: 1" />
                <button type="button" class="ord-btn" :disabled="idx === 0" @click="moveItem(design.footerFields, idx, -1)">↑</button>
                <button type="button" class="ord-btn" :disabled="idx === design.footerFields.length - 1" @click="moveItem(design.footerFields, idx, 1)">↓</button>
              </div>
              <el-button size="small" plain style="margin-top: 8px" @click="addSignField">+ 新增自定义签字栏</el-button>
            </div>
          </div>
        </section>

        <!-- 右侧实时纸张预览画布 -->
        <section class="pt-preview-pane">
          <div class="preview-bar">
            <span class="paper-spec">
              纸张：{{ draftMeta.paperWidthMm }} × {{ draftMeta.paperHeightMm }} mm（{{ draftMeta.orientation === 'LANDSCAPE' ? '横向' : '纵向' }}）
              · 边距 {{ draftMeta.marginTopMm }}/{{ draftMeta.marginRightMm }}/{{ draftMeta.marginBottomMm }}/{{ draftMeta.marginLeftMm }}mm
            </span>
            <div class="zoom-group">
              <span>缩放：</span>
              <el-radio-group v-model="zoom" size="small">
                <el-radio-button :value="0.7">70%</el-radio-button>
                <el-radio-button :value="0.85">85%</el-radio-button>
                <el-radio-button :value="1">100%</el-radio-button>
              </el-radio-group>
            </div>
          </div>
          <div class="preview-canvas-scroll">
            <div
              class="paper-sheet-box"
              :style="paperBoxStyle"
              v-html="livePreviewHtml"
            ></div>
          </div>
        </section>
      </div>
    </main>

    <!-- 新建打印模板弹窗 -->
    <el-dialog v-model="newDialogVisible" :title="`新建「${currentDocLabel}」打印模板`" width="460px">
      <el-form label-width="96px" size="small">
        <el-form-item label="模板名称" required>
          <el-input v-model="newForm.templateName" placeholder="如：客户三联送货单 / 80mm仓库小票" />
        </el-form-item>
        <el-form-item label="纸张规格">
          <el-select v-model="newForm.paperType" style="width: 100%">
            <el-option v-for="p in paperPresets" :key="p.code" :label="p.label" :value="p.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="newForm.isDefault" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button size="small" @click="newDialogVisible = false">取消</el-button>
        <el-button size="small" type="primary" :loading="saving" @click="createNewTemplate">确认创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'
import { useAuthStore } from '../../stores/auth'
import {
  buildMockPayload,
  openPrintWindow,
  parseDesignJson,
  PRINT_SHEET_CSS,
  renderPrintBodyHtml,
  type PrintDesignConfig,
  type SysPrintTemplateDTO
} from '../../utils/printEngine'

defineOptions({ name: 'PrintTemplatesView' })

interface CatalogGroup {
  code: string
  label: string
  items: Array<{ docType: string; label: string }>
}

interface PaperPreset {
  code: string
  label: string
  widthMm: number
  heightMm: number
  orientation: 'PORTRAIT' | 'LANDSCAPE'
}

const route = useRoute()
const auth = useAuthStore()

const loading = ref(false)
const saving = ref(false)
const treeCollapsed = ref(false)
const cfgTab = ref<'paper' | 'header' | 'body' | 'footer'>('paper')
const zoom = ref(0.85)

const catalogGroups = ref<CatalogGroup[]>([])
const paperPresets = ref<PaperPreset[]>([])
const openGroups = ref<Set<string>>(new Set(['PURCHASE', 'SALES', 'INVENTORY', 'FINANCE']))
const activeDocType = ref('INV_OTHER_IN')

const templates = ref<SysPrintTemplateDTO[]>([])
const activeTemplate = ref<SysPrintTemplateDTO | null>(null)

const draftMeta = reactive({
  templateName: '',
  paperType: 'A4',
  orientation: 'PORTRAIT' as 'PORTRAIT' | 'LANDSCAPE',
  paperWidthMm: 210,
  paperHeightMm: 297,
  marginTopMm: 12,
  marginBottomMm: 12,
  marginLeftMm: 12,
  marginRightMm: 12
})

const design = ref<PrintDesignConfig>(parseDesignJson('{}'))

const newDialogVisible = ref(false)
const newForm = reactive({
  templateName: '',
  paperType: 'A4',
  isDefault: false
})

const currentDocLabel = computed(() => {
  for (const g of catalogGroups.value) {
    const hit = g.items.find((i) => i.docType === activeDocType.value)
    if (hit) return hit.label
  }
  return activeDocType.value
})

const paperBoxStyle = computed(() => {
  const mmToPx = 3.2
  const wPx = Math.round((draftMeta.paperWidthMm || 210) * mmToPx)
  const hPx = Math.round((draftMeta.paperHeightMm || 297) * mmToPx)
  return {
    width: `${wPx}px`,
    minHeight: `${hPx}px`,
    padding: `${draftMeta.marginTopMm * mmToPx}px ${draftMeta.marginRightMm * mmToPx}px ${draftMeta.marginBottomMm * mmToPx}px ${draftMeta.marginLeftMm * mmToPx}px`,
    transform: `scale(${zoom.value})`,
    transformOrigin: 'top center'
  }
})

const livePreviewHtml = computed(() => {
  const mock = buildMockPayload(activeDocType.value, currentDocLabel.value, auth.user?.tenantName || '生意通演示商贸有限公司')
  return `<style>${PRINT_SHEET_CSS}</style>${renderPrintBodyHtml(design.value, mock)}`
})

function toggleGroup(code: string) {
  const next = new Set(openGroups.value)
  if (next.has(code)) next.delete(code)
  else next.add(code)
  openGroups.value = next
}

function selectTemplate(tpl: SysPrintTemplateDTO) {
  activeTemplate.value = tpl
  Object.assign(draftMeta, {
    templateName: tpl.templateName,
    paperType: tpl.paperType,
    orientation: tpl.orientation,
    paperWidthMm: Number(tpl.paperWidthMm),
    paperHeightMm: Number(tpl.paperHeightMm),
    marginTopMm: Number(tpl.marginTopMm),
    marginBottomMm: Number(tpl.marginBottomMm),
    marginLeftMm: Number(tpl.marginLeftMm),
    marginRightMm: Number(tpl.marginRightMm)
  })
  design.value = parseDesignJson(tpl.designJson)
}

function onPaperPresetChange(code: string) {
  const preset = paperPresets.value.find((p) => p.code === code)
  if (preset && code !== 'CUSTOM') {
    draftMeta.paperWidthMm = preset.widthMm
    draftMeta.paperHeightMm = preset.heightMm
    draftMeta.orientation = preset.orientation
  }
}

function moveItem<T>(arr: T[], idx: number, delta: number) {
  const target = idx + delta
  if (target < 0 || target >= arr.length) return
  const [it] = arr.splice(idx, 1)
  arr.splice(target, 0, it)
}

function addSignField() {
  const n = design.value.footerFields.length + 1
  design.value.footerFields.push({
    fieldKey: `sign_custom_${n}`,
    label: `签字栏${n}`,
    visible: true
  })
}

async function loadCatalog() {
  const res = await http.get<ApiResponse<{ groups: CatalogGroup[]; papers: PaperPreset[] }>>('/system/print-templates/catalog')
  catalogGroups.value = res.data.data?.groups || []
  paperPresets.value = res.data.data?.papers || []
}

async function loadTemplates(keepId?: string) {
  loading.value = true
  try {
    const res = await http.get<ApiResponse<SysPrintTemplateDTO[]>>('/system/print-templates', {
      params: { docType: activeDocType.value }
    })
    templates.value = res.data.data || []
    const hit = keepId ? templates.value.find((t) => t.id === keepId) : templates.value[0]
    if (hit) selectTemplate(hit)
    else activeTemplate.value = null
  } finally {
    loading.value = false
  }
}

async function selectDocType(docType: string) {
  activeDocType.value = docType
  await loadTemplates()
}

async function syncFromDocTemplate() {
  const res = await http.get<ApiResponse<{ fields: any[] }>>(`/system/doc-templates/${activeDocType.value}`)
  const docFields = res.data.data?.fields || []
  const existingH = new Set(design.value.headerFields.map((f) => f.fieldKey))
  const existingB = new Set(design.value.bodyColumns.map((c) => c.fieldKey))
  const existingF = new Set(design.value.footerFields.map((f) => f.fieldKey))

  let added = 0
  for (const f of docFields) {
    const label = f.printName || f.displayName
    if (f.section === 'HEADER' && !existingH.has(f.fieldKey)) {
      design.value.headerFields.push({ fieldKey: f.fieldKey, label, visible: Boolean(f.visible) })
      added++
    } else if (f.section === 'BODY' && !existingB.has(f.fieldKey)) {
      design.value.bodyColumns.push({
        fieldKey: f.fieldKey,
        label,
        visible: Boolean(f.visible),
        width: f.colWidth || 110,
        align: f.dataType === 'DECIMAL' ? 'right' : 'left',
        showSum: Boolean(f.showSum)
      })
      added++
    } else if (f.section === 'FOOTER' && !existingF.has(f.fieldKey)) {
      design.value.footerFields.push({ fieldKey: f.fieldKey, label, visible: Boolean(f.visible) })
      added++
    }
  }
  ElMessage.success(added > 0 ? `已从单据模板同步新增 ${added} 个字段（请点击保存模板）` : '打印字段已是最新，无需补充')
}

async function saveCurrent() {
  if (!activeTemplate.value) return
  saving.value = true
  try {
    await http.put(`/system/print-templates/${activeTemplate.value.id}`, {
      docType: activeDocType.value,
      ...draftMeta,
      designJson: JSON.stringify(design.value)
    })
    ElMessage.success('打印模板已保存生效')
    await loadTemplates(activeTemplate.value.id)
  } finally {
    saving.value = false
  }
}

async function setAsDefault() {
  if (!activeTemplate.value) return
  await http.post(`/system/print-templates/${activeTemplate.value.id}/set-default`)
  ElMessage.success(`已将「${activeTemplate.value.templateName}」设为默认打印模板`)
  await loadTemplates(activeTemplate.value.id)
}

function openNewDialog() {
  newForm.templateName = `${currentDocLabel.value}自定义模板`
  newForm.paperType = 'A4'
  newForm.isDefault = false
  newDialogVisible.value = true
}

async function createNewTemplate() {
  if (!newForm.templateName.trim()) return ElMessage.warning('请输入模板名称')
  const preset = paperPresets.value.find((p) => p.code === newForm.paperType)
  saving.value = true
  try {
    const res = await http.post<ApiResponse<SysPrintTemplateDTO>>('/system/print-templates', {
      docType: activeDocType.value,
      templateName: newForm.templateName,
      paperType: newForm.paperType,
      orientation: preset?.orientation || 'PORTRAIT',
      paperWidthMm: preset?.widthMm || 210,
      paperHeightMm: preset?.heightMm || 297,
      isDefault: newForm.isDefault
    })
    newDialogVisible.value = false
    ElMessage.success('已新建打印模板')
    await loadTemplates(res.data.data?.id)
  } finally {
    saving.value = false
  }
}

async function duplicateCurrent() {
  if (!activeTemplate.value) return
  saving.value = true
  try {
    const res = await http.post<ApiResponse<SysPrintTemplateDTO>>('/system/print-templates', {
      docType: activeDocType.value,
      templateName: `${draftMeta.templateName} - 副本`,
      paperType: draftMeta.paperType,
      orientation: draftMeta.orientation,
      paperWidthMm: draftMeta.paperWidthMm,
      paperHeightMm: draftMeta.paperHeightMm,
      marginTopMm: draftMeta.marginTopMm,
      marginBottomMm: draftMeta.marginBottomMm,
      marginLeftMm: draftMeta.marginLeftMm,
      marginRightMm: draftMeta.marginRightMm,
      isDefault: false,
      designJson: JSON.stringify(design.value)
    })
    ElMessage.success('已复制生成新模板')
    await loadTemplates(res.data.data?.id)
  } finally {
    saving.value = false
  }
}

async function deleteCurrent() {
  if (!activeTemplate.value) return
  await ElMessageBox.confirm(`确认删除打印模板「${activeTemplate.value.templateName}」？`, '删除打印模板', { type: 'warning' })
  await http.delete(`/system/print-templates/${activeTemplate.value.id}`)
  ElMessage.success('打印模板已删除')
  await loadTemplates()
}

function doPreviewPrint() {
  if (!activeTemplate.value) return
  const snapshot: SysPrintTemplateDTO = {
    ...activeTemplate.value,
    ...draftMeta,
    designJson: JSON.stringify(design.value)
  }
  const mock = buildMockPayload(activeDocType.value, currentDocLabel.value, auth.user?.tenantName || '生意通演示商贸有限公司')
  const ok = openPrintWindow(snapshot, mock)
  if (!ok) ElMessage.warning('浏览器拦截了弹出打印窗口，请允许弹窗后重试')
}

onMounted(async () => {
  const q = String(route.query.docType || '').toUpperCase()
  if (q) activeDocType.value = q
  await loadCatalog()
  await loadTemplates()
})
</script>

<style scoped>
.pt-shell {
  display: flex;
  height: calc(100vh - 116px);
  background: #fff;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  overflow: hidden;
}
.pt-tree {
  width: 192px;
  border-right: 1px solid #e5e7eb;
  background: #fafbfd;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}
.pt-tree.collapsed {
  width: 38px;
}
.pt-tree-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  font-size: 13px;
  font-weight: 700;
  color: #334155;
  border-bottom: 1px solid #edf0f5;
}
.collapse-btn {
  border: 1px solid #d1d5db;
  background: #fff;
  width: 22px;
  height: 22px;
  border-radius: 4px;
  cursor: pointer;
  color: #64748b;
}
.pt-tree-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 6px 0;
}
.pt-group-hd {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 12px;
  font-size: 12.5px;
  font-weight: 700;
  color: #1f2937;
  cursor: pointer;
}
.pt-doc-item {
  padding: 7px 14px 7px 26px;
  font-size: 12.5px;
  color: #4b5563;
  cursor: pointer;
  border-left: 3px solid transparent;
}
.pt-doc-item:hover {
  background: #f1f5f9;
}
.pt-doc-item.active {
  background: #fff4eb;
  color: #f97316;
  font-weight: 600;
  border-left-color: #f97316;
}
.pt-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.pt-topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  border-bottom: 1px solid #e5e7eb;
  flex-wrap: wrap;
}
.pt-top-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.pt-top-left .lbl {
  font-size: 12.5px;
  color: #64748b;
}
.tpl-pills {
  display: flex;
  gap: 6px;
  margin-left: 6px;
  flex-wrap: wrap;
}
.tpl-pill {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 10px;
  font-size: 12px;
  border: 1px solid #d1d5db;
  background: #fff;
  border-radius: 14px;
  cursor: pointer;
  color: #374151;
}
.tpl-pill.active {
  border-color: #f97316;
  background: #fff7ed;
  color: #ea580c;
  font-weight: 600;
}
.def-badge {
  font-size: 10px;
  background: #f97316;
  color: #fff;
  padding: 0 5px;
  border-radius: 8px;
}
.pt-top-actions {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}
.pt-workspace {
  flex: 1;
  min-height: 0;
  display: flex;
}
.pt-config-pane {
  width: 370px;
  border-right: 1px solid #e5e7eb;
  display: flex;
  flex-direction: column;
  flex-shrink: 0;
}
.cfg-tabs {
  display: flex;
  border-bottom: 1px solid #e5e7eb;
  background: #f8fafc;
}
.cfg-tabs button {
  flex: 1;
  padding: 9px 4px;
  border: none;
  background: transparent;
  cursor: pointer;
  font-size: 12.5px;
  color: #4b5563;
  border-bottom: 2px solid transparent;
}
.cfg-tabs button.active {
  color: #f97316;
  font-weight: 700;
  background: #fff;
  border-bottom-color: #f97316;
}
.cfg-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 12px 14px;
}
.pair-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.margin-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 6px;
}
.margin-grid > div {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 11.5px;
  color: #64748b;
}
.margin-grid :deep(.el-input-number) {
  width: 50px;
}
.sub-hint {
  margin-left: 8px;
  font-size: 11.5px;
  color: #94a3b8;
}
.chk-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 2px 8px;
}
.field-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.list-hint {
  font-size: 12px;
  color: #64748b;
  margin-bottom: 4px;
}
.field-item-row {
  display: flex;
  align-items: center;
  gap: 6px;
}
.fkey {
  font-size: 11px;
  color: #94a3b8;
  max-width: 78px;
  overflow: hidden;
  text-overflow: ellipsis;
}
.col-item-card {
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 8px;
  background: #fafbfd;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.col-top,
.col-sub {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
}
.ord-btn {
  width: 24px;
  height: 24px;
  border: 1px solid #d1d5db;
  background: #fff;
  border-radius: 4px;
  cursor: pointer;
  color: #475569;
}
.ord-btn:disabled {
  opacity: 0.35;
  cursor: not-allowed;
}
.pt-preview-pane {
  flex: 1;
  min-width: 0;
  background: #e9eef5;
  display: flex;
  flex-direction: column;
}
.preview-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 14px;
  background: #f8fafc;
  border-bottom: 1px solid #e5e7eb;
  font-size: 12px;
  color: #475569;
}
.zoom-group {
  display: flex;
  align-items: center;
  gap: 6px;
}
.preview-canvas-scroll {
  flex: 1;
  overflow: auto;
  padding: 18px;
  display: flex;
  justify-content: center;
  align-items: flex-start;
}
.paper-sheet-box {
  background: #fff;
  box-shadow: 0 6px 24px rgba(15, 23, 42, 0.14);
  box-sizing: border-box;
  flex-shrink: 0;
}
</style>
