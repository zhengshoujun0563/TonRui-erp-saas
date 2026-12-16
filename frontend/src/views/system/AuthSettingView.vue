<template>
  <div class="hsy-page" v-loading="loading">
    <div class="hsy-page-header">
      <div class="hsy-page-title">
        <span>权限设置</span>
      </div>
      <div class="hsy-toolbar-right">
        <el-button v-if="activeTab === 'member'" type="primary" @click="openCreateMember">新增用户并授权</el-button>
        <el-button v-else type="primary" @click="openCreateRole">新增角色</el-button>
      </div>
    </div>

    <div class="auth-tabs-wrap">
      <el-tabs v-model="activeTab">
        <!-- 页签 1：用户管理（1:1 对齐好生意） -->
        <el-tab-pane label="用户管理" name="member">
          <div class="user-top-bar">
            <div class="hsy-toolbar-left">
              <el-input
                v-model="memberKeyword"
                clearable
                size="small"
                placeholder="搜索用户名称/手机号"
                style="width: 240px"
              />
              <span class="seat-tip">
                可授权用户数：<strong>{{ seatInfo.remainingSeats }}</strong> / {{ seatInfo.maxSeats }} 席
              </span>
              <span class="emp-guide">
                请您去
                <el-button link type="primary" @click="router.push('/base/employees')">部门员工</el-button>
                ，授权员工加入企业
              </span>
            </div>
          </div>

          <el-table :data="filteredMembers" border stripe>
            <el-table-column type="index" label="序号" width="60" align="center" />
            <el-table-column label="头像" width="70" align="center">
              <template #default="{ row }">
                <div class="hsy-avatar">{{ (row.displayName || '用').slice(-2) }}</div>
              </template>
            </el-table-column>
            <el-table-column label="名称/编码" min-width="150">
              <template #default="{ row }">
                <div class="cell-main">{{ row.displayName }}</div>
                <div class="cell-sub">{{ row.username }}</div>
              </template>
            </el-table-column>
            <el-table-column prop="mobile" label="登录账号" width="140">
              <template #default="{ row }">{{ row.mobile || row.username }}</template>
            </el-table-column>
            <el-table-column label="职位/部门" width="130">
              <template #default="{ row }">{{ row.deptName || '总 部' }}</template>
            </el-table-column>
            <el-table-column label="用户类型" width="110" align="center">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ row.seatType === 'STANDARD' ? '标准用户' : '标准用户' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="角色" min-width="180">
              <template #default="{ row }">
                <el-tag v-for="rn in row.roleNames" :key="rn" size="small" style="margin-right: 4px">{{ rn }}</el-tag>
                <span v-if="!row.roleNames?.length" class="muted">未分配</span>
              </template>
            </el-table-column>
            <el-table-column label="用户授权" width="100" align="center">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'ACTIVE' ? 'success' : 'info'">
                  {{ row.status === 'ACTIVE' ? '已授权' : '已停用' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="openAssignDialog(row)">调整权限</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 页签 2：角色管理 -->
        <el-tab-pane label="角色管理" name="role">
          <div class="role-layout">
            <div class="role-list">
              <div
                v-for="r in roles"
                :key="r.id"
                class="role-item"
                :class="{ active: selectedRole?.id === r.id }"
                @click="selectRole(r)"
              >
                <div>
                  <div class="role-name">{{ r.roleName }}</div>
                  <div class="role-code">{{ r.roleCode }}</div>
                </div>
                <el-tag v-if="r.isImmutable" size="small" type="danger" effect="plain">内置锁定</el-tag>
                <el-tag v-else-if="r.isPreset" size="small" type="info" effect="plain">预置</el-tag>
              </div>
            </div>

            <div class="role-detail" v-if="selectedRole">
              <div class="detail-bar">
                <div>
                  <strong class="detail-title">{{ selectedRole.roleName }}</strong>
                  <span v-if="selectedRole.isImmutable" class="immutable-hint">（系统最高权限角色，不可修改）</span>
                </div>
                <el-button v-if="!selectedRole.isImmutable" type="primary" :loading="saving" @click="saveRole">
                  保存角色权限
                </el-button>
              </div>

              <div class="section-block">
                <div class="section-label">字段权限（敏感数据可见性，取消勾选将接口级自动脱敏）</div>
                <div class="field-perm-grid">
                  <el-checkbox
                    v-for="fp in FIELD_PERM_ITEMS"
                    :key="fp.key"
                    v-model="roleDraft.fieldPerms[fp.key]"
                    :disabled="selectedRole.isImmutable"
                  >
                    {{ fp.label }}
                  </el-checkbox>
                </div>
              </div>

              <div class="section-block">
                <div class="section-label">数据权限（仓库、部门、业务员、往来单位、单据同时生效；未保存过的维度默认全部）</div>
                <div v-for="def in SCOPE_DEFS" :key="def.resourceType" class="scope-row">
                  <span class="scope-name">{{ def.label }}</span>
                  <el-select v-model="roleDraft.scopes[def.resourceType].mode" :disabled="selectedRole.isImmutable" style="width: 180px">
                    <el-option v-for="mode in def.modes" :key="mode.value" :label="mode.label" :value="mode.value" />
                  </el-select>
                  <el-select
                    v-if="roleDraft.scopes[def.resourceType].mode === 'SPECIFIED'"
                    v-model="roleDraft.scopes[def.resourceType].targetIds"
                    multiple
                    filterable
                    collapse-tags
                    :disabled="selectedRole.isImmutable"
                    style="width: 360px"
                    placeholder="选择授权对象"
                  >
                    <el-option v-for="opt in scopeOptionsOf(def.resourceType)" :key="opt.id" :label="opt.label" :value="opt.id" />
                  </el-select>
                </div>
              </div>

              <div class="section-block">
                <div class="section-label">功能操作权限</div>
                <div v-for="(perms, modName) in groupedCatalog" :key="modName" class="perm-group">
                  <div class="perm-group-title">{{ modName }}</div>
                  <el-checkbox-group v-model="roleDraft.permCodes" :disabled="selectedRole.isImmutable">
                    <el-checkbox v-for="p in perms" :key="p.code" :value="p.code" class="perm-cb">
                      {{ p.label }}
                    </el-checkbox>
                  </el-checkbox-group>
                </div>
              </div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 新增角色弹窗 -->
    <el-dialog v-model="createRoleDialog" title="新增自定义角色" width="440px">
      <el-form :model="newRoleForm" label-width="90px">
        <el-form-item label="角色编码" required>
          <el-input v-model="newRoleForm.roleCode" placeholder="如：AUDITOR" />
        </el-form-item>
        <el-form-item label="角色名称" required>
          <el-input v-model="newRoleForm.roleName" placeholder="如：财务审核专员" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createRoleDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createRole">创建</el-button>
      </template>
    </el-dialog>

    <!-- 新增用户弹窗 -->
    <el-dialog v-model="createMemberDialog" title="新增企业用户并授权" width="500px">
      <el-form :model="newMemberForm" label-width="90px">
        <el-form-item label="登录账号" required>
          <el-input v-model="newMemberForm.username" placeholder="如：sales_demo" />
        </el-form-item>
        <el-form-item label="用户名称" required>
          <el-input v-model="newMemberForm.displayName" placeholder="如：业务专员" />
        </el-form-item>
        <el-form-item label="初始密码" required>
          <el-input v-model="newMemberForm.password" type="password" show-password placeholder="至少 8 位" />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input v-model="newMemberForm.mobile" />
        </el-form-item>
        <el-form-item label="授权角色" required>
          <el-select v-model="newMemberForm.roleIds" multiple style="width: 100%" placeholder="请选择角色">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createMemberDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="createMember">创建并授权</el-button>
      </template>
    </el-dialog>

    <!-- 调整用户权限弹窗 -->
    <el-dialog v-model="assignDialog" title="调整用户角色、数据权限与敏感字段" width="780px">
      <el-form :model="assignForm" label-width="96px">
        <el-form-item label="用户名称">
          <strong>{{ assignTarget?.displayName }}（{{ assignTarget?.username }}）</strong>
        </el-form-item>
        <el-form-item label="所属角色">
          <el-select v-model="assignForm.roleIds" multiple style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据权限">
          <div class="scope-col">
            <div v-for="def in SCOPE_DEFS" :key="def.resourceType" class="scope-row">
              <el-checkbox v-model="assignForm.scopes[def.resourceType].inherit">跟随角色</el-checkbox>
              <span class="scope-name">{{ def.label }}</span>
              <el-select
                v-model="assignForm.scopes[def.resourceType].mode"
                :disabled="assignForm.scopes[def.resourceType].inherit"
                style="width: 160px"
              >
                <el-option v-for="mode in def.modes" :key="mode.value" :label="mode.label" :value="mode.value" />
              </el-select>
              <el-select
                v-if="!assignForm.scopes[def.resourceType].inherit && assignForm.scopes[def.resourceType].mode === 'SPECIFIED'"
                v-model="assignForm.scopes[def.resourceType].targetIds"
                multiple
                filterable
                collapse-tags
                style="width: 280px"
                placeholder="选择授权对象"
              >
                <el-option v-for="opt in scopeOptionsOf(def.resourceType)" :key="opt.id" :label="opt.label" :value="opt.id" />
              </el-select>
            </div>
          </div>
        </el-form-item>
        <el-form-item label="字段权限覆盖">
          <div class="field-perm-col">
            <el-checkbox v-for="fp in FIELD_PERM_ITEMS" :key="fp.key" v-model="assignForm.fieldPerms[fp.key]">
              {{ fp.label }}
            </el-checkbox>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveMemberAssign">保存授权</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../../api/http'

defineOptions({ name: 'AuthSettingView' })

const router = useRouter()

const FIELD_PERM_ITEMS = [
  { key: 'PURCHASE_PRICE', label: '查看参考进价/采购价' },
  { key: 'INVENTORY_COST', label: '查看库存成本/加权单价' },
  { key: 'GROSS_PROFIT', label: '查看毛利/毛利率' },
  { key: 'CONTACT_MOBILE', label: '查看客户/供应商明文手机号' }
]

const SCOPE_DEFS = [
  { resourceType: 'WAREHOUSE', label: '仓库', modes: [{ value: 'ALL', label: '全部仓库' }, { value: 'SPECIFIED', label: '指定仓库' }] },
  { resourceType: 'DEPARTMENT', label: '部门', modes: [{ value: 'ALL', label: '全部部门' }, { value: 'DEPT_ONLY', label: '仅本部门' }, { value: 'SPECIFIED', label: '指定部门' }] },
  { resourceType: 'SALESMAN', label: '业务员', modes: [{ value: 'ALL', label: '全部业务员' }, { value: 'SELF_ONLY', label: '仅本人' }, { value: 'DEPT_ONLY', label: '本部门' }, { value: 'SPECIFIED', label: '指定业务员' }] },
  { resourceType: 'PARTNER', label: '往来单位', modes: [{ value: 'ALL', label: '全部往来单位' }, { value: 'SELF_ONLY', label: '仅本人分管' }, { value: 'DEPT_ONLY', label: '本部门' }, { value: 'SPECIFIED', label: '指定往来单位' }] },
  { resourceType: 'DOCUMENT', label: '单据', modes: [{ value: 'ALL', label: '全部单据' }, { value: 'SELF_ONLY', label: '仅本人制单' }, { value: 'DEPT_ONLY', label: '本部门制单' }, { value: 'SPECIFIED', label: '指定制单人' }] }
]

type ScopeRow = { inherit: boolean; mode: string; targetIds: number[] }

function emptyScopes(inherit: boolean): Record<string, ScopeRow> {
  const scopes: Record<string, ScopeRow> = {}
  for (const def of SCOPE_DEFS) {
    scopes[def.resourceType] = { inherit, mode: 'ALL', targetIds: [] }
  }
  return scopes
}

const activeTab = ref('member')
const loading = ref(false)
const saving = ref(false)
const memberKeyword = ref('')
const roles = ref<any[]>([])
const members = ref<any[]>([])
const seatInfo = reactive({ maxSeats: 5, usedSeats: 0, remainingSeats: 5 })
const catalog = ref<Array<{ module: string; code: string; label: string }>>([])
const selectedRole = ref<any | null>(null)

const roleDraft = reactive({
  permCodes: [] as string[],
  fieldPerms: {
    PURCHASE_PRICE: false,
    INVENTORY_COST: false,
    GROSS_PROFIT: false,
    CONTACT_MOBILE: false
  } as Record<string, boolean>,
  scopes: emptyScopes(false)
})
const roleScopeOrigin = ref<any[]>([])

const createRoleDialog = ref(false)
const newRoleForm = reactive({ roleCode: '', roleName: '' })

const createMemberDialog = ref(false)
const newMemberForm = reactive({ username: '', displayName: '', password: '', mobile: '', roleIds: [] as number[] })

const assignDialog = ref(false)
const assignTarget = ref<any | null>(null)
const assignForm = reactive({
  roleIds: [] as number[],
  fieldPerms: {
    PURCHASE_PRICE: true,
    INVENTORY_COST: true,
    GROSS_PROFIT: true,
    CONTACT_MOBILE: true
  } as Record<string, boolean>,
  scopes: emptyScopes(true)
})
const memberScopeOrigin = ref<any[]>([])
const scopeLookups = reactive({
  warehouses: [] as Array<{ id: number; label: string }>,
  departments: [] as Array<{ id: number; label: string }>,
  employees: [] as Array<{ id: number; label: string }>,
  partners: [] as Array<{ id: number; label: string }>,
  members: [] as Array<{ id: number; label: string }>
})

const filteredMembers = computed(() => {
  const kw = memberKeyword.value.trim().toLowerCase()
  if (!kw) return members.value
  return members.value.filter(
    (m) =>
      String(m.displayName || '').toLowerCase().includes(kw) ||
      String(m.username || '').toLowerCase().includes(kw) ||
      String(m.mobile || '').toLowerCase().includes(kw)
  )
})

const groupedCatalog = computed(() => {
  const map: Record<string, Array<{ code: string; label: string }>> = {}
  for (const item of catalog.value) {
    const mod = item.module || '其他'
    if (!map[mod]) map[mod] = []
    map[mod].push(item)
  }
  return map
})

function scopeOptionsOf(resourceType: string) {
  if (resourceType === 'WAREHOUSE') return scopeLookups.warehouses
  if (resourceType === 'DEPARTMENT') return scopeLookups.departments
  if (resourceType === 'SALESMAN') return scopeLookups.employees
  if (resourceType === 'PARTNER') return scopeLookups.partners
  return scopeLookups.members
}

function fillScopes(target: Record<string, ScopeRow>, rows: any[] | undefined, inheritDefault: boolean) {
  const next = emptyScopes(inheritDefault)
  for (const row of rows || []) {
    if (!next[row.resourceType]) continue
    next[row.resourceType] = {
      inherit: false,
      mode: row.scopeMode || 'ALL',
      targetIds: Array.isArray(row.targetIds) ? [...row.targetIds] : []
    }
  }
  for (const def of SCOPE_DEFS) {
    target[def.resourceType] = next[def.resourceType]
  }
}

function scopesPayload(scopes: Record<string, ScopeRow>, origin: any[], keepInherit: boolean) {
  return SCOPE_DEFS.filter((def) => !(keepInherit && scopes[def.resourceType].inherit)).map((def) => {
    const row = scopes[def.resourceType]
    const known = new Set(scopeOptionsOf(def.resourceType).map((opt) => opt.id))
    const originIds = (origin.find((item) => item.resourceType === def.resourceType)?.targetIds || []) as number[]
    const targetIds = [...row.targetIds]
    if (row.mode === 'SPECIFIED') {
      for (const id of originIds) {
        if (!known.has(id) && !targetIds.includes(id)) targetIds.push(id)
      }
    }
    return {
      resourceType: def.resourceType,
      scopeMode: row.mode,
      targetIds: row.mode === 'SPECIFIED' ? targetIds : []
    }
  })
}

function selectRole(role: any) {
  selectedRole.value = role
  roleDraft.permCodes = [...(role.permCodes || [])]
  for (const fp of FIELD_PERM_ITEMS) {
    roleDraft.fieldPerms[fp.key] = Boolean(role.fieldPerms?.[fp.key])
  }
  roleScopeOrigin.value = role.dataScopes || []
  fillScopes(roleDraft.scopes, role.dataScopes, false)
}

async function loadAll() {
  loading.value = true
  try {
    const [catRes, roleRes, memRes] = await Promise.all([
      http.get<ApiResponse<any[]>>('/system/permissions/catalog'),
      http.get<ApiResponse<any[]>>('/system/roles'),
      http.get<ApiResponse<any>>('/system/members')
    ])
    catalog.value = catRes.data.data || []
    roles.value = roleRes.data.data || []
    const md = memRes.data.data || {}
    members.value = md.items || []
    scopeLookups.members = members.value.map((m) => ({
      id: m.memberId,
      label: `${m.displayName || m.username}（${m.username}）`
    }))
    seatInfo.maxSeats = md.maxSeats ?? 5
    seatInfo.usedSeats = md.usedSeats ?? members.value.length
    seatInfo.remainingSeats = md.remainingSeats ?? Math.max(0, seatInfo.maxSeats - seatInfo.usedSeats)
    if (roles.value.length > 0) {
      const keep = roles.value.find((r) => r.id === selectedRole.value?.id) || roles.value[0]
      selectRole(keep)
    }
  } finally {
    loading.value = false
  }
}

async function saveRole() {
  if (!selectedRole.value) return
  saving.value = true
  try {
    await http.put(`/system/roles/${selectedRole.value.id}`, {
      roleName: selectedRole.value.roleName,
      permCodes: roleDraft.permCodes,
      fieldPerms: roleDraft.fieldPerms,
      dataScopes: scopesPayload(roleDraft.scopes, roleScopeOrigin.value, false)
    })
    ElMessage.success('角色权限已更新并立即生效')
    await loadAll()
  } finally {
    saving.value = false
  }
}

function openCreateRole() {
  newRoleForm.roleCode = ''
  newRoleForm.roleName = ''
  createRoleDialog.value = true
}

async function createRole() {
  if (!newRoleForm.roleCode.trim() || !newRoleForm.roleName.trim()) {
    return ElMessage.warning('请填写角色编码与名称')
  }
  saving.value = true
  try {
    await http.post('/system/roles', {
      roleCode: newRoleForm.roleCode,
      roleName: newRoleForm.roleName,
      permCodes: ['master:sku:view'],
      fieldPerms: {}
    })
    ElMessage.success('自定义角色已创建')
    createRoleDialog.value = false
    await loadAll()
  } finally {
    saving.value = false
  }
}

function openCreateMember() {
  Object.assign(newMemberForm, { username: '', displayName: '', password: '', mobile: '', roleIds: [] })
  createMemberDialog.value = true
}

async function createMember() {
  if (!newMemberForm.username.trim() || !newMemberForm.displayName.trim() || !newMemberForm.password) {
    return ElMessage.warning('请填写完整账号、姓名与初始密码')
  }
  saving.value = true
  try {
    await http.post('/system/members', newMemberForm)
    ElMessage.success('企业用户已创建并授权')
    createMemberDialog.value = false
    await loadAll()
  } finally {
    saving.value = false
  }
}

function openAssignDialog(row: any) {
  assignTarget.value = row
  assignForm.roleIds = [...(row.roleIds || [])]
  memberScopeOrigin.value = row.dataScopes || []
  fillScopes(assignForm.scopes, row.dataScopes, true)
  assignDialog.value = true
}

async function saveMemberAssign() {
  if (!assignTarget.value) return
  saving.value = true
  try {
    await http.put(`/system/members/${assignTarget.value.memberId}/roles`, {
      roleIds: assignForm.roleIds,
      dataScopes: scopesPayload(assignForm.scopes, memberScopeOrigin.value, true),
      fieldPerms: assignForm.fieldPerms
    })
    ElMessage.success('用户授权已更新')
    assignDialog.value = false
    await loadAll()
  } finally {
    saving.value = false
  }
}

async function loadScopeOptions() {
  const safe = async (url: string, params?: Record<string, unknown>) => {
    try {
      const { data } = await http.get<ApiResponse<any>>(url, { params })
      return data.data
    } catch {
      return null
    }
  }
  const [warehouses, departments, employees, partners] = await Promise.all([
    safe('/warehouses', { includeDisabled: true }),
    safe('/departments'),
    safe('/employees'),
    safe('/partners', { page: 1, size: 500 })
  ])
  scopeLookups.warehouses = (warehouses || []).map((row: any) => ({ id: row.id, label: `${row.warehouseCode || ''} ${row.warehouseName || ''}`.trim() }))
  scopeLookups.departments = (departments || []).map((row: any) => ({ id: row.id, label: `${row.deptCode || ''} ${row.deptName || ''}`.trim() }))
  scopeLookups.employees = (employees || []).map((row: any) => ({ id: row.id, label: `${row.empCode || ''} ${row.empName || ''}`.trim() }))
  scopeLookups.partners = (partners?.items || []).map((row: any) => ({ id: row.id, label: `${row.partnerCode || ''} ${row.partnerName || ''}`.trim() }))
}

onMounted(() => {
  loadAll()
  loadScopeOptions()
})
</script>

<style scoped>
.auth-tabs-wrap { flex: 1; padding: 10px 18px 18px; overflow-y: auto; }
.user-top-bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; }
.seat-tip { font-size: 13px; color: #374151; margin-left: 8px; }
.emp-guide { font-size: 12.5px; color: #6b7280; margin-left: 8px; }
.hsy-avatar {
  width: 30px; height: 30px; border-radius: 50%; margin: 0 auto;
  background: #1a8cff; color: #fff; font-size: 11px; font-weight: 700;
  display: flex; align-items: center; justify-content: center;
}
.cell-main { font-weight: 600; color: #1f2937; }
.cell-sub { font-size: 11.5px; color: #8c95a6; }
.role-layout { display: grid; grid-template-columns: 220px 1fr; gap: 18px; align-items: start; }
.role-list { border-right: 1px solid #edf1f7; padding-right: 12px; }
.role-item {
  display: flex; justify-content: space-between; align-items: center;
  padding: 9px 12px; border-radius: 6px; cursor: pointer; margin-bottom: 4px;
}
.role-item:hover { background: #f0f7ff; }
.role-item.active { background: #edf6ff; color: #1a8cff; }
.role-name { font-size: 13.5px; font-weight: 600; }
.role-code { font-size: 11px; color: #8c95a6; }
.detail-bar {
  display: flex; justify-content: space-between; align-items: center;
  padding-bottom: 12px; margin-bottom: 14px; border-bottom: 1px solid #edf1f7;
}
.detail-title { font-size: 15px; color: #1f2937; }
.immutable-hint { font-size: 12px; color: #ef4444; }
.section-block { margin-bottom: 18px; }
.section-label { font-size: 13px; font-weight: 700; color: #374151; margin-bottom: 10px; }
.field-perm-grid { display: flex; flex-wrap: wrap; gap: 14px; padding: 10px 14px; background: #f9fafc; border-radius: 6px; }
.field-perm-col { display: flex; flex-direction: column; gap: 6px; }
.scope-row { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
.scope-col { display: flex; flex-direction: column; width: 100%; }
.scope-name { width: 72px; flex: none; font-size: 13px; color: #374151; }
.perm-group { margin-bottom: 12px; padding: 10px 12px; border: 1px solid #edf1f7; border-radius: 6px; }
.perm-group-title { font-size: 12.5px; font-weight: 700; color: #4b5563; margin-bottom: 6px; }
.perm-cb { min-width: 190px; margin-right: 10px; }
.muted { color: #9ca3af; font-size: 12px; }
</style>
