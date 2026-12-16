<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">枚举档案设置</div>
      <div class="hsy-toolbar-right">
        <el-button size="small" @click="openNewType">新建枚举档案</el-button>
        <el-button size="small" type="primary" @click="openNewItem">新增枚举值</el-button>
      </div>
    </div>

    <div class="hsy-split">
      <!-- 左侧档案名称树（系统预置 + 用户创建，1:1 复刻好生意） -->
      <aside class="hsy-left-tree enum-tree">
        <div class="tree-section-label">系统预置</div>
        <div
          v-for="g in presetGroups"
          :key="g.typeCode"
          class="hsy-tree-item"
          :class="{ active: activeType === g.typeCode }"
          @click="activeType = g.typeCode"
        >
          <span>{{ g.typeName }}</span>
          <span class="cnt">{{ g.items.length }}</span>
        </div>

        <div class="tree-section-label" style="margin-top: 10px">用户创建</div>
        <div v-if="customGroups.length === 0" class="empty-tip">暂无创建</div>
        <div
          v-for="g in customGroups"
          :key="g.typeCode"
          class="hsy-tree-item"
          :class="{ active: activeType === g.typeCode }"
          @click="activeType = g.typeCode"
        >
          <span>{{ g.typeName }}</span>
          <span class="cnt">{{ g.items.length }}</span>
        </div>
      </aside>

      <!-- 右侧枚举值表 -->
      <section class="hsy-right-main">
        <div class="hsy-toolbar" style="padding: 0">
          <div class="hsy-toolbar-left">
            <el-input v-model="keyword" clearable size="small" placeholder="搜索编码/名称" style="width: 220px" />
          </div>
          <div class="hsy-toolbar-right">
            <el-button size="small" type="primary" @click="openNewItem">新增枚举值</el-button>
          </div>
        </div>

        <div class="hsy-tip-banner" style="margin: 0">
          <span>ℹ</span>
          <span v-if="activeType === 'DOC_TYPE'">
            单据类型是系统预置的单据名册。蓝单是正向单据，红单是退货或冲减。编码写在对应模块里，用来对齐编码规则、审核设置、单据模板和过账。停用后不能再新建或过账，已经做过的单据还在。在这里新增的枚举值不会自动多出一种单据。
          </span>
          <span v-else>枚举值新增成功后，须按 “F5键” 刷新页面或重新登录才会生效。已关联单据或档案的枚举项仅支持停用，不可物理删除。</span>
        </div>

        <el-table :data="filteredItems" border stripe>
          <el-table-column type="index" label="序号" width="60" align="center" />
          <el-table-column prop="itemCode" label="编码" :width="activeType === 'DOC_TYPE' ? 220 : 160" />
          <el-table-column prop="itemName" label="枚举值名称" min-width="140" />
          <el-table-column v-if="activeType === 'DOC_TYPE'" prop="directionLabel" label="方向" width="80" align="center" />
          <el-table-column v-if="activeType === 'DOC_TYPE'" prop="usageNote" label="用途" min-width="320" />
          <el-table-column label="使用状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 'ENABLED' ? 'success' : 'info'">
                {{ row.status === 'ENABLED' ? '正常' : '已停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="160" align="center">
            <template #default="{ row }">
              <el-button link type="primary" @click="openEditItem(row)">修改</el-button>
              <el-button
                v-if="row.status === 'ENABLED'"
                link
                type="danger"
                @click="toggleStatus(row, 'DISABLED')"
              >
                停用
              </el-button>
              <el-button v-else link type="success" @click="toggleStatus(row, 'ENABLED')">启用</el-button>
            </template>
          </el-table-column>
        </el-table>
      </section>
    </div>

    <!-- 新建用户枚举分类弹窗 -->
    <el-dialog v-model="typeDialog" title="新建用户枚举档案" width="420px">
      <el-form :model="typeForm" label-width="90px">
        <el-form-item label="档案编码" required>
          <el-input v-model="typeForm.typeCode" placeholder="如：CUST_CHANNEL" />
        </el-form-item>
        <el-form-item label="档案名称" required>
          <el-input v-model="typeForm.typeName" placeholder="如：客户来源渠道" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="typeDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createType">确定</el-button>
      </template>
    </el-dialog>

    <!-- 新增/修改枚举值弹窗 -->
    <el-dialog v-model="itemDialog" :title="editingId ? '修改枚举值' : '新增枚举值'" width="420px">
      <el-form :model="itemForm" label-width="90px">
        <el-form-item label="枚举编码" required>
          <el-input v-model="itemForm.itemCode" :disabled="Boolean(editingId)" placeholder="如：VIP_GOLD" />
        </el-form-item>
        <el-form-item label="枚举名称" required>
          <el-input v-model="itemForm.itemName" placeholder="如：金牌客户" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="itemForm.sortOrder" :min="1" :max="999" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveItem">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'EnumsView' })

const loading = ref(false)
const saving = ref(false)
const groups = ref<any[]>([])
const activeType = ref('')
const keyword = ref('')

const typeDialog = ref(false)
const typeForm = reactive({ typeCode: '', typeName: '' })

const itemDialog = ref(false)
const editingId = ref<number | null>(null)
const itemForm = reactive({ itemCode: '', itemName: '', sortOrder: 10 })

const presetGroups = computed(() => groups.value.filter((g) => g.isPreset))
const customGroups = computed(() => groups.value.filter((g) => !g.isPreset))
const currentGroup = computed(() => groups.value.find((g) => g.typeCode === activeType.value))

const filteredItems = computed(() => {
  const list = currentGroup.value?.items || []
  const kw = keyword.value.trim().toLowerCase()
  if (!kw) return list
  return list.filter(
    (it: any) =>
      String(it.itemCode || '').toLowerCase().includes(kw) ||
      String(it.itemName || '').toLowerCase().includes(kw)
  )
})

async function load() {
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any[]>>('/system/enums')
    groups.value = data.data || []
    if (groups.value.length > 0 && !groups.value.some((g) => g.typeCode === activeType.value)) {
      activeType.value = groups.value[0].typeCode
    }
  } finally {
    loading.value = false
  }
}

function openNewType() {
  typeForm.typeCode = ''
  typeForm.typeName = ''
  typeDialog.value = true
}

async function createType() {
  if (!typeForm.typeCode.trim() || !typeForm.typeName.trim()) {
    return ElMessage.warning('请填写档案编码与名称')
  }
  saving.value = true
  try {
    await http.post('/system/enum-types', typeForm)
    ElMessage.success('自定义枚举档案已创建')
    typeDialog.value = false
    await load()
    activeType.value = typeForm.typeCode.trim().toUpperCase()
  } finally {
    saving.value = false
  }
}

function openNewItem() {
  editingId.value = null
  itemForm.itemCode = ''
  itemForm.itemName = ''
  itemForm.sortOrder = (currentGroup.value?.items?.length || 0) + 1
  itemDialog.value = true
}

function openEditItem(row: any) {
  editingId.value = row.id
  itemForm.itemCode = row.itemCode
  itemForm.itemName = row.itemName
  itemForm.sortOrder = row.sortOrder || 10
  itemDialog.value = true
}

async function saveItem() {
  if (!itemForm.itemName.trim() || (!editingId.value && !itemForm.itemCode.trim())) {
    return ElMessage.warning('请填写完整枚举编码和名称')
  }
  saving.value = true
  try {
    if (editingId.value) {
      await http.put(`/system/enums/${editingId.value}`, {
        itemName: itemForm.itemName,
        sortOrder: itemForm.sortOrder
      })
      ElMessage.success('枚举值已修改')
    } else {
      await http.post('/system/enums', {
        typeCode: activeType.value,
        itemCode: itemForm.itemCode,
        itemName: itemForm.itemName,
        sortOrder: itemForm.sortOrder
      })
      ElMessage.success('枚举值已新增')
    }
    itemDialog.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function toggleStatus(row: any, status: string) {
  await http.put(`/system/enums/${row.id}`, { status })
  ElMessage.success(status === 'ENABLED' ? '已重新启用' : '已停用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.enum-tree { overflow-y: auto; }
.tree-section-label { font-size: 12px; font-weight: 700; color: #8c95a6; padding: 4px 10px; }
.empty-tip { font-size: 12px; color: #9ca3af; padding: 6px 12px; }
.cnt { font-size: 11px; color: #9ca3af; }
</style>
