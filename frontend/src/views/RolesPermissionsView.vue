<template>
  <div class="page-stack">
    <section class="syt-card main-card">
      <el-tabs v-model="activeTab">
        <!-- 1. 角色与权限矩阵 -->
        <el-tab-pane label="角色与四维权限" name="roles">
          <div class="bar">
            <span class="tip">预置 6 大岗位角色；「老板 BOSS」角色拥有全量最高权限且受不可篡改保护</span>
            <el-button type="primary" size="small" @click="openCreateRole">+ 新增自定义角色</el-button>
          </div>
          <el-table :data="roles">
            <el-table-column prop="roleCode" label="角色编码" width="140" />
            <el-table-column prop="roleName" label="角色名称" width="160" />
            <el-table-column label="权限数" width="110" align="center">
              <template #default="{ row }"><strong class="num">{{ (row.permCodes || []).length }} 项</strong></template>
            </el-table-column>
            <el-table-column label="敏感字段可视" min-width="260">
              <template #default="{ row }">
                <el-tag v-if="row.fieldPerms?.canViewPurchasePrice" size="small" style="margin-right: 6px">进价</el-tag>
                <el-tag v-if="row.fieldPerms?.canViewInventoryCost" size="small" type="success" style="margin-right: 6px">成本</el-tag>
                <el-tag v-if="row.fieldPerms?.canViewGrossProfit" size="small" type="warning" style="margin-right: 6px">毛利</el-tag>
                <el-tag v-if="row.fieldPerms?.canViewContactMobile" size="small" type="info">手机号</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="属性" width="110" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.isImmutable" type="danger" size="small">不可改</el-tag>
                <el-tag v-else-if="row.isPreset" type="primary" size="small">预置</el-tag>
                <el-tag v-else type="info" size="small">自定义</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" align="right">
              <template #default="{ row }">
                <el-button link type="primary" :disabled="row.isImmutable" @click="openEditRole(row)">授权</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 2. 企业成员与席位配额 -->
        <el-tab-pane label="成员席位与强踢" name="members">
          <div class="bar">
            <div class="seat-pills">
              <el-tag type="primary" effect="light">已用席位 {{ seatInfo.usedSeats }} / {{ seatInfo.maxSeats }}</el-tag>
              <el-tag type="success" effect="light">剩余可用 {{ seatInfo.remainingSeats }} 席</el-tag>
              <span class="tip">修改成员角色将自动吊销其在线会话，保障权限即时生效</span>
            </div>
            <el-button type="primary" size="small" @click="memberDlg = true">+ 新增企业成员</el-button>
          </div>
          <el-table :data="seatInfo.items">
            <el-table-column prop="username" label="登录账号" width="150" />
            <el-table-column prop="displayName" label="成员姓名" width="140" />
            <el-table-column label="已分配角色" min-width="220">
              <template #default="{ row }">
                <el-tag v-for="rn in row.roleNames" :key="rn" size="small" style="margin-right: 6px">{{ rn }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="身份" width="110" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.isOwner" type="danger" size="small">创始人</el-tag>
                <span v-else>标准成员</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="190" align="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="openAssign(row)">分配角色</el-button>
                <el-button link type="danger" @click="kickMember(row.memberId)">强踢下线</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 3. 权限反查工作台 -->
        <el-tab-pane label="权限反查工作台" name="query">
          <div class="bar">
            <div class="seat-pills">
              <el-select v-model="queryMemberId" placeholder="选择成员查看生效权限" style="width: 240px" @change="runPermQuery">
                <el-option v-for="m in seatInfo.items" :key="m.memberId" :label="`${m.displayName} (${m.username})`" :value="m.memberId" />
              </el-select>
              <el-button size="small" @click="runPermQuery">反查生效权限</el-button>
            </div>
          </div>
          <div v-if="permResult" class="perm-result">
            <div class="perm-summary">
              <strong>生效角色：</strong>
              <el-tag v-for="r in permResult.roleNames" :key="r" style="margin-right: 6px">{{ r }}</el-tag>
            </div>
            <div class="perm-grid">
              <el-tag v-for="p in permResult.permCodes" :key="p" type="info" effect="plain" size="small">{{ p }}</el-tag>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </section>

    <!-- 角色编辑弹窗 -->
    <el-dialog v-model="roleDlg" :title="editingRoleId ? '编辑角色授权' : '新增自定义角色'" width="620px">
      <el-form :model="roleForm" label-width="96px">
        <el-form-item label="角色编码" required><el-input v-model="roleForm.roleCode" :disabled="!!editingRoleId" placeholder="如 STORE_MGR" /></el-form-item>
        <el-form-item label="角色名称" required><el-input v-model="roleForm.roleName" placeholder="如 门店店长" /></el-form-item>
        <el-form-item label="敏感字段可视">
          <el-checkbox v-model="roleForm.fieldPerms.canViewPurchasePrice">允许查看参考进价</el-checkbox>
          <el-checkbox v-model="roleForm.fieldPerms.canViewInventoryCost">允许查看库存成本</el-checkbox>
          <el-checkbox v-model="roleForm.fieldPerms.canViewGrossProfit">允许查看毛利</el-checkbox>
          <el-checkbox v-model="roleForm.fieldPerms.canViewContactMobile">允许查看完整手机号</el-checkbox>
        </el-form-item>
        <el-form-item label="功能权限码">
          <el-checkbox-group v-model="roleForm.permCodes" class="perm-checks">
            <el-checkbox v-for="c in catalog" :key="c.code" :value="c.code">{{ c.label }} ({{ c.code }})</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleDlg = false">取消</el-button>
        <el-button type="primary" @click="saveRole">保存授权</el-button>
      </template>
    </el-dialog>

    <!-- 新增成员弹窗 -->
    <el-dialog v-model="memberDlg" title="新增企业成员" width="460px">
      <el-form :model="memberForm" label-width="92px">
        <el-form-item label="登录账号" required><el-input v-model="memberForm.username" placeholder="如 sales_li" /></el-form-item>
        <el-form-item label="成员姓名" required><el-input v-model="memberForm.displayName" placeholder="如 李销售" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="memberForm.mobile" /></el-form-item>
        <el-form-item label="初始密码" required><el-input v-model="memberForm.password" show-password /></el-form-item>
        <el-form-item label="初始角色">
          <el-select v-model="memberForm.roleIds" multiple style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="memberDlg = false">取消</el-button>
        <el-button type="primary" @click="createMember">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配角色弹窗 -->
    <el-dialog v-model="assignDlg" title="分配成员角色" width="440px">
      <el-form label-width="92px">
        <el-form-item label="选择角色">
          <el-select v-model="assignRoleIds" multiple style="width: 100%">
            <el-option v-for="r in roles" :key="r.id" :label="r.roleName" :value="r.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignDlg = false">取消</el-button>
        <el-button type="primary" @click="saveAssign">保存并立即生效</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http, type ApiResponse } from '../api/http'

const activeTab = ref('roles')
const roles = ref<any[]>([])
const catalog = ref<any[]>([])
const seatInfo = ref<any>({ maxSeats: 0, usedSeats: 0, remainingSeats: 0, items: [] })

const roleDlg = ref(false)
const editingRoleId = ref<string | null>(null)
const roleForm = reactive({
  roleCode: '',
  roleName: '',
  permCodes: [] as string[],
  fieldPerms: {
    canViewPurchasePrice: false,
    canViewInventoryCost: false,
    canViewGrossProfit: false,
    canViewContactMobile: false
  }
})

const memberDlg = ref(false)
const memberForm = reactive({ username: '', displayName: '', mobile: '', password: 'User@1234', roleIds: [] as string[] })

const assignDlg = ref(false)
const assignMemberId = ref<string>('')
const assignRoleIds = ref<string[]>([])

const queryMemberId = ref<string>('')
const permResult = ref<any>(null)

async function loadAll() {
  const [rRes, mRes, cRes] = await Promise.all([
    http.get<ApiResponse<any[]>>('/system/roles'),
    http.get<ApiResponse<any>>('/system/members'),
    http.get<ApiResponse<any[]>>('/system/permissions/catalog')
  ])
  roles.value = rRes.data.data
  seatInfo.value = mRes.data.data
  catalog.value = cRes.data.data
  if (!queryMemberId.value && seatInfo.value.items.length > 0) {
    queryMemberId.value = seatInfo.value.items[0].memberId
    await runPermQuery()
  }
}

function openCreateRole() {
  editingRoleId.value = null
  Object.assign(roleForm, {
    roleCode: '',
    roleName: '',
    permCodes: ['master:sku:view', 'master:partner:view'],
    fieldPerms: { canViewPurchasePrice: false, canViewInventoryCost: false, canViewGrossProfit: false, canViewContactMobile: false }
  })
  roleDlg.value = true
}

function openEditRole(row: any) {
  editingRoleId.value = row.id
  Object.assign(roleForm, {
    roleCode: row.roleCode,
    roleName: row.roleName,
    permCodes: [...(row.permCodes || [])],
    fieldPerms: { ...(row.fieldPerms || {}) }
  })
  roleDlg.value = true
}

async function saveRole() {
  if (editingRoleId.value) {
    await http.put(`/system/roles/${editingRoleId.value}`, roleForm)
    ElMessage.success('角色授权已更新')
  } else {
    await http.post('/system/roles', roleForm)
    ElMessage.success('自定义角色已创建')
  }
  roleDlg.value = false
  await loadAll()
}

async function createMember() {
  await http.post('/system/members', memberForm)
  ElMessage.success('企业成员已添加')
  memberDlg.value = false
  Object.assign(memberForm, { username: '', displayName: '', mobile: '', password: 'User@1234', roleIds: [] })
  await loadAll()
}

function openAssign(row: any) {
  assignMemberId.value = row.memberId
  assignRoleIds.value = [...(row.roleIds || [])]
  assignDlg.value = true
}

async function saveAssign() {
  await http.put(`/system/members/${assignMemberId.value}/roles`, { roleIds: assignRoleIds.value })
  ElMessage.success('成员角色已更新，其在线会话已即时刷新')
  assignDlg.value = false
  await loadAll()
}

async function kickMember(memberId: string) {
  await http.post(`/auth/sessions/${memberId}/kick`)
  ElMessage.success('已强踢该成员在线会话')
}

async function runPermQuery() {
  if (!queryMemberId.value) return
  const res = await http.get<ApiResponse<any>>('/system/permissions/query', {
    params: { dimension: 'MEMBER', targetId: queryMemberId.value }
  })
  permResult.value = res.data.data
}

onMounted(loadAll)
</script>

<style scoped>
.page-stack { display: flex; flex-direction: column; gap: 16px; }
.main-card { padding: 18px 22px; }
.bar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 14px; gap: 12px; flex-wrap: wrap; }
.seat-pills { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.tip { font-size: 13px; color: #64748b; }
.perm-checks { display: grid; grid-template-columns: repeat(2, 1fr); gap: 6px; max-height: 260px; overflow-y: auto; width: 100%; }
.perm-result { padding: 16px; border-radius: 12px; background: #f8fafc; border: 1px solid #eef2f7; }
.perm-summary { margin-bottom: 12px; }
.perm-grid { display: flex; flex-wrap: wrap; gap: 8px; }
</style>
