<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">权限查询</div>
    </div>

    <!-- 1:1 复刻好生意权限查询 6 大页签 -->
    <div class="query-tabs-wrap">
      <el-tabs v-model="activeTab" @tab-change="onTabChange">
        <el-tab-pane label="用户功能权限" name="USER_FUNC" />
        <el-tab-pane label="角色功能权限" name="ROLE_FUNC" />
        <el-tab-pane label="用户数据权限" name="USER_DATA" />
        <el-tab-pane label="角色数据权限" name="ROLE_DATA" />
        <el-tab-pane label="用户字段权限" name="USER_FIELD" />
        <el-tab-pane label="角色字段权限" name="ROLE_FIELD" />
      </el-tabs>

      <!-- 5 项筛选条件栏 -->
      <div class="filter-bar">
        <el-select
          v-if="isUserTab"
          v-model="selectedMemberId"
          placeholder="用户名称"
          size="small"
          style="width: 190px"
          @change="runQuery"
        >
          <el-option
            v-for="m in members"
            :key="m.memberId"
            :label="`${m.displayName}（${m.username}）`"
            :value="m.memberId"
          />
        </el-select>

        <el-select
          v-else
          v-model="selectedRoleId"
          placeholder="角色"
          size="small"
          style="width: 190px"
          @change="runQuery"
        >
          <el-option v-for="r in roles" :key="r.id" :label="`${r.roleName}（${r.roleCode}）`" :value="r.id" />
        </el-select>

        <el-select v-model="filterModule" clearable placeholder="功能模块" size="small" style="width: 150px">
          <el-option v-for="m in moduleOptions" :key="m" :label="m" :value="m" />
        </el-select>

        <el-input v-model="filterKeyword" clearable placeholder="功能列表 / 操作权限" size="small" style="width: 200px" />

        <el-button type="primary" size="small" @click="runQuery">查询</el-button>
      </div>

      <!-- 结果矩阵表格（1:1 对齐好生意列头） -->
      <el-table v-if="activeTab.endsWith('_FUNC')" :data="funcRows" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column v-if="isUserTab" label="头像" width="68" align="center">
          <template #default="{ row }">
            <div class="hsy-avatar">{{ String(row.subjectName || '用').slice(-2) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="subjectName" :label="isUserTab ? '用户名称' : '角色名称'" width="150" />
        <el-table-column v-if="isUserTab" prop="userType" label="用户类型" width="100" align="center" />
        <el-table-column prop="roleText" label="角色" width="160" />
        <el-table-column prop="module" label="功能模块" width="130" />
        <el-table-column prop="pcEnabled" label="电脑端" width="85" align="center">
          <template #default><el-tag size="small" type="success" effect="plain">有权限</el-tag></template>
        </el-table-column>
        <el-table-column prop="mobileEnabled" label="移动端" width="85" align="center">
          <template #default><el-tag size="small" type="info" effect="plain">同步</el-tag></template>
        </el-table-column>
        <el-table-column prop="permLabel" label="操作权限" min-width="220">
          <template #default="{ row }">
            <span>{{ row.permLabel }}</span>
            <span class="perm-code">({{ row.permCode }})</span>
          </template>
        </el-table-column>
      </el-table>

      <el-table v-else-if="activeTab.endsWith('_FIELD')" :data="fieldRows" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="subjectName" :label="isUserTab ? '用户名称' : '角色名称'" width="180" />
        <el-table-column prop="fieldName" label="敏感字段名称" width="220" />
        <el-table-column prop="fieldKey" label="字段编码" width="180" />
        <el-table-column label="生效状态" width="140" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.visible ? 'success' : 'warning'">
              {{ row.visible ? '明文可见' : '隐藏 / 脱敏' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="控制说明" min-width="220" />
      </el-table>

      <el-table v-else :data="dataScopeRows" border stripe>
        <el-table-column type="index" label="序号" width="60" align="center" />
        <el-table-column prop="subjectName" :label="isUserTab ? '用户名称' : '角色名称'" width="180" />
        <el-table-column prop="scopeType" label="数据维度" width="160" />
        <el-table-column prop="scopeRule" label="授权范围" min-width="240" />
        <el-table-column prop="status" label="状态" width="100" align="center">
          <template #default><el-tag size="small" type="success">已生效</el-tag></template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'AuthQueryView' })

const FIELD_META: Record<string, { label: string; remark: string }> = {
  PURCHASE_PRICE: { label: '参考进价 / 采购价', remark: '控制商品档案与采购单据中的进价展示' },
  INVENTORY_COST: { label: '库存成本 / 加权单价', remark: '控制现存量与出入库成本单价/金额展示' },
  GROSS_PROFIT: { label: '毛利 / 毛利率', remark: '控制销售单据及经营报表中的毛利字段' },
  CONTACT_MOBILE: { label: '客户/供应商联系手机', remark: '取消可见时后端接口自动按 138****0001 脱敏' }
}

const activeTab = ref('USER_FUNC')
const loading = ref(false)
const members = ref<any[]>([])
const roles = ref<any[]>([])
const catalog = ref<Array<{ module: string; code: string; label: string }>>([])
const selectedMemberId = ref<number | null>(null)
const selectedRoleId = ref<number | null>(null)
const filterModule = ref('')
const filterKeyword = ref('')
const result = ref<any | null>(null)

const isUserTab = computed(() => activeTab.value.startsWith('USER_'))
const moduleOptions = computed(() => Array.from(new Set(catalog.value.map((c) => c.module || '其他'))))
const catalogByCode = computed(() => {
  const m: Record<string, { module: string; label: string }> = {}
  for (const c of catalog.value) m[c.code] = { module: c.module || '其他', label: c.label }
  return m
})

const currentSubjectName = computed(() => {
  if (isUserTab.value) {
    const m = members.value.find((x) => x.memberId === selectedMemberId.value)
    return m ? `${m.displayName}（${m.username}）` : '-'
  }
  const r = roles.value.find((x) => x.id === selectedRoleId.value)
  return r ? r.roleName : '-'
})

const funcRows = computed(() => {
  const codes: string[] = result.value?.permCodes || []
  const roleText = isUserTab.value ? (result.value?.roleCodes || []).join(' / ') || '-' : currentSubjectName.value
  const kw = filterKeyword.value.trim().toLowerCase()
  return codes
    .map((code) => {
      const meta = catalogByCode.value[code] || { module: '系统', label: code }
      return {
        subjectName: currentSubjectName.value,
        userType: '标准用户',
        roleText,
        module: meta.module,
        permCode: code,
        permLabel: meta.label
      }
    })
    .filter((row) => {
      if (filterModule.value && row.module !== filterModule.value) return false
      if (kw && !row.permLabel.toLowerCase().includes(kw) && !row.permCode.toLowerCase().includes(kw)) return false
      return true
    })
})

const fieldRows = computed(() => {
  const fp = result.value?.fieldPerms || {}
  return Object.entries(FIELD_META).map(([key, meta]) => ({
    subjectName: currentSubjectName.value,
    fieldKey: key,
    fieldName: meta.label,
    visible: Boolean(fp[key]),
    remark: meta.remark
  }))
})

const SCOPE_LABEL: Record<string, string> = {
  WAREHOUSE: '仓库',
  DEPARTMENT: '部门',
  SALESMAN: '业务员',
  PARTNER: '往来单位',
  DOCUMENT: '单据'
}
const MODE_LABEL: Record<string, string> = {
  ALL: '全部',
  SELF_ONLY: '仅本人',
  DEPT_ONLY: '本部门',
  SPECIFIED: '指定范围',
  UNION: '多角色并集（取更宽范围）'
}
const SOURCE_LABEL: Record<string, string> = {
  BOSS: '老板不受限',
  MEMBER: '个人覆盖优先',
  ROLE: '按角色规则',
  DEFAULT: '未配置，默认全部'
}

const dataScopeRows = computed(() => {
  const rows = result.value?.effectiveScopes || []
  if (!rows.length) {
    return [{ subjectName: currentSubjectName.value, scopeType: '数据权限', scopeRule: '未配置，默认全部' }]
  }
  return rows.map((row: any) => {
    const count = Array.isArray(row.targetIds) ? row.targetIds.length : 0
    const mode = MODE_LABEL[row.scopeMode] || row.scopeMode
    const extra = row.scopeMode === 'SPECIFIED' ? `（${count} 项）` : ''
    return {
      subjectName: currentSubjectName.value,
      scopeType: SCOPE_LABEL[row.resourceType] || row.resourceType,
      scopeRule: `${mode}${extra} · ${SOURCE_LABEL[row.source] || row.source}`
    }
  })
})

async function initData() {
  const [catRes, roleRes, memRes] = await Promise.all([
    http.get<ApiResponse<any[]>>('/system/permissions/catalog'),
    http.get<ApiResponse<any[]>>('/system/roles'),
    http.get<ApiResponse<any>>('/system/members')
  ])
  catalog.value = catRes.data.data || []
  roles.value = roleRes.data.data || []
  members.value = memRes.data.data?.items || []
  selectedMemberId.value = members.value[0]?.memberId ?? null
  selectedRoleId.value = roles.value[0]?.id ?? null
  await runQuery()
}

function onTabChange() {
  runQuery()
}

async function runQuery() {
  const dim = isUserTab.value ? 'MEMBER' : 'ROLE'
  const tid = isUserTab.value ? selectedMemberId.value : selectedRoleId.value
  if (!tid) return
  loading.value = true
  try {
    const { data } = await http.get<ApiResponse<any>>('/system/permissions/query', {
      params: { dimension: dim, targetId: tid }
    })
    result.value = data.data
  } finally {
    loading.value = false
  }
}

onMounted(initData)
</script>

<style scoped>
.query-tabs-wrap { flex: 1; padding: 10px 18px 18px; overflow-y: auto; }
.filter-bar { display: flex; flex-wrap: wrap; align-items: center; gap: 10px; margin-bottom: 12px; }
.hsy-avatar {
  width: 28px; height: 28px; border-radius: 50%; margin: 0 auto;
  background: #1a8cff; color: #fff; font-size: 11px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.perm-code { margin-left: 6px; font-size: 11.5px; color: #9ca3af; }
</style>
