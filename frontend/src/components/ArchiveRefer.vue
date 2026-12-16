<template>
  <div ref="root" class="archive-refer">
    <el-input
      v-model="text"
      size="small"
      placeholder="请输入"
      clearable
      :disabled="disabled"
      @focus="onFocus"
      @input="onType"
      @clear="clearValue"
      @blur="onBlur"
    />
    <button type="button" class="more" :title="title" :disabled="disabled" @mousedown.prevent="openPicker">...</button>
    <Teleport to="body">
    <div v-if="dropOpen" class="drop" :style="dropStyle" @mousedown.prevent>
      <div class="drop-head">
        <span v-for="col in columns" :key="col.key">{{ col.label }}</span>
      </div>
      <div v-if="!shown.length" class="empty">无匹配{{ title }}</div>
      <button v-for="row in shown" :key="row.id" type="button" class="row" @click="pick(row)">
        <span v-for="col in columns" :key="col.key">{{ row[col.key] }}</span>
      </button>
      <button type="button" class="add" @click="openCreate">+ {{ addTitle }}</button>
    </div>
    </Teleport>

    <el-dialog v-model="pickerOpen" :title="title" width="760px" append-to-body @open="searchPicker">
      <div class="picker-bar">
        <el-input v-model="pickerKeyword" size="small" placeholder="搜索编码/名称/联系人/电话" clearable @input="searchPicker" />
        <el-button type="warning" size="small" @click="openCreate">+ {{ addTitle }}</el-button>
      </div>
      <el-table :data="pickerRows" border size="small" height="320" highlight-current-row @row-click="pending = $event" @row-dblclick="confirmRow">
        <el-table-column v-for="col in columns" :key="col.key" :prop="col.key" :label="col.label" min-width="120" />
      </el-table>
      <template #footer>
        <el-button @click="pickerOpen = false">取消</el-button>
        <el-button type="primary" :disabled="!pending" @click="confirmPending">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="createOpen" :title="addTitle" width="520px" append-to-body>
      <el-form :model="createForm" label-width="110px">
        <el-form-item
          v-for="field in createFields"
          v-show="!(field.key === codeKey && codeMode === 'MINIMAL')"
          :key="field.key"
          :label="field.label"
          :required="field.required"
        >
          <el-select v-if="field.type === 'select'" v-model="createForm[field.key]" style="width: 100%">
            <el-option v-for="opt in field.options || []" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
          <el-input
            v-else
            v-model="createForm[field.key]"
            :disabled="field.key === codeKey && codeMode !== 'MANUAL'"
            :placeholder="field.key === codeKey && codeMode === 'AUTO' ? '' : field.placeholder"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="create-footer">
          <button v-if="morePath" type="button" class="more-link" @click="openMore">录入更多信息</button>
          <span v-else></span>
          <div>
            <el-button @click="createOpen = false">取消</el-button>
            <el-button type="primary" :loading="creating" @click="createRow">保存</el-button>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { reserveArchiveNo } from '../api/docNo'

export interface ReferColumn { key: string; label: string }
export interface ReferField {
  key: string
  label: string
  required?: boolean
  placeholder?: string
  type?: 'text' | 'select'
  options?: { label: string; value: string }[]
  defaultValue?: string
}

const props = defineProps<{
  modelValue: string | null
  disabled?: boolean
  title: string
  addTitle: string
  fallback?: string
  morePath?: string
  codeType?: string
  codeKey?: string
  columns: ReferColumn[]
  searchKeys: string[]
  createFields: ReferField[]
  fetcher: (keyword: string) => Promise<any[]>
  creator: (form: Record<string, string>) => Promise<any>
  labelOf: (row: any) => string
}>()
const emit = defineEmits<{ 'update:modelValue': [string | null]; pick: [any]; created: [any] }>()
const router = useRouter()

const root = ref<HTMLElement>()
const text = ref('')
const keyword = ref('')
const dropOpen = ref(false)
const hits = ref<any[]>([])
const selected = ref<any | null>(null)
const pickerOpen = ref(false)
const pickerKeyword = ref('')
const pickerRows = ref<any[]>([])
const pending = ref<any | null>(null)
const createOpen = ref(false)
const creating = ref(false)
const codeMode = ref('AUTO')
const createForm = reactive<Record<string, string>>({})
const dropPos = ref({ top: '0px', left: '0px', width: '280px' })

const shown = computed(() => {
  const q = keyword.value.trim().toLowerCase()
  if (!q) return hits.value.slice(0, 20)
  return hits.value.filter((row) => props.searchKeys.some((key) => String(row[key] || '').toLowerCase().includes(q))).slice(0, 20)
})
const dropStyle = computed(() => ({ position: 'fixed', zIndex: 3000, top: dropPos.value.top, left: dropPos.value.left, width: dropPos.value.width }))

watch(() => props.modelValue, async (id) => {
  if (!id) {
    selected.value = null
    if (!dropOpen.value) text.value = props.fallback || ''
    return
  }
  if (selected.value?.id === id) {
    text.value = props.labelOf(selected.value)
    return
  }
  const found = [...hits.value, ...pickerRows.value].find((row) => row.id === id)
  if (found) {
    selected.value = found
    text.value = props.labelOf(found)
    return
  }
  const rows = await props.fetcher('')
  hits.value = rows
  const again = rows.find((row) => row.id === id)
  selected.value = again || null
  text.value = again ? props.labelOf(again) : (props.fallback || '')
}, { immediate: true })

watch(() => props.fallback, (value) => {
  if (!props.modelValue && !dropOpen.value) text.value = value || ''
})

function place() {
  const rect = root.value?.getBoundingClientRect()
  if (!rect) return
  dropPos.value = { top: `${rect.bottom + 2}px`, left: `${rect.left}px`, width: `${Math.max(rect.width, 280)}px` }
}
async function onFocus(evt: FocusEvent) {
  ;(evt.target as HTMLInputElement | null)?.select?.()
  keyword.value = ''
  place()
  dropOpen.value = true
  hits.value = await props.fetcher('')
}
function onType() {
  keyword.value = text.value
  place()
  dropOpen.value = true
  props.fetcher(text.value.trim()).then((rows) => { hits.value = rows }).catch(() => {})
}
function onBlur() {
  window.setTimeout(() => {
    dropOpen.value = false
    text.value = selected.value ? props.labelOf(selected.value) : (props.fallback || '')
    keyword.value = ''
  }, 160)
}
function pick(row: any) {
  selected.value = row
  text.value = props.labelOf(row)
  keyword.value = ''
  dropOpen.value = false
  emit('update:modelValue', row.id)
  emit('pick', row)
}
function clearValue() {
  selected.value = null
  text.value = ''
  keyword.value = ''
  emit('update:modelValue', null)
}
function openPicker() {
  dropOpen.value = false
  pending.value = selected.value
  pickerKeyword.value = ''
  pickerOpen.value = true
}
async function searchPicker() {
  pickerRows.value = await props.fetcher(pickerKeyword.value.trim())
}
function confirmRow(row: any) {
  pick(row)
  pickerOpen.value = false
}
function confirmPending() {
  if (!pending.value) return
  pick(pending.value)
  pickerOpen.value = false
}
function openMore() {
  if (!props.morePath) return
  sessionStorage.setItem('syt-archive-draft:' + props.morePath, JSON.stringify({ ...createForm }))
  createOpen.value = false
  pickerOpen.value = false
  dropOpen.value = false
  router.push(props.morePath)
}
async function openCreate() {
  for (const field of props.createFields) createForm[field.key] = field.defaultValue || ''
  codeMode.value = 'AUTO'
  dropOpen.value = false
  createOpen.value = true
  if (!props.codeType || !props.codeKey) return
  const reserved = await reserveArchiveNo(props.codeType, true)
  codeMode.value = reserved.codingMode || 'AUTO'
  if (codeMode.value === 'AUTO') createForm[props.codeKey] = reserved.code || reserved.docNo || ''
}
async function createRow() {
  for (const field of props.createFields) {
    if (field.required && !String(createForm[field.key] || '').trim()) {
      ElMessage.warning(`请输入${field.label}`)
      return
    }
  }
  creating.value = true
  try {
    const created = await props.creator({ ...createForm })
    hits.value = [created, ...hits.value.filter((row) => row.id !== created.id)]
    emit('created', created)
    pick(created)
    createOpen.value = false
    pickerOpen.value = false
    ElMessage.success(`${props.title}已保存`)
  } finally {
    creating.value = false
  }
}
</script>

<style scoped>
.archive-refer { position: relative; display: flex; align-items: center; min-width: 0; }
.archive-refer :deep(.el-input) { flex: 1; }
.more {
  margin-left: 4px; height: 24px; min-width: 28px; border: 1px solid #dcdfe6; border-radius: 4px;
  background: #fff; color: #667085; cursor: pointer;
}
.more:disabled { cursor: not-allowed; color: #c0c4cc; }
.drop { background: #fff; border: 1px solid #e5e7eb; box-shadow: 0 8px 24px rgba(15, 23, 42, 0.12); max-height: 280px; overflow: auto; }
.drop-head, .row { display: grid; grid-auto-flow: column; grid-auto-columns: 1fr; gap: 8px; width: 100%; text-align: left; }
.drop-head { padding: 6px 10px; color: #667085; background: #f8fafc; font-size: 12px; }
.row { border: 0; background: #fff; padding: 6px 10px; cursor: pointer; }
.row:hover { background: #fff7ed; }
.empty { padding: 10px; color: #98a2b3; }
.add { width: 100%; border: 0; border-top: 1px solid #eef2f6; background: #fff; color: #ea580c; text-align: left; padding: 8px 10px; cursor: pointer; }
.create-footer { display: flex; align-items: center; justify-content: space-between; width: 100%; }
.more-link { border: 0; background: transparent; color: #ea580c; cursor: pointer; padding: 0; }
.picker-bar { display: flex; gap: 8px; margin-bottom: 8px; }
.picker-bar .el-input { flex: 1; }
</style>
