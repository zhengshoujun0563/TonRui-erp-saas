import { computed, onUnmounted, ref } from 'vue'
import { http, type ApiResponse } from '../api/http'
import type { DocTemplateField } from './useDocTemplate'

export interface EnumOption {
  itemCode: string
  itemName: string
}

export interface CustomFieldDef {
  id: string
  entityType: string
  fieldKey: string
  fieldLabel: string
  dataType: 'TEXT' | 'DECIMAL' | 'DATE' | 'ENUM' | 'BOOLEAN'
  enumTypeCode: string | null
  defaultValue: string | null
  required: boolean
  showInList: boolean
  searchable: boolean
  placeholder: string | null
  isUsed: boolean
  status: 'ENABLED' | 'DISABLED'
  sortOrder: number
}

const fieldCache = new Map<string, CustomFieldDef[]>()
let enumCache: Record<string, EnumOption[]> | null = null
const listeners = new Set<(entityType: string) => void>()

export function invalidateCustomFields(entityType?: string) {
  if (entityType) {
    fieldCache.delete(entityType.toUpperCase())
    listeners.forEach((fn) => fn(entityType.toUpperCase()))
  } else {
    fieldCache.clear()
    enumCache = null
    listeners.forEach((fn) => fn('*'))
  }
}

export function parseExtJson(raw: string | null | undefined): Record<string, any> {
  if (!raw) return {}
  try {
    const obj = JSON.parse(raw)
    return obj && typeof obj === 'object' ? obj : {}
  } catch {
    return {}
  }
}

export function stringifyExtJson(obj: Record<string, any>): string | undefined {
  const cleaned: Record<string, any> = {}
  for (const [k, v] of Object.entries(obj || {})) {
    if (v !== undefined && v !== null && String(v).trim() !== '') {
      cleaned[k] = v
    }
  }
  return Object.keys(cleaned).length > 0 ? JSON.stringify(cleaned) : undefined
}

/** 转为 DynamicFieldInput 兼容的字段契约 */
export function toDynamicField(cf: CustomFieldDef): DocTemplateField {
  return {
    section: 'HEADER',
    fieldKey: cf.fieldKey,
    baseLabel: cf.fieldLabel,
    displayName: cf.fieldLabel,
    printName: cf.fieldLabel,
    defaultValue: cf.defaultValue,
    dataType: cf.dataType,
    enumTypeCode: cf.enumTypeCode,
    refSource: null,
    parentFieldKey: null,
    helpTip: cf.placeholder,
    isCustom: true,
    isCore: false,
    isSystemReadonly: false,
    visible: true,
    required: cf.required,
    readonly: false,
    colWidth: 130,
    colSpan: 1,
    fixedPos: null,
    showSum: false,
    sortOrder: cf.sortOrder
  }
}

export function useCustomFields(entityType: string) {
  const norm = entityType.toUpperCase()
  const fields = ref<CustomFieldDef[]>([])
  const enumMap = ref<Record<string, EnumOption[]>>({})
  const loading = ref(false)

  const listFields = computed(() => fields.value.filter((f) => f.showInList))

  async function load(force = false) {
    loading.value = true
    try {
      if (!force && fieldCache.has(norm) && enumCache) {
        fields.value = fieldCache.get(norm)!
        enumMap.value = enumCache
        return
      }
      const [fRes, eRes] = await Promise.all([
        http.get<ApiResponse<CustomFieldDef[]>>('/system/custom-fields', {
          params: { entityType: norm, onlyEnabled: true }
        }),
        enumCache && !force
          ? Promise.resolve(null)
          : http.get<ApiResponse<Array<{ typeCode: string; items: EnumOption[] }>>>('/system/enums')
      ])
      fields.value = fRes.data.data || []
      fieldCache.set(norm, fields.value)
      if (eRes) {
        const map: Record<string, EnumOption[]> = {}
        for (const g of eRes.data.data || []) {
          map[g.typeCode] = (g.items || []).filter((it: any) => !it.status || it.status === 'ENABLED')
        }
        enumCache = map
      }
      enumMap.value = enumCache || {}
    } finally {
      loading.value = false
    }
  }

  function applyDefaults(target: Record<string, any>) {
    const today = new Date().toISOString().slice(0, 10)
    for (const f of fields.value) {
      if (target[f.fieldKey] !== undefined && target[f.fieldKey] !== null && target[f.fieldKey] !== '') continue
      if (f.defaultValue) {
        target[f.fieldKey] = f.defaultValue === '{TODAY}' ? today : f.defaultValue
      } else if (f.dataType === 'BOOLEAN') {
        target[f.fieldKey] = false
      }
    }
  }

  function validate(values: Record<string, any>): string | null {
    for (const f of fields.value) {
      if (!f.required) continue
      const v = values[f.fieldKey]
      if (v === undefined || v === null || String(v).trim() === '') {
        return `自定义项「${f.fieldLabel}」为必填项`
      }
    }
    return null
  }

  function formatCell(rowExtJson: string | null | undefined, cf: CustomFieldDef): string {
    const obj = parseExtJson(rowExtJson)
    const val = obj[cf.fieldKey]
    if (val === undefined || val === null || val === '') return '-'
    if (cf.dataType === 'BOOLEAN') return val ? '是' : '否'
    if (cf.dataType === 'ENUM' && cf.enumTypeCode) {
      const hit = (enumMap.value[cf.enumTypeCode] || []).find((op) => op.itemCode === String(val))
      return hit ? hit.itemName : String(val)
    }
    return String(val)
  }

  const onInvalidate = (changed: string) => {
    if (changed === '*' || changed === norm) {
      load(true)
    }
  }
  listeners.add(onInvalidate)
  onUnmounted(() => listeners.delete(onInvalidate))

  return {
    fields,
    listFields,
    enumMap,
    loading,
    load,
    applyDefaults,
    validate,
    formatCell
  }
}
