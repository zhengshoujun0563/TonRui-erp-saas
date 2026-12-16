import { computed, onUnmounted, ref } from 'vue'
import { http, type ApiResponse } from '../api/http'

export interface DocTemplateField {
  id?: number
  section: 'HEADER' | 'BODY' | 'FOOTER'
  fieldKey: string
  baseLabel: string
  displayName: string
  printName?: string
  defaultValue?: string | null
  dataType: 'TEXT' | 'DECIMAL' | 'DATE' | 'ENUM' | 'REF' | 'BOOLEAN' | string
  enumTypeCode?: string | null
  refSource?: string | null
  parentFieldKey?: string | null
  helpTip?: string | null
  isCustom: boolean
  isCore: boolean
  isSystemReadonly: boolean
  visible: boolean
  required: boolean
  readonly: boolean
  colWidth?: number | null
  colSpan?: number | null
  fixedPos?: 'NONE' | 'LEFT' | 'RIGHT' | string | null
  showSum?: boolean
  sortOrder: number
}

export interface MemorySummaryConfig {
  rememberWarehouse: boolean
  rememberHandler: boolean
  rememberDept: boolean
  rememberAccount: boolean
  rememberSettlement: boolean
  rememberTaxRate: boolean
  showFooterSummary: boolean
  showQtySum: boolean
  showAmountSum: boolean
  showTaxAmountSum: boolean
}

export interface LayoutConfig {
  headerCols: 3 | 4
  footerCols: 3 | 4
  tableDensity: 'compact' | 'normal' | 'loose'
}

export interface DocTemplateData {
  id: number
  docType: string
  templateVersion: number
  memoryConfig: MemorySummaryConfig
  layoutConfig: LayoutConfig
  fields: DocTemplateField[]
}

export const DEFAULT_MEMORY_CONFIG: MemorySummaryConfig = {
  rememberWarehouse: true,
  rememberHandler: true,
  rememberDept: false,
  rememberAccount: true,
  rememberSettlement: true,
  rememberTaxRate: false,
  showFooterSummary: true,
  showQtySum: true,
  showAmountSum: true,
  showTaxAmountSum: true
}

export const DEFAULT_LAYOUT_CONFIG: LayoutConfig = {
  headerCols: 4,
  footerCols: 4,
  tableDensity: 'normal'
}

const templateCache = new Map<string, DocTemplateData>()
const listeners = new Map<string, Set<() => void>>()
let enumCache: Record<string, Array<{ itemCode: string; itemName: string; status: string }>> | null = null

export function parseJsonSafe<T>(raw: string | null | undefined, fallback: T): T {
  if (!raw) return { ...fallback }
  try {
    return { ...fallback, ...JSON.parse(raw) }
  } catch {
    return { ...fallback }
  }
}

export function invalidateDocTemplate(docType?: string) {
  if (docType) {
    templateCache.delete(docType)
    listeners.get(docType)?.forEach((fn) => fn())
  } else {
    templateCache.clear()
    listeners.forEach((set) => set.forEach((fn) => fn()))
  }
}

export async function fetchEnumMap(force = false) {
  if (enumCache && !force) return enumCache
  const { data } = await http.get<ApiResponse<any[]>>('/system/enums')
  const map: Record<string, Array<{ itemCode: string; itemName: string; status: string }>> = {}
  for (const g of data.data || []) {
    map[g.typeCode] = (g.items || []).filter((i: any) => i.status !== 'DISABLED')
  }
  enumCache = map
  return map
}

export function resolveTemplateDefault(raw: string | null | undefined, userDisplayName?: string): string {
  if (!raw) return ''
  const today = new Date().toISOString().slice(0, 10)
  return raw
    .replace(/\{TODAY\}/g, today)
    .replace(/\{CURRENT_USER\}/g, userDisplayName || '')
}

export function loadDocMemory(docType: string): Record<string, any> {
  try {
    const raw = localStorage.getItem(`syt_doc_mem_${docType}`)
    return raw ? JSON.parse(raw) : {}
  } catch {
    return {}
  }
}

export function saveDocMemory(docType: string, values: Record<string, any>) {
  try {
    localStorage.setItem(`syt_doc_mem_${docType}`, JSON.stringify(values))
  } catch {
    // ignore storage quota errors
  }
}

/**
 * 全系统业务单据 / 基本档案通用的单据模板消费 Composable。
 * 在系统管理「单据模板设置」中保存后，调用 invalidateDocTemplate(docType) 即可实时联动刷新所有打开中的表单。
 */
export function useDocTemplate(docType: string) {
  const loading = ref(false)
  const tpl = ref<DocTemplateData | null>(templateCache.get(docType) || null)
  const enumMap = ref<Record<string, Array<{ itemCode: string; itemName: string; status: string }>>>(enumCache || {})

  async function load(force = false) {
    if (!force && templateCache.has(docType)) {
      tpl.value = templateCache.get(docType)!
      enumMap.value = await fetchEnumMap()
      return tpl.value
    }
    loading.value = true
    try {
      const [{ data }, enums] = await Promise.all([
        http.get<ApiResponse<any>>(`/system/doc-templates/${docType}`),
        fetchEnumMap(force)
      ])
      const raw = data.data
      const parsed: DocTemplateData = {
        id: raw.id,
        docType: raw.docType,
        templateVersion: raw.templateVersion || 1,
        memoryConfig: parseJsonSafe(raw.memoryConfigJson, DEFAULT_MEMORY_CONFIG),
        layoutConfig: parseJsonSafe(raw.layoutConfigJson, DEFAULT_LAYOUT_CONFIG),
        fields: (raw.fields || []).map((f: any) => ({
          ...f,
          colSpan: f.colSpan || 1,
          fixedPos: f.fixedPos || 'NONE'
        }))
      }
      templateCache.set(docType, parsed)
      tpl.value = parsed
      enumMap.value = enums
      return parsed
    } finally {
      loading.value = false
    }
  }

  const onRefresh = () => {
    load(true)
  }
  if (!listeners.has(docType)) listeners.set(docType, new Set())
  listeners.get(docType)!.add(onRefresh)
  onUnmounted(() => {
    listeners.get(docType)?.delete(onRefresh)
  })

  const headerFields = computed(() =>
    (tpl.value?.fields || [])
      .filter((f) => f.section === 'HEADER' && f.visible)
      .sort((a, b) => a.sortOrder - b.sortOrder)
  )

  const bodyFields = computed(() =>
    (tpl.value?.fields || [])
      .filter((f) => f.section === 'BODY' && f.visible)
      .sort((a, b) => a.sortOrder - b.sortOrder)
  )

  const footerFields = computed(() =>
    (tpl.value?.fields || [])
      .filter((f) => f.section === 'FOOTER' && f.visible)
      .sort((a, b) => a.sortOrder - b.sortOrder)
  )

  const memoryConfig = computed(() => tpl.value?.memoryConfig || DEFAULT_MEMORY_CONFIG)
  const layoutConfig = computed(() => tpl.value?.layoutConfig || DEFAULT_LAYOUT_CONFIG)
  const templateVersion = computed(() => tpl.value?.templateVersion || 1)

  function getField(section: 'HEADER' | 'BODY' | 'FOOTER', fieldKey: string) {
    return tpl.value?.fields.find((f) => f.section === section && f.fieldKey === fieldKey)
  }

  function validateForm(headerObj: Record<string, any>, headerExt: Record<string, any>, lines: any[]): string | null {
    for (const f of headerFields.value) {
      if (!f.required || f.readonly) continue
      const val = f.isCustom ? headerExt[f.fieldKey] : headerObj[f.fieldKey]
      if (val === undefined || val === null || String(val).trim() === '') {
        return `请填写表头必录项「${f.displayName}」`
      }
    }
    for (let i = 0; i < lines.length; i++) {
      const row = lines[i]
      for (const f of bodyFields.value) {
        if (!f.required || f.readonly) continue
        const val = f.isCustom ? row.ext?.[f.fieldKey] : row[f.fieldKey]
        if (val === undefined || val === null || String(val).trim() === '') {
          return `第 ${i + 1} 行缺少必录项「${f.displayName}」`
        }
      }
    }
    return null
  }

  return {
    loading,
    tpl,
    enumMap,
    templateVersion,
    headerFields,
    bodyFields,
    footerFields,
    memoryConfig,
    layoutConfig,
    load,
    getField,
    validateForm
  }
}
