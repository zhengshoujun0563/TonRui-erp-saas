<template>
  <div class="vc-page" v-loading="loading">
    <!-- 左侧可折叠单据/基本档案树（1:1 对齐好生意） -->
    <aside class="vc-left" :class="{ collapsed: leftCollapsed }">
      <div class="vc-left-top">
        <span v-if="!leftCollapsed" class="vc-left-title">单据与档案</span>
        <button class="vc-collapse-btn" :title="leftCollapsed ? '展开左侧列表' : '收起左侧列表'" @click="leftCollapsed = !leftCollapsed">
          {{ leftCollapsed ? '»' : '«' }}
        </button>
      </div>

      <div v-if="!leftCollapsed" class="vc-tree-scroll">
        <div v-for="grp in docGroups" :key="grp.groupCode" class="vc-group">
          <div class="vc-group-head" @click="toggleGroup(grp.groupCode)">
            <span class="vc-caret">{{ expandedGroups[grp.groupCode] ? '⌄' : '›' }}</span>
            <span>{{ grp.groupName }}</span>
          </div>
          <div v-show="expandedGroups[grp.groupCode]" class="vc-group-items">
            <div
              v-for="d in grp.items"
              :key="d.code"
              class="vc-doc-item"
              :class="{ active: activeDocType === d.code }"
              @click="switchDoc(d.code)"
            >
              {{ d.label }}
            </div>
          </div>
        </div>
      </div>
    </aside>

    <!-- 右侧主工作区 -->
    <section class="vc-right">
      <!-- 顶部当前单据 + 右上角 记忆和汇总设置 -->
      <div class="vc-topbar">
        <div class="vc-cur-title">
          当前设置单据：<strong>{{ currentDocItem?.label || activeDocType }}</strong>
          <span class="vc-ver-pill">v{{ templateVersion }}</span>
          <span v-if="isDirty" class="vc-dirty-pill">有未保存修改</span>
        </div>
        <button class="vc-mem-btn" @click="memoryDrawer = true">
          <span class="ico">⚙</span>
          <span>记忆和汇总设置</span>
        </button>
      </div>

      <!-- 一级区域页签：表头区 / 表体区-xxx明细 / 表尾区 -->
      <div class="vc-section-tabs">
        <button
          class="vc-sec-tab"
          :class="{ active: activeSection === 'HEADER' }"
          @click="activeSection = 'HEADER'"
        >
          {{ isMasterDoc ? '基本资料区' : '表头区' }}
          <span class="sec-cnt">{{ countVisible('HEADER') }}/{{ countSection('HEADER') }}</span>
        </button>
        <button
          v-if="currentDocItem?.hasBody !== false"
          class="vc-sec-tab"
          :class="{ active: activeSection === 'BODY' }"
          @click="activeSection = 'BODY'"
        >
          {{ currentDocItem?.bodyTabLabel || `表体区-${currentDocItem?.label || ''}明细` }}
          <span class="sec-cnt">{{ countVisible('BODY') }}/{{ countSection('BODY') }}</span>
        </button>
        <button
          class="vc-sec-tab"
          :class="{ active: activeSection === 'FOOTER' }"
          @click="activeSection = 'FOOTER'"
        >
          {{ isMasterDoc ? '系统信息区' : '表尾区' }}
          <span class="sec-cnt">{{ countVisible('FOOTER') }}/{{ countSection('FOOTER') }}</span>
        </button>
      </div>

      <!-- 二级模式切换：字段设置 | 布局调整（居中偏右，与好生意一致） -->
      <div class="vc-mode-bar">
        <div class="vc-mode-left">
          <el-input
            v-model="fieldSearch"
            clearable
            size="small"
            placeholder="快速定位列名 / 显示名称"
            style="width: 210px"
          />
          <el-checkbox v-model="onlyShowVisible" size="small">仅看已显示字段</el-checkbox>
        </div>
        <div class="vc-mode-tabs">
          <button
            class="vc-mode-tab"
            :class="{ active: activeMode === 'FIELDS' }"
            @click="activeMode = 'FIELDS'"
          >
            字段设置
          </button>
          <button
            class="vc-mode-tab"
            :class="{ active: activeMode === 'LAYOUT' }"
            @click="activeMode = 'LAYOUT'"
          >
            布局调整
          </button>
        </div>
        <div class="vc-mode-right">
          <el-button link size="small" @click="resetTpl">恢复系统默认模板</el-button>
        </div>
      </div>

      <!-- ========== 模式一：字段设置（完全对齐好生意 7 列矩阵） ========== -->
      <div v-if="activeMode === 'FIELDS'" class="vc-table-area">
        <el-table
          :data="displayedSectionFields"
          border
          :row-class-name="rowClassName"
          height="100%"
          class="vc-field-table"
        >
          <el-table-column type="index" label="序号" width="60" align="center" />

          <el-table-column label="列名" min-width="195">
            <template #default="{ row }">
              <div class="col-name-cell">
                <div class="col-name-main">
                  <span>{{ row.baseLabel }}</span>
                  <el-tooltip v-if="row.helpTip" :content="row.helpTip" placement="top">
                    <span class="q-mark">?</span>
                  </el-tooltip>
                  <el-tag v-if="row.isCore" size="small" type="danger" effect="plain" class="mini-tag">核心</el-tag>
                  <el-tag v-if="row.isCustom" size="small" type="success" effect="plain" class="mini-tag">自定</el-tag>
                  <el-tag v-if="row.parentFieldKey" size="small" type="warning" effect="plain" class="mini-tag">引用</el-tag>
                </div>
                <!-- 好生意原版 (+) 展开关联引用属性按钮 -->
                <el-tooltip
                  v-if="row.refSource && refAttrMap[row.refSource]?.length"
                  :content="`添加「${row.baseLabel}」的关联带出属性（编码/联系人/电话等）`"
                  placement="top"
                >
                  <button class="ref-plus-btn" @click.stop="openRefDialog(row)">+</button>
                </el-tooltip>
              </div>
            </template>
          </el-table-column>

          <el-table-column min-width="180">
            <template #header>
              <span class="req-star">*</span> 显示名称
            </template>
            <template #default="{ row }">
              <el-input v-model="row.displayName" size="small" @input="markDirty" />
            </template>
          </el-table-column>

          <el-table-column label="默认值" min-width="165">
            <template #default="{ row }">
              <div v-if="!row.isSystemReadonly" class="default-cell">
                <el-select
                  v-if="row.dataType === 'ENUM' && row.enumTypeCode && enumMap[row.enumTypeCode]"
                  v-model="row.defaultValue"
                  clearable
                  size="small"
                  placeholder="无默认"
                  style="width: 100%"
                  @change="markDirty"
                >
                  <el-option
                    v-for="op in enumMap[row.enumTypeCode]"
                    :key="op.itemCode"
                    :label="op.itemName"
                    :value="op.itemCode"
                  />
                </el-select>
                <el-select
                  v-else-if="row.dataType === 'DATE'"
                  v-model="row.defaultValue"
                  clearable
                  allow-create
                  filterable
                  size="small"
                  placeholder="留空或选动态日期"
                  style="width: 100%"
                  @change="markDirty"
                >
                  <el-option label="当天日期 ({TODAY})" value="{TODAY}" />
                </el-select>
                <el-input
                  v-else
                  v-model="row.defaultValue"
                  size="small"
                  placeholder=""
                  @input="markDirty"
                />
              </div>
              <span v-else class="ro-dash">—</span>
            </template>
          </el-table-column>

          <el-table-column label="显示" width="84" align="center">
            <template #default="{ row }">
              <el-checkbox
                v-model="row.visible"
                :disabled="row.isCore"
                @change="onVisibleChange(row)"
              />
            </template>
          </el-table-column>

          <el-table-column label="必录" width="84" align="center">
            <template #default="{ row }">
              <el-checkbox
                v-model="row.required"
                :disabled="!row.visible || row.isCore || row.isSystemReadonly || row.readonly"
                @change="markDirty"
              />
            </template>
          </el-table-column>

          <el-table-column width="94" align="center">
            <template #header>
              <span>只读</span>
              <el-tooltip content="勾选后开单时该字段不可手工修改；系统自动回写/汇总字段默认锁定只读" placement="top">
                <span class="q-mark" style="margin-left: 3px">?</span>
              </el-tooltip>
            </template>
            <template #default="{ row }">
              <el-checkbox
                v-model="row.readonly"
                :disabled="row.isSystemReadonly || row.isCore"
                @change="onReadonlyChange(row)"
              />
            </template>
          </el-table-column>

          <el-table-column v-if="activeSection === 'BODY'" label="合计" width="70" align="center">
            <template #default="{ row }">
              <el-checkbox
                v-model="row.showSum"
                :disabled="row.dataType !== 'DECIMAL'"
                @change="markDirty"
              />
            </template>
          </el-table-column>

          <el-table-column label="排序 / 操作" width="128" align="center">
            <template #default="{ row, $index }">
              <el-button link size="small" :disabled="$index === 0" @click="moveField(row, -1)">↑</el-button>
              <el-button link size="small" :disabled="$index === displayedSectionFields.length - 1" @click="moveField(row, 1)">↓</el-button>
              <el-button
                v-if="row.isCustom || row.parentFieldKey"
                link
                type="danger"
                size="small"
                @click="removeField(row)"
              >
                删
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- ========== 模式二：布局调整（所见即所得拖拽排版） ========== -->
      <div v-else class="vc-layout-area">
        <!-- 表头 / 表尾 栅格布局设计器 -->
        <template v-if="activeSection !== 'BODY'">
          <div class="layout-toolbar">
            <div class="layout-tip">
              拖动下方字段卡片可调整在单据表单中的显示先后顺序；点击右侧「1栏 / 2栏 / 整行」可控制字段跨栏宽度。
            </div>
            <div class="layout-cols-ctrl">
              <span>每行显示：</span>
              <el-radio-group
                v-model="currentColsModel"
                size="small"
                @change="markDirty"
              >
                <el-radio-button :value="3">3 栏</el-radio-button>
                <el-radio-button :value="4">4 栏</el-radio-button>
              </el-radio-group>
            </div>
          </div>

          <div
            class="layout-grid-canvas"
            :style="{ gridTemplateColumns: `repeat(${currentColsModel}, minmax(0, 1fr))` }"
          >
            <div
              v-for="f in visibleSectionFields"
              :key="f.fieldKey"
              class="layout-field-card"
              :class="{ dragging: dragKey === f.fieldKey, readonly: f.readonly }"
              :style="{ gridColumn: `span ${Math.min(f.colSpan || 1, currentColsModel)}` }"
              draggable="true"
              @dragstart="onDragStart(f.fieldKey)"
              @dragover.prevent
              @drop="onDrop(f.fieldKey)"
              @dragend="dragKey = null"
            >
              <div class="lfc-head">
                <span class="lfc-drag">⋮⋮</span>
                <span class="lfc-label">
                  <em v-if="f.required" class="req-star">*</em>{{ f.displayName }}
                </span>
                <div class="lfc-spans">
                  <button
                    :class="{ active: (f.colSpan || 1) === 1 }"
                    @click="setColSpan(f, 1)"
                  >1栏</button>
                  <button
                    :class="{ active: f.colSpan === 2 }"
                    @click="setColSpan(f, 2)"
                  >2栏</button>
                  <button
                    :class="{ active: (f.colSpan || 1) >= currentColsModel }"
                    @click="setColSpan(f, currentColsModel)"
                  >整行</button>
                </div>
              </div>
              <div class="lfc-mock-input">
                <span>{{ f.defaultValue ? `默认：${f.defaultValue}` : (f.readonly ? '系统自动带出（只读）' : `请输入${f.displayName}`) }}</span>
              </div>
            </div>
          </div>
        </template>

        <!-- 表体区：表格列顺序、列宽、固定列可视化设计器 -->
        <template v-else>
          <div class="layout-toolbar">
            <div class="layout-tip">
              拖动列卡片即可调整单据明细表头顺序，并可微调每列宽度（px）、冻结列方向及合计行开关。
            </div>
            <div class="layout-cols-ctrl">
              <span>表体行密度：</span>
              <el-radio-group v-model="layoutConfig.tableDensity" size="small" @change="markDirty">
                <el-radio-button value="compact">紧凑</el-radio-button>
                <el-radio-button value="normal">标准</el-radio-button>
                <el-radio-button value="loose">宽松</el-radio-button>
              </el-radio-group>
            </div>
          </div>

          <!-- 模拟实时表头预览条 -->
          <div class="body-preview-scroll">
            <div class="body-preview-header">
              <div class="bph-col seq">#</div>
              <div
                v-for="f in visibleSectionFields"
                :key="f.fieldKey"
                class="bph-col"
                :class="{ dragging: dragKey === f.fieldKey, 'is-fixed': f.fixedPos && f.fixedPos !== 'NONE' }"
                :style="{ width: `${f.colWidth || 130}px`, minWidth: `${f.colWidth || 130}px` }"
                draggable="true"
                @dragstart="onDragStart(f.fieldKey)"
                @dragover.prevent
                @drop="onDrop(f.fieldKey)"
                @dragend="dragKey = null"
              >
                <span class="bph-drag">⋮⋮</span>
                <span><em v-if="f.required" class="req-star">*</em>{{ f.displayName }}</span>
                <span v-if="f.showSum" class="sum-badge">Σ</span>
              </div>
            </div>
          </div>

          <!-- 列宽与固定列精细调节表 -->
          <el-table :data="visibleSectionFields" border size="small" style="margin-top: 12px">
            <el-table-column type="index" label="列序" width="60" align="center" />
            <el-table-column prop="displayName" label="显示名称" min-width="150" />
            <el-table-column label="列宽 (px)" width="220">
              <template #default="{ row }">
                <div style="display: flex; align-items: center; gap: 8px">
                  <el-slider v-model="row.colWidth" :min="70" :max="380" :step="10" style="flex: 1" @change="markDirty" />
                  <span style="width: 44px; text-align: right; font-size: 12px">{{ row.colWidth || 130 }}px</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="冻结列" width="160" align="center">
              <template #default="{ row }">
                <el-select v-model="row.fixedPos" size="small" style="width: 115px" @change="markDirty">
                  <el-option label="不冻结" value="NONE" />
                  <el-option label="左侧固定" value="LEFT" />
                  <el-option label="右侧固定" value="RIGHT" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="表尾合计" width="90" align="center">
              <template #default="{ row }">
                <el-checkbox v-model="row.showSum" :disabled="row.dataType !== 'DECIMAL'" @change="markDirty" />
              </template>
            </el-table-column>
          </el-table>
        </template>
      </div>

      <!-- 底部操作条（左下角 管理自定义字段 + 右下角 取消 / 保存，1:1 复刻截图红框） -->
      <div class="vc-footer">
        <div class="vc-footer-left">
          <el-tooltip content="自定义字段可添加到表头、表体或表尾，支持文本/数值/日期/下拉枚举/开关，数据自动持久化保存" placement="top">
            <span class="q-mark lg">?</span>
          </el-tooltip>
          <button class="vc-custom-link" @click="customDrawer = true">
            <span>⚙</span>
            <span>管理自定义字段</span>
            <span v-if="customFieldsList.length" class="cf-cnt">({{ customFieldsList.length }})</span>
          </button>
        </div>
        <div class="vc-footer-right">
          <el-button @click="cancelChanges">取消</el-button>
          <el-button type="primary" :loading="saving" @click="saveTemplate">保存</el-button>
        </div>
      </div>
    </section>

    <!-- ========== 弹窗 1：点击列名旁 (+) 添加关联引用属性 ========== -->
    <el-dialog v-model="refDialog" :title="`添加「${activeRefParent?.baseLabel || ''}」的关联显示字段`" width="460px">
      <div class="ref-dialog-tip">
        勾选后将在当前区域追加只读引用字段；开单选择「{{ activeRefParent?.displayName }}」时自动带出对应档案信息。
      </div>
      <div class="ref-attr-list">
        <el-checkbox-group v-model="selectedRefAttrKeys">
          <div v-for="attr in activeRefAttrs" :key="attr.attrKey" class="ref-attr-row">
            <el-checkbox :value="attr.attrKey">
              <strong>{{ activeRefParent?.displayName }}·{{ attr.attrLabel }}</strong>
              <span class="ref-attr-code">({{ attr.attrKey }})</span>
            </el-checkbox>
          </div>
        </el-checkbox-group>
      </div>
      <template #footer>
        <el-button @click="refDialog = false">取消</el-button>
        <el-button type="primary" @click="confirmRefAttrs">确定添加</el-button>
      </template>
    </el-dialog>

    <!-- ========== 抽屉 2：管理自定义字段（增/改/删完整闭环） ========== -->
    <el-drawer v-model="customDrawer" :title="`管理自定义字段 · ${currentDocItem?.label || ''}`" size="560px">
      <div class="cf-drawer-body">
        <div class="cf-add-card">
          <div class="cf-card-title">新增自定义字段</div>
          <el-form :model="customForm" label-width="90px" size="small">
            <el-form-item label="所属区域">
              <el-radio-group v-model="customForm.section">
                <el-radio value="HEADER">{{ isMasterDoc ? '基本资料区' : '表头区' }}</el-radio>
                <el-radio v-if="currentDocItem?.hasBody !== false" value="BODY">表体区</el-radio>
                <el-radio value="FOOTER">{{ isMasterDoc ? '系统信息区' : '表尾区' }}</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="显示名称" required>
              <el-input v-model="customForm.displayName" placeholder="如：物流单号 / 批次来源 / 质检等级" @input="autoSuggestKey" />
            </el-form-item>
            <el-form-item label="字段编码" required>
              <el-input v-model="customForm.fieldKey" placeholder="英文字母下划线，如 custom_logistics_no" />
            </el-form-item>
            <el-form-item label="数据类型">
              <el-select v-model="customForm.dataType" style="width: 100%">
                <el-option label="单行文本 (TEXT)" value="TEXT" />
                <el-option label="数值/金额 (DECIMAL)" value="DECIMAL" />
                <el-option label="日期 (DATE)" value="DATE" />
                <el-option label="下拉枚举 (ENUM · 联动枚举档案)" value="ENUM" />
                <el-option label="勾选开关 (BOOLEAN)" value="BOOLEAN" />
              </el-select>
            </el-form-item>
            <el-form-item v-if="customForm.dataType === 'ENUM'" label="绑定枚举" required>
              <el-select v-model="customForm.enumTypeCode" filterable style="width: 100%" placeholder="选择系统管理→枚举档案">
                <el-option
                  v-for="eg in enumGroups"
                  :key="eg.typeCode"
                  :label="`${eg.typeName} (${eg.typeCode})`"
                  :value="eg.typeCode"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="默认值">
              <el-input v-model="customForm.defaultValue" placeholder="选填，日期支持 {TODAY}" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" @click="addCustomField">+ 添加到当前模板</el-button>
            </el-form-item>
          </el-form>
        </div>

        <div class="cf-list-head">当前单据已有自定义字段（共 {{ customFieldsList.length }} 个，每区上限 10 个）</div>
        <el-table :data="customFieldsList" border size="small" empty-text="当前单据还没有自定义字段">
          <el-table-column label="区域" width="80" align="center">
            <template #default="{ row }">
              {{ row.section === 'HEADER' ? '表头' : row.section === 'BODY' ? '表体' : '表尾' }}
            </template>
          </el-table-column>
          <el-table-column prop="displayName" label="显示名称" min-width="120" />
          <el-table-column prop="fieldKey" label="编码" width="135" show-overflow-tooltip />
          <el-table-column label="类型" width="90" align="center">
            <template #default="{ row }">{{ DATA_TYPE_LABELS[row.dataType] || row.dataType }}</template>
          </el-table-column>
          <el-table-column label="操作" width="70" align="center">
            <template #default="{ row }">
              <el-button link type="danger" size="small" @click="removeField(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="cf-save-hint">提示：添加或删除自定义字段后，请点击主界面右下角「保存」按钮使模板生效。</div>
      </div>
    </el-drawer>

    <!-- ========== 抽屉 3：记忆和汇总设置 ========== -->
    <el-drawer v-model="memoryDrawer" :title="`记忆和汇总设置 · ${currentDocItem?.label || ''}`" size="440px">
      <div class="mem-drawer-body">
        <div class="mem-group-title">开单习惯记忆设置</div>
        <p class="mem-group-desc">开启后，每次新开此类单据将自动带出上次保存时所选的常用值，大幅提升录单效率。</p>
        <div class="mem-checks">
          <el-checkbox v-model="memoryConfig.rememberWarehouse" @change="markDirty">记住上次选择的仓库</el-checkbox>
          <el-checkbox v-model="memoryConfig.rememberHandler" @change="markDirty">记住上次选择的业务员 / 经手人</el-checkbox>
          <el-checkbox v-model="memoryConfig.rememberDept" @change="markDirty">记住上次选择的部门</el-checkbox>
          <el-checkbox v-model="memoryConfig.rememberAccount" @change="markDirty">记住上次选择的结算账号</el-checkbox>
          <el-checkbox v-model="memoryConfig.rememberSettlement" @change="markDirty">记住上次选择的结算方式</el-checkbox>
          <el-checkbox v-model="memoryConfig.rememberTaxRate" @change="markDirty">记住上次填写的税率</el-checkbox>
        </div>

        <el-divider />

        <div class="mem-group-title">表体明细汇总行设置</div>
        <p class="mem-group-desc">控制开单明细表格底部是否展示合计行以及参与汇总的核心指标。</p>
        <div class="mem-checks">
          <el-checkbox v-model="memoryConfig.showFooterSummary" @change="markDirty">表体底部启用合计汇总行</el-checkbox>
          <el-checkbox v-model="memoryConfig.showQtySum" :disabled="!memoryConfig.showFooterSummary" @change="markDirty">汇总数量合计</el-checkbox>
          <el-checkbox v-model="memoryConfig.showAmountSum" :disabled="!memoryConfig.showFooterSummary" @change="markDirty">汇总金额合计</el-checkbox>
          <el-checkbox v-model="memoryConfig.showTaxAmountSum" :disabled="!memoryConfig.showFooterSummary" @change="markDirty">汇总税额 / 含税金额合计</el-checkbox>
        </div>

        <div style="margin-top: 24px; display: flex; justify-content: flex-end; gap: 8px">
          <el-button @click="memoryDrawer = false">关闭</el-button>
          <el-button type="primary" :loading="saving" @click="saveAndCloseMemory">保存并生效</el-button>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'
import {
  DEFAULT_LAYOUT_CONFIG,
  DEFAULT_MEMORY_CONFIG,
  invalidateDocTemplate,
  parseJsonSafe,
  type DocTemplateField,
  type LayoutConfig,
  type MemorySummaryConfig
} from '../../composables/useDocTemplate'

defineOptions({ name: 'VoucherConfigView' })

interface DocItem {
  code: string
  label: string
  bodyTabLabel: string
  hasBody: boolean
}
interface DocGroup {
  groupCode: string
  groupName: string
  items: DocItem[]
}
interface RefAttrDef {
  attrKey: string
  attrLabel: string
  dataType: string
}

const DATA_TYPE_LABELS: Record<string, string> = {
  TEXT: '文本',
  DECIMAL: '数值',
  DATE: '日期',
  ENUM: '下拉枚举',
  BOOLEAN: '开关',
  REF: '档案引用'
}

const route = useRoute()
const loading = ref(false)
const saving = ref(false)
const leftCollapsed = ref(false)
const isDirty = ref(false)

const docGroups = ref<DocGroup[]>([])
const expandedGroups = reactive<Record<string, boolean>>({
  PURCHASE: true,
  SALES: true,
  INVENTORY: true,
  FINANCE: true,
  MASTER: true
})
const refAttrMap = ref<Record<string, RefAttrDef[]>>({})
const enumGroups = ref<any[]>([])
const enumMap = ref<Record<string, Array<{ itemCode: string; itemName: string }>>>({})

const activeDocType = ref<string>('PR')
const activeSection = ref<'HEADER' | 'BODY' | 'FOOTER'>('HEADER')
const activeMode = ref<'FIELDS' | 'LAYOUT'>('FIELDS')
const fieldSearch = ref('')
const onlyShowVisible = ref(false)

const templateVersion = ref(1)
const fields = ref<DocTemplateField[]>([])
const memoryConfig = reactive<MemorySummaryConfig>({ ...DEFAULT_MEMORY_CONFIG })
const layoutConfig = reactive<LayoutConfig>({ ...DEFAULT_LAYOUT_CONFIG })

// (+) 关联引用字段弹窗
const refDialog = ref(false)
const activeRefParent = ref<DocTemplateField | null>(null)
const selectedRefAttrKeys = ref<string[]>([])

// 管理自定义字段抽屉
const customDrawer = ref(false)
const customForm = reactive({
  section: 'HEADER' as 'HEADER' | 'BODY' | 'FOOTER',
  fieldKey: '',
  displayName: '',
  dataType: 'TEXT',
  enumTypeCode: '',
  defaultValue: ''
})

// 记忆和汇总设置抽屉
const memoryDrawer = ref(false)

// 布局拖拽状态
const dragKey = ref<string | null>(null)

const currentDocItem = computed<DocItem | undefined>(() => {
  for (const g of docGroups.value) {
    const f = g.items.find((i) => i.code === activeDocType.value)
    if (f) return f
  }
  return undefined
})

const isMasterDoc = computed(() => activeDocType.value.startsWith('MST_'))

const currentColsModel = computed<3 | 4>({
  get() {
    return activeSection.value === 'FOOTER' ? layoutConfig.footerCols : layoutConfig.headerCols
  },
  set(v) {
    if (activeSection.value === 'FOOTER') layoutConfig.footerCols = v
    else layoutConfig.headerCols = v
  }
})

const allSectionFields = computed(() =>
  fields.value
    .filter((f) => f.section === activeSection.value)
    .sort((a, b) => a.sortOrder - b.sortOrder)
)

const displayedSectionFields = computed(() => {
  const kw = fieldSearch.value.trim().toLowerCase()
  return allSectionFields.value.filter((f) => {
    if (onlyShowVisible.value && !f.visible) return false
    if (!kw) return true
    return (
      String(f.baseLabel || '').toLowerCase().includes(kw) ||
      String(f.displayName || '').toLowerCase().includes(kw) ||
      String(f.fieldKey || '').toLowerCase().includes(kw)
    )
  })
})

const visibleSectionFields = computed(() => allSectionFields.value.filter((f) => f.visible))

const customFieldsList = computed(() => fields.value.filter((f) => f.isCustom))

const activeRefAttrs = computed(() => {
  if (!activeRefParent.value?.refSource) return []
  return refAttrMap.value[activeRefParent.value.refSource] || []
})

function countSection(sec: string) {
  return fields.value.filter((f) => f.section === sec).length
}
function countVisible(sec: string) {
  return fields.value.filter((f) => f.section === sec && f.visible).length
}
function toggleGroup(code: string) {
  expandedGroups[code] = !expandedGroups[code]
}
function markDirty() {
  isDirty.value = true
}

function rowClassName({ row }: { row: DocTemplateField }) {
  if (row.isSystemReadonly) return 'vc-row-sysro'
  if (row.isCustom) return 'vc-row-custom'
  return ''
}

function onVisibleChange(row: DocTemplateField) {
  if (!row.visible) row.required = false
  markDirty()
}

function onReadonlyChange(row: DocTemplateField) {
  if (row.readonly) row.required = false
  markDirty()
}

function moveField(row: DocTemplateField, delta: -1 | 1) {
  const list = allSectionFields.value
  const idx = list.findIndex((f) => f.fieldKey === row.fieldKey)
  const targetIdx = idx + delta
  if (idx < 0 || targetIdx < 0 || targetIdx >= list.length) return
  const swap = list[targetIdx]
  const tmp = row.sortOrder
  row.sortOrder = swap.sortOrder
  swap.sortOrder = tmp
  normalizeSectionSort(row.section)
  markDirty()
}

function normalizeSectionSort(sec: string) {
  fields.value
    .filter((f) => f.section === sec)
    .sort((a, b) => a.sortOrder - b.sortOrder)
    .forEach((f, i) => {
      f.sortOrder = i + 1
    })
}

function removeField(row: DocTemplateField) {
  const idx = fields.value.findIndex((f) => f.section === row.section && f.fieldKey === row.fieldKey)
  if (idx >= 0) {
    fields.value.splice(idx, 1)
    normalizeSectionSort(row.section)
    markDirty()
  }
}

// 拖拽排序（布局调整模式）
function onDragStart(key: string) {
  dragKey.value = key
}

function onDrop(targetKey: string) {
  if (!dragKey.value || dragKey.value === targetKey) return
  const list = visibleSectionFields.value
  const fromIdx = list.findIndex((f) => f.fieldKey === dragKey.value)
  const toIdx = list.findIndex((f) => f.fieldKey === targetKey)
  if (fromIdx < 0 || toIdx < 0) return
  const reordered = [...list]
  const [moved] = reordered.splice(fromIdx, 1)
  reordered.splice(toIdx, 0, moved)
  const hidden = allSectionFields.value.filter((f) => !f.visible)
  ;[...reordered, ...hidden].forEach((f, idx) => {
    f.sortOrder = idx + 1
  })
  dragKey.value = null
  markDirty()
}

function setColSpan(f: DocTemplateField, span: number) {
  f.colSpan = span
  markDirty()
}

// 点击列名旁 (+) 展开关联字段
function openRefDialog(row: DocTemplateField) {
  activeRefParent.value = row
  const existingKeys = new Set(
    fields.value
      .filter((f) => f.section === row.section && f.parentFieldKey === row.fieldKey)
      .map((f) => f.fieldKey.replace(`${row.fieldKey}_`, ''))
  )
  selectedRefAttrKeys.value = Array.from(existingKeys)
  refDialog.value = true
}

function confirmRefAttrs() {
  if (!activeRefParent.value) return
  const parent = activeRefParent.value
  const attrs = activeRefAttrs.value
  const chosen = new Set(selectedRefAttrKeys.value)

  // 移除取消勾选的引用字段
  fields.value = fields.value.filter((f) => {
    if (f.section === parent.section && f.parentFieldKey === parent.fieldKey) {
      const shortKey = f.fieldKey.replace(`${parent.fieldKey}_`, '')
      return chosen.has(shortKey)
    }
    return true
  })

  // 新增新勾选的引用字段
  let maxSort = Math.max(0, ...allSectionFields.value.map((f) => f.sortOrder))
  for (const attr of attrs) {
    if (!chosen.has(attr.attrKey)) continue
    const fullKey = `${parent.fieldKey}_${attr.attrKey}`
    if (fields.value.some((f) => f.section === parent.section && f.fieldKey === fullKey)) continue
    fields.value.push({
      section: parent.section,
      fieldKey: fullKey,
      baseLabel: `${parent.baseLabel}·${attr.attrLabel}`,
      displayName: `${parent.displayName}${attr.attrLabel}`,
      printName: `${parent.displayName}${attr.attrLabel}`,
      defaultValue: '',
      dataType: attr.dataType,
      parentFieldKey: parent.fieldKey,
      helpTip: `选择「${parent.displayName}」后系统自动带出`,
      isCustom: false,
      isCore: false,
      isSystemReadonly: true,
      visible: true,
      required: false,
      readonly: true,
      colWidth: parent.section === 'BODY' ? 130 : null,
      colSpan: 1,
      fixedPos: 'NONE',
      showSum: false,
      sortOrder: ++maxSort
    })
  }
  normalizeSectionSort(parent.section)
  refDialog.value = false
  markDirty()
  ElMessage.success('关联引用字段已更新，记得点击右下角「保存」生效')
}

function autoSuggestKey() {
  if (!customForm.fieldKey || customForm.fieldKey.startsWith('custom_')) {
    const idx = customFieldsList.value.length + 1
    if (!customForm.fieldKey) {
      customForm.fieldKey = `custom_field_${idx}`
    }
  }
}

function addCustomField() {
  const key = customForm.fieldKey.trim().replace(/[^a-zA-Z0-9_]/g, '_')
  const name = customForm.displayName.trim()
  if (!key || !name) return ElMessage.warning('请填写自定义字段名称与编码')
  if (customForm.dataType === 'ENUM' && !customForm.enumTypeCode) {
    return ElMessage.warning('下拉枚举类型必须选择绑定的枚举档案')
  }
  if (fields.value.some((f) => f.section === customForm.section && f.fieldKey === key)) {
    return ElMessage.warning('该区域已存在相同字段编码')
  }
  const secList = fields.value.filter((f) => f.section === customForm.section)
  const maxSort = secList.reduce((m, f) => Math.max(m, f.sortOrder), 0)
  fields.value.push({
    section: customForm.section,
    fieldKey: key,
    baseLabel: name,
    displayName: name,
    printName: name,
    defaultValue: customForm.defaultValue || '',
    dataType: customForm.dataType,
    enumTypeCode: customForm.dataType === 'ENUM' ? customForm.enumTypeCode : null,
    isCustom: true,
    isCore: false,
    isSystemReadonly: false,
    visible: true,
    required: false,
    readonly: false,
    colWidth: customForm.section === 'BODY' ? 140 : null,
    colSpan: 1,
    fixedPos: 'NONE',
    showSum: false,
    sortOrder: maxSort + 1
  })
  activeSection.value = customForm.section
  customForm.fieldKey = ''
  customForm.displayName = ''
  customForm.defaultValue = ''
  markDirty()
  ElMessage.success(`已添加自定义字段「${name}」，请点击主界面右下角「保存」`)
}

async function loadCatalogAndEnums() {
  const [catRes, enumRes] = await Promise.all([
    http.get<ApiResponse<any>>('/system/doc-templates/catalog'),
    http.get<ApiResponse<any[]>>('/system/enums')
  ])
  docGroups.value = catRes.data.data?.groups || []
  refAttrMap.value = catRes.data.data?.refAttributes || {}
  enumGroups.value = enumRes.data.data || []
  const em: Record<string, Array<{ itemCode: string; itemName: string }>> = {}
  for (const g of enumGroups.value) {
    em[g.typeCode] = (g.items || []).filter((i: any) => i.status !== 'DISABLED')
  }
  enumMap.value = em
}

async function loadTemplate() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any>>(`/system/doc-templates/${activeDocType.value}`)
    const d = data.data
    templateVersion.value = d.templateVersion || 1
    fields.value = (d.fields || []).map((f: any) => ({
      ...f,
      colWidth: f.colWidth || (f.section === 'BODY' ? 130 : null),
      colSpan: f.colSpan || 1,
      fixedPos: f.fixedPos || 'NONE'
    }))
    Object.assign(memoryConfig, parseJsonSafe(d.memoryConfigJson, DEFAULT_MEMORY_CONFIG))
    Object.assign(layoutConfig, parseJsonSafe(d.layoutConfigJson, DEFAULT_LAYOUT_CONFIG))
    if (currentDocItem.value?.hasBody === false && activeSection.value === 'BODY') {
      activeSection.value = 'HEADER'
    }
    isDirty.value = false
  } finally {
    loading.value = false
  }
}

async function switchDoc(code: string) {
  if (code === activeDocType.value) return
  if (isDirty.value) {
    try {
      await ElMessageBox.confirm('当前单据模板有未保存的修改，切换单据将丢弃未保存内容，是否继续？', '未保存提醒', {
        type: 'warning',
        confirmButtonText: '放弃并切换',
        cancelButtonText: '留下保存'
      })
    } catch {
      return
    }
  }
  activeDocType.value = code
  activeSection.value = 'HEADER'
  fieldSearch.value = ''
  await loadTemplate()
}

async function cancelChanges() {
  if (!isDirty.value) return ElMessage.info('当前没有未保存的修改')
  await loadTemplate()
  ElMessage.success('已撤销未保存修改')
}

async function saveTemplate() {
  for (const f of fields.value) {
    if (!f.displayName || !f.displayName.trim()) {
      return ElMessage.warning(`字段「${f.baseLabel}」的显示名称不能为空`)
    }
  }
  saving.value = true
  try {
    const payload = {
      fields: fields.value.map((f) => ({
        section: f.section,
        fieldKey: f.fieldKey,
        displayName: f.displayName.trim(),
        printName: f.printName || f.displayName.trim(),
        defaultValue: f.defaultValue || null,
        dataType: f.dataType,
        enumTypeCode: f.enumTypeCode || null,
        refSource: f.refSource || null,
        parentFieldKey: f.parentFieldKey || null,
        helpTip: f.helpTip || null,
        isCustom: Boolean(f.isCustom),
        visible: Boolean(f.visible),
        required: Boolean(f.required),
        readonly: Boolean(f.readonly),
        colWidth: f.colWidth || null,
        colSpan: f.colSpan || 1,
        fixedPos: f.fixedPos || 'NONE',
        showSum: Boolean(f.showSum),
        sortOrder: f.sortOrder
      })),
      memoryConfigJson: JSON.stringify(memoryConfig),
      layoutConfigJson: JSON.stringify(layoutConfig)
    }
    await http.put(`/system/doc-templates/${activeDocType.value}`, payload)
    invalidateDocTemplate(activeDocType.value)
    ElMessage.success(`「${currentDocItem.value?.label || activeDocType.value}」模板已保存，对应业务表单已实时生效`)
    await loadTemplate()
  } finally {
    saving.value = false
  }
}

async function saveAndCloseMemory() {
  await saveTemplate()
  memoryDrawer.value = false
}

async function resetTpl() {
  await ElMessageBox.confirm(
    `确定将「${currentDocItem.value?.label || activeDocType.value}」恢复为系统出厂默认模板吗？（自定义字段与布局调整将被还原）`,
    '恢复默认模板',
    { type: 'warning' }
  )
  await http.post(`/system/doc-templates/${activeDocType.value}/reset`)
  invalidateDocTemplate(activeDocType.value)
  ElMessage.success('已恢复系统默认模板')
  await loadTemplate()
}

onMounted(async () => {
  await loadCatalogAndEnums()
  const qDoc = typeof route.query.docType === 'string' ? route.query.docType : ''
  if (qDoc && docGroups.value.some((g) => g.items.some((i) => i.code === qDoc))) {
    activeDocType.value = qDoc
  }
  await loadTemplate()
})
</script>

<style scoped>
.vc-page {
  display: flex;
  height: calc(100vh - 96px);
  min-height: 580px;
  background: #ffffff;
  border: 1px solid #e4e9f2;
  border-radius: 6px;
  overflow: hidden;
}

/* 左侧可折叠树 */
.vc-left {
  width: 196px;
  flex-shrink: 0;
  border-right: 1px solid #e6ebf3;
  background: #fafbfd;
  display: flex;
  flex-direction: column;
  transition: width 0.16s ease;
}
.vc-left.collapsed {
  width: 38px;
}
.vc-left-top {
  height: 42px;
  padding: 0 10px;
  border-bottom: 1px solid #edf1f7;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.vc-left-title {
  font-size: 13px;
  font-weight: 700;
  color: #374151;
}
.vc-collapse-btn {
  width: 22px;
  height: 22px;
  border: 1px solid #dce3ee;
  border-radius: 4px;
  background: #fff;
  color: #6b7280;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  line-height: 1;
}
.vc-collapse-btn:hover {
  color: #1890ff;
  border-color: #91caff;
}
.vc-tree-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 8px 0;
}
.vc-group {
  margin-bottom: 4px;
}
.vc-group-head {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  font-size: 13px;
  font-weight: 600;
  color: #374151;
  cursor: pointer;
  user-select: none;
}
.vc-group-head:hover {
  background: #f0f5fb;
}
.vc-caret {
  width: 12px;
  color: #8c95a6;
  font-size: 13px;
}
.vc-doc-item {
  padding: 7px 14px 7px 32px;
  font-size: 13px;
  color: #4b5563;
  cursor: pointer;
  border-left: 3px solid transparent;
  transition: background 0.12s, color 0.12s;
}
.vc-doc-item:hover {
  background: #f0f6ff;
  color: #1890ff;
}
.vc-doc-item.active {
  background: #fff3ea;
  color: #e86c1f;
  font-weight: 600;
  border-left-color: #f07b2c;
}

/* 右侧工作区 */
.vc-right {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.vc-topbar {
  height: 46px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #f0f3f8;
}
.vc-cur-title {
  font-size: 13.5px;
  color: #4b5563;
  display: flex;
  align-items: center;
  gap: 8px;
}
.vc-cur-title strong {
  color: #111827;
  font-size: 14px;
}
.vc-ver-pill {
  font-size: 11px;
  color: #1890ff;
  background: #edf6ff;
  padding: 1px 7px;
  border-radius: 10px;
  font-weight: 600;
}
.vc-dirty-pill {
  font-size: 11px;
  color: #d97706;
  background: #fef3c7;
  padding: 1px 7px;
  border-radius: 10px;
  font-weight: 600;
}
.vc-mem-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  border: 1px solid #ffd5b8;
  background: #fff8f3;
  color: #e86c1f;
  font-size: 13px;
  font-weight: 600;
  padding: 5px 12px;
  border-radius: 4px;
  cursor: pointer;
}
.vc-mem-btn:hover {
  background: #ffefe3;
  border-color: #f07b2c;
}

/* 一级区域页签 */
.vc-section-tabs {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 8px 20px 0;
  border-bottom: 1px solid #e6ebf3;
  background: #ffffff;
}
.vc-sec-tab {
  position: relative;
  padding: 8px 16px;
  border: 1px solid transparent;
  border-bottom: none;
  background: transparent;
  font-size: 13.5px;
  color: #4b5563;
  cursor: pointer;
  border-radius: 4px 4px 0 0;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.vc-sec-tab:hover {
  color: #e86c1f;
}
.vc-sec-tab.active {
  color: #e86c1f;
  font-weight: 700;
  background: #ffffff;
  border-color: #e6ebf3;
  margin-bottom: -1px;
  padding-bottom: 9px;
}
.vc-sec-tab.active::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 2px;
  background: #f07b2c;
  border-radius: 4px 4px 0 0;
}
.sec-cnt {
  font-size: 11px;
  color: #9ca3af;
  font-weight: 400;
}

/* 二级模式栏：字段设置 | 布局调整 */
.vc-mode-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 20px 8px;
  gap: 12px;
}
.vc-mode-left {
  display: flex;
  align-items: center;
  gap: 12px;
}
.vc-mode-tabs {
  display: inline-flex;
  align-items: center;
  border-bottom: 1px solid #ebeef5;
  gap: 24px;
}
.vc-mode-tab {
  padding: 6px 6px 8px;
  border: none;
  background: transparent;
  font-size: 13.5px;
  font-weight: 600;
  color: #6b7280;
  cursor: pointer;
  border-bottom: 2px solid transparent;
}
.vc-mode-tab.active {
  color: #111827;
  border-bottom-color: #f07b2c;
}

/* 字段矩阵区 */
.vc-table-area {
  flex: 1;
  min-height: 0;
  padding: 0 20px 10px;
}
.vc-field-table :deep(.vc-row-sysro) td {
  background-color: #fff5ee !important;
}
.vc-field-table :deep(.vc-row-custom) td {
  background-color: #f6ffed !important;
}
.col-name-cell {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
}
.col-name-main {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  flex-wrap: wrap;
}
.mini-tag {
  height: 18px;
  line-height: 16px;
  padding: 0 4px;
  font-size: 10.5px;
}
.ref-plus-btn {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  color: #64748b;
  font-size: 14px;
  line-height: 1;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.ref-plus-btn:hover {
  border-color: #f07b2c;
  color: #f07b2c;
  background: #fff7ed;
}
.req-star {
  color: #ef4444;
  font-style: normal;
  margin-right: 2px;
}
.q-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 15px;
  height: 15px;
  border-radius: 50%;
  border: 1px solid #9ca3af;
  color: #6b7280;
  font-size: 10.5px;
  cursor: help;
}
.q-mark.lg {
  width: 18px;
  height: 18px;
  font-size: 12px;
}
.ro-dash {
  color: #cbd5e1;
}

/* 布局调整设计器 */
.vc-layout-area {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 4px 20px 14px;
}
.layout-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  padding: 10px 14px;
  background: #f8fafc;
  border: 1px solid #e5eaf3;
  border-radius: 6px;
  margin-bottom: 14px;
}
.layout-tip {
  font-size: 12.5px;
  color: #64748b;
}
.layout-cols-ctrl {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: #374151;
}
.layout-grid-canvas {
  display: grid;
  gap: 12px;
  padding: 16px;
  background: #fcfdff;
  border: 1.5px dashed #cbd5e1;
  border-radius: 8px;
}
.layout-field-card {
  background: #ffffff;
  border: 1px solid #dce3ee;
  border-radius: 6px;
  padding: 10px 12px;
  cursor: grab;
  transition: border-color 0.14s, box-shadow 0.14s;
}
.layout-field-card:hover {
  border-color: #f07b2c;
  box-shadow: 0 3px 10px rgba(240, 123, 44, 0.12);
}
.layout-field-card.dragging {
  opacity: 0.45;
  border-style: dashed;
}
.layout-field-card.readonly {
  background: #fffaf5;
}
.lfc-head {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
}
.lfc-drag {
  color: #9ca3af;
  font-size: 12px;
  letter-spacing: -1px;
}
.lfc-label {
  flex: 1;
  font-size: 12.5px;
  font-weight: 600;
  color: #1f2937;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.lfc-spans {
  display: inline-flex;
  gap: 2px;
}
.lfc-spans button {
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  color: #64748b;
  font-size: 10.5px;
  padding: 1px 5px;
  border-radius: 3px;
  cursor: pointer;
}
.lfc-spans button.active {
  background: #fff3ea;
  border-color: #f07b2c;
  color: #e86c1f;
  font-weight: 600;
}
.lfc-mock-input {
  height: 28px;
  border: 1px solid #e5e7eb;
  border-radius: 4px;
  background: #f9fafb;
  padding: 0 8px;
  display: flex;
  align-items: center;
  font-size: 11.5px;
  color: #9ca3af;
}
.body-preview-scroll {
  overflow-x: auto;
  border: 1px solid #dce3ee;
  border-radius: 6px;
  background: #f8fafc;
}
.body-preview-header {
  display: flex;
  min-width: max-content;
}
.bph-col {
  height: 40px;
  padding: 0 10px;
  border-right: 1px solid #e2e8f0;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12.5px;
  font-weight: 600;
  color: #374151;
  background: #f1f5f9;
  cursor: grab;
  user-select: none;
}
.bph-col.seq {
  width: 48px;
  justify-content: center;
  cursor: default;
}
.bph-col.is-fixed {
  background: #edf6ff;
  color: #096dd9;
}
.bph-col.dragging {
  opacity: 0.45;
}
.bph-drag {
  color: #94a3b8;
  font-size: 11px;
}
.sum-badge {
  margin-left: auto;
  font-size: 10.5px;
  background: #e6f4ff;
  color: #1677ff;
  padding: 0 5px;
  border-radius: 3px;
}

/* 底部操作条 */
.vc-footer {
  height: 54px;
  padding: 0 20px;
  border-top: 1px solid #e6ebf3;
  background: #ffffff;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.vc-footer-left {
  display: flex;
  align-items: center;
  gap: 8px;
}
.vc-custom-link {
  border: none;
  background: transparent;
  color: #e86c1f;
  font-size: 13.5px;
  font-weight: 600;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 4px 6px;
  border-radius: 4px;
}
.vc-custom-link:hover {
  background: #fff3ea;
}
.cf-cnt {
  font-size: 12px;
  color: #f07b2c;
}
.vc-footer-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

/* 弹窗 & 抽屉内部样式 */
.ref-dialog-tip {
  font-size: 12.5px;
  color: #6b7280;
  margin-bottom: 12px;
  padding: 8px 10px;
  background: #f8fafc;
  border-radius: 4px;
}
.ref-attr-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.ref-attr-row {
  padding: 6px 8px;
  border-bottom: 1px dashed #edf1f7;
}
.ref-attr-code {
  color: #9ca3af;
  font-size: 12px;
  margin-left: 6px;
}
.cf-drawer-body {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.cf-add-card {
  background: #f9fafc;
  border: 1px solid #e6ebf3;
  border-radius: 6px;
  padding: 14px 16px 4px;
}
.cf-card-title {
  font-size: 13.5px;
  font-weight: 700;
  color: #1f2937;
  margin-bottom: 12px;
}
.cf-list-head {
  font-size: 13px;
  font-weight: 700;
  color: #374151;
}
.cf-save-hint {
  font-size: 12px;
  color: #d97706;
  background: #fffbeb;
  border: 1px solid #fde68a;
  padding: 8px 10px;
  border-radius: 4px;
}
.mem-group-title {
  font-size: 14px;
  font-weight: 700;
  color: #1f2937;
  margin-bottom: 4px;
}
.mem-group-desc {
  font-size: 12.5px;
  color: #6b7280;
  margin: 0 0 12px;
}
.mem-checks {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
</style>
