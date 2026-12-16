<template>
  <el-date-picker
    v-if="field.dataType === 'DATE'"
    :model-value="modelValue"
    type="date"
    value-format="YYYY-MM-DD"
    :disabled="disabled || field.readonly"
    :placeholder="placeholder || `选择${field.displayName}`"
    :size="size"
    style="width: 100%"
    @update:model-value="$emit('update:modelValue', $event)"
  />
  <el-input-number
    v-else-if="field.dataType === 'DECIMAL'"
    :model-value="modelValue === '' || modelValue === null || modelValue === undefined ? undefined : Number(modelValue)"
    :disabled="disabled || field.readonly"
    :controls="false"
    :precision="2"
    :size="size"
    :placeholder="placeholder || `输入${field.displayName}`"
    style="width: 100%"
    @update:model-value="$emit('update:modelValue', $event)"
  />
  <el-switch
    v-else-if="field.dataType === 'BOOLEAN'"
    :model-value="Boolean(modelValue)"
    :disabled="disabled || field.readonly"
    :size="size"
    @update:model-value="$emit('update:modelValue', $event)"
  />
  <el-select
    v-else-if="field.dataType === 'ENUM'"
    :model-value="modelValue"
    clearable
    filterable
    :disabled="disabled || field.readonly"
    :placeholder="placeholder || `选择${field.displayName}`"
    :size="size"
    style="width: 100%"
    @update:model-value="$emit('update:modelValue', $event)"
  >
    <el-option
      v-for="op in enumOptions"
      :key="op.itemCode"
      :label="op.itemName"
      :value="op.itemCode"
    />
  </el-select>
  <el-input
    v-else
    :model-value="modelValue ?? ''"
    :disabled="disabled || field.readonly"
    :placeholder="placeholder || `请输入${field.displayName}`"
    :size="size"
    @update:model-value="$emit('update:modelValue', $event)"
  />
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { DocTemplateField } from '../composables/useDocTemplate'

const props = withDefaults(
  defineProps<{
    field: DocTemplateField
    modelValue: any
    enumMap?: Record<string, Array<{ itemCode: string; itemName: string }>>
    disabled?: boolean
    placeholder?: string
    size?: 'small' | 'default' | 'large'
  }>(),
  { size: 'default', disabled: false }
)

defineEmits<{ (e: 'update:modelValue', val: any): void }>()

const enumOptions = computed(() => {
  if (!props.field.enumTypeCode || !props.enumMap) return []
  return props.enumMap[props.field.enumTypeCode] || []
})
</script>
