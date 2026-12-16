<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">档案自定义项设置</div>
      <div class="hsy-toolbar-right">
        <span class="quota-pill">
          当前档案配额：<strong>{{ currentEntity?.usedCount ?? fields.length }}</strong> / {{ maxPerEntity }}
        </span>
        <el-button size="small" type="primary" @click="openCreate">+ 新增自定义项</el-button>
      </div>
    </div>

    <div class="hsy-split">
      <!-- 左侧 6 大基础档案清单 -->
      <aside class="hsy-left-tree cf-tree">
        <div class="tree-head-tip">基础档案类型</div>
        <div
          v-for="e in entities"
          :key="e.entityType"
          class="hsy-tree-item"
          :class="{ active: activeEntity === e.entityType }"
          @click="selectEntity(e.entityType)"
        >
          <span>{{ e.label }}</span>
          <span class="cnt">{{ e.usedCount }}/{{ e.maxCount }}</span>
        </div>
      </aside>

      <!-- 右侧自定义项配置表 -->
      <section class="hsy-right-main cf-main">
        <div class="hsy-tip-banner" style="margin: 0">
          <span>ℹ</span>
          <span>
            <strong>{{ currentEntity?.label || activeEntity }}</strong>：{{ currentEntity?.desc || '支持按业务需要扩展自定义属性，保存后在对应基础档案的新增/编辑表单和列表中即时生效。' }}
          </span>
        </div>

        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input v-model="keyword" clearable size="small" placeholder="搜索字段名称 / 编码" style="width: 220px" />
            <el-select v-model="statusFilter" size="small" style="width: 120px">
              <el-option label="全部状态" value="ALL" />
              <el-option label="已启用" value="ENABLED" />
              <el-option label="已停用" value="DISABLED" />
            </el-select>
          </div>
          <div class="hsy-toolbar-right">
            <el-button size="small" @click="goRelatedArchive">前往「{{ currentEntity?.label }}」档案查看效果 ↗</el-button>
            <el-button size="small" type="primary" @click="openCreate">+ 新增自定义项</el-button>
          </div>
        </div>

        <el-table :data="filteredFields" border stripe empty-text="当前档案尚未配置自定义项，点击右上角「+ 新增自定义项」开始扩展">
          <el-table-column type="index" label="序号" width="56" align="center" />
          <el-table-column prop="fieldLabel" label="自定义项名称" min-width="150">
            <template #default="{ row }">
              <strong>{{ row.fieldLabel }}</strong>
              <span v-if="row.required" class="req-tag">必填</span>
            </template>
          </el-table-column>
          <el-table-column prop="fieldKey" label="字段编码" width="150">
            <template #default="{ row }">
              <code class="key-code">{{ row.fieldKey }}</code>
            </template>
          </el-table-column>
          <el-table-column label="数据类型" width="160">
            <template #default="{ row }">
              <el-tag size="small" effect="plain">{{ typeLabel(row.dataType) }}</el-tag>
              <span v-if="row.dataType === 'ENUM' && row.enumTypeCode" class="enum-bind">
                → {{ enumNameOf(row.enumTypeCode) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column prop="defaultValue" label="默认值" width="120">
            <template #default="{ row }">{{ row.defaultValue || '—' }}</template>
          </el-table-column>
          <el-table-column label="列表显示" width="90" align="center">
            <template #default="{ row }">
              <el-switch
                :model-value="row.showInList"
                size="small"
                @change="(v: any) => quickToggle(row, { showInList: Boolean(v) })"
              />
            </template>
          </el-table-column>
          <el-table-column label="必填" width="76" align="center">
            <template #default="{ row }">
              <el-switch
                :model-value="row.required"
                size="small"
                @change="(v: any) => quickToggle(row, { required: Boolean(v) })"
              />
            </template>
          </el-table-column>
          <el-table-column label="状态" width="92" align="center">
            <template #default="{ row }">
              <el-switch
                :model-value="row.status === 'ENABLED'"
                size="small"
                @change="(v: any) => quickToggle(row, { status: v ? 'ENABLED' : 'DISABLED' })"
              />
            </template>
          </el-table-column>
          <el-table-column prop="sortOrder" label="排序" width="72" align="center" />
          <el-table-column label="操作" width="130" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="removeField(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <!-- 新增 / 编辑自定义项弹窗 -->
    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑档案自定义项' : `新增「${currentEntity?.label}」自定义项`" width="520px">
      <el-form label-width="104px" size="small">
        <el-form-item label="自定义项名称" required>
          <el-input v-model="form.fieldLabel" placeholder="如：商品产地 / 保质期天数 / 客户来源渠道" />
        </el-form-item>
        <el-form-item label="字段编码">
          <el-input
            v-model="form.fieldKey"
            :disabled="Boolean(editingId)"
            placeholder="留空自动生成，如 cf_origin_place"
          />
        </el-form-item>
        <el-form-item label="数据类型" required>
          <el-select v-model="form.dataType" style="width: 100%">
            <el-option label="单行文本 (TEXT)" value="TEXT" />
            <el-option label="数字 / 金额 (DECIMAL)" value="DECIMAL" />
            <el-option label="日期 (DATE)" value="DATE" />
            <el-option label="下拉枚举 (ENUM · 联动枚举档案)" value="ENUM" />
            <el-option label="开关 (BOOLEAN)" value="BOOLEAN" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.dataType === 'ENUM'" label="绑定枚举档案" required>
          <el-select v-model="form.enumTypeCode" filterable placeholder="选择系统管理→枚举档案" style="width: 100%">
            <el-option v-for="eg in enumGroups" :key="eg.typeCode" :label="`${eg.typeName} (${eg.typeCode})`" :value="eg.typeCode" />
          </el-select>
        </el-form-item>
        <el-form-item label="默认值">
          <el-input v-model="form.defaultValue" placeholder="选填，日期类型支持 {TODAY}" />
        </el-form-item>
        <el-form-item label="输入提示文案">
          <el-input v-model="form.placeholder" placeholder="选填，显示在表单输入框占位提示中" />
        </el-form-item>
        <el-form-item label="表单与列表规则">
          <div class="switch-row">
            <el-checkbox v-model="form.required">录档案必填</el-checkbox>
            <el-checkbox v-model="form.showInList">在档案列表显示列</el-checkbox>
            <el-checkbox v-model="form.searchable">支持筛选检索</el-checkbox>
          </div>
        </el-form-item>
        <el-form-item label="显示排序">
          <el-input-number v-model="form.sortOrder" :min="1" :max="999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button size="small" @click="dialogVisible = false">取消</el-button>
        <el-button size="small" type="primary" :loading="saving" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'
import { invalidateCustomFields, type CustomFieldDef } from '../../composables/useCustomFields'

defineOptions({ name: 'CustomFieldsView' })

interface EntityCatalogItem {
  entityType: string
  label: string
  desc: string
  usedCount: number
  maxCount: number
}

const route = useRoute()
const router = useRouter()

const loading = ref(false)
const saving = ref(false)
const maxPerEntity = ref(60)
const entities = ref<EntityCatalogItem[]>([])
const activeEntity = ref('SKU')
const fields = ref<CustomFieldDef[]>([])
const enumGroups = ref<Array<{ typeCode: string; typeName: string }>>([])

const keyword = ref('')
const statusFilter = ref<'ALL' | 'ENABLED' | 'DISABLED'>('ALL')

const dialogVisible = ref(false)
const editingId = ref<string | null>(null)
const form = reactive({
  fieldLabel: '',
  fieldKey: '',
  dataType: 'TEXT' as CustomFieldDef['dataType'],
  enumTypeCode: '',
  defaultValue: '',
  placeholder: '',
  required: false,
  showInList: true,
  searchable: false,
  sortOrder: 10
})

const currentEntity = computed(() => entities.value.find((e) => e.entityType === activeEntity.value))

const filteredFields = computed(() => {
  const kw = keyword.value.trim().toLowerCase()
  return fields.value.filter((f) => {
    if (statusFilter.value !== 'ALL' && f.status !== statusFilter.value) return false
    if (!kw) return true
    return f.fieldLabel.toLowerCase().includes(kw) || f.fieldKey.toLowerCase().includes(kw)
  })
})

function typeLabel(t: string) {
  return ({ TEXT: '文本', DECIMAL: '数值', DATE: '日期', ENUM: '下拉枚举', BOOLEAN: '开关' } as Record<string, string>)[t] || t
}

function enumNameOf(code: string) {
  return enumGroups.value.find((g) => g.typeCode === code)?.typeName || code
}

function goRelatedArchive() {
  const map: Record<string, string> = {
    SKU: '/base/skus',
    CUSTOMER: '/base/customers',
    SUPPLIER: '/base/suppliers',
    WAREHOUSE: '/base/warehouses',
    EMPLOYEE: '/base/employees',
    PROJECT: '/base/projects'
  }
  router.push(map[activeEntity.value] || '/base/skus')
}

async function loadCatalogAndEnums() {
  const [catRes, enumRes] = await Promise.all([
    http.get<ApiResponse<{ entities: EntityCatalogItem[]; maxPerEntity: number }>>('/system/custom-fields/catalog'),
    http.get<ApiResponse<Array<{ typeCode: string; typeName: string }>>>('/system/enums')
  ])
  entities.value = catRes.data.data?.entities || []
  maxPerEntity.value = catRes.data.data?.maxPerEntity || 60
  enumGroups.value = enumRes.data.data || []
}

async function loadFields() {
  loading.value = true
  try {
    const res = await http.get<ApiResponse<CustomFieldDef[]>>('/system/custom-fields', {
      params: { entityType: activeEntity.value }
    })
    fields.value = res.data.data || []
  } finally {
    loading.value = false
  }
}

async function selectEntity(entityType: string) {
  activeEntity.value = entityType
  await loadFields()
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    fieldLabel: '',
    fieldKey: '',
    dataType: 'TEXT',
    enumTypeCode: '',
    defaultValue: '',
    placeholder: '',
    required: false,
    showInList: true,
    searchable: false,
    sortOrder: (fields.value.length + 1) * 10
  })
  dialogVisible.value = true
}

function openEdit(row: CustomFieldDef) {
  editingId.value = row.id
  Object.assign(form, {
    fieldLabel: row.fieldLabel,
    fieldKey: row.fieldKey,
    dataType: row.dataType,
    enumTypeCode: row.enumTypeCode || '',
    defaultValue: row.defaultValue || '',
    placeholder: row.placeholder || '',
    required: row.required,
    showInList: row.showInList,
    searchable: row.searchable,
    sortOrder: row.sortOrder
  })
  dialogVisible.value = true
}

async function submitForm() {
  if (!form.fieldLabel.trim()) return ElMessage.warning('请填写自定义项名称')
  if (form.dataType === 'ENUM' && !form.enumTypeCode) return ElMessage.warning('请选择关联的枚举档案')

  saving.value = true
  try {
    if (editingId.value) {
      await http.put(`/system/custom-fields/${editingId.value}`, {
        fieldLabel: form.fieldLabel,
        dataType: form.dataType,
        enumTypeCode: form.dataType === 'ENUM' ? form.enumTypeCode : null,
        defaultValue: form.defaultValue,
        placeholder: form.placeholder,
        required: form.required,
        showInList: form.showInList,
        searchable: form.searchable,
        sortOrder: form.sortOrder
      })
      ElMessage.success('档案自定义项已更新')
    } else {
      await http.post('/system/custom-fields', {
        entityType: activeEntity.value,
        fieldKey: form.fieldKey || undefined,
        fieldLabel: form.fieldLabel,
        dataType: form.dataType,
        enumTypeCode: form.dataType === 'ENUM' ? form.enumTypeCode : undefined,
        defaultValue: form.defaultValue || undefined,
        placeholder: form.placeholder || undefined,
        required: form.required,
        showInList: form.showInList,
        searchable: form.searchable,
        sortOrder: form.sortOrder
      })
      ElMessage.success('档案自定义项已新增，对应档案表单已即时生效')
    }
    dialogVisible.value = false
    invalidateCustomFields(activeEntity.value)
    await Promise.all([loadCatalogAndEnums(), loadFields()])
  } finally {
    saving.value = false
  }
}

async function quickToggle(row: CustomFieldDef, patch: Partial<CustomFieldDef>) {
  await http.put(`/system/custom-fields/${row.id}`, patch)
  Object.assign(row, patch)
  invalidateCustomFields(activeEntity.value)
  ElMessage.success('设置已保存')
}

async function removeField(row: CustomFieldDef) {
  await ElMessageBox.confirm(`确认删除「${row.fieldLabel}」？删除后将不再在档案表单显示。`, '删除自定义项', {
    type: 'warning'
  })
  await http.delete(`/system/custom-fields/${row.id}`)
  invalidateCustomFields(activeEntity.value)
  ElMessage.success('已删除')
  await Promise.all([loadCatalogAndEnums(), loadFields()])
}

onMounted(async () => {
  const q = String(route.query.entityType || '').toUpperCase()
  if (q) activeEntity.value = q
  await loadCatalogAndEnums()
  await loadFields()
})
</script>

<style scoped>
.cf-tree {
  width: 210px;
}
.tree-head-tip {
  font-size: 12px;
  font-weight: 700;
  color: #6b7280;
  padding: 4px 10px 8px;
}
.cnt {
  font-size: 11px;
  color: #64748b;
  background: #f1f5f9;
  padding: 1px 6px;
  border-radius: 10px;
}
.quota-pill {
  font-size: 12.5px;
  color: #475569;
  background: #f1f5f9;
  padding: 4px 10px;
  border-radius: 4px;
}
.quota-pill strong {
  color: #1890ff;
}
.cf-main {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.req-tag {
  margin-left: 6px;
  font-size: 11px;
  color: #ef4444;
  background: #fef2f2;
  padding: 1px 5px;
  border-radius: 3px;
}
.key-code {
  font-size: 12px;
  color: #0f766e;
  background: #f0fdfa;
  padding: 1px 6px;
  border-radius: 4px;
}
.enum-bind {
  margin-left: 6px;
  font-size: 11.5px;
  color: #64748b;
}
.switch-row {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
}
</style>
