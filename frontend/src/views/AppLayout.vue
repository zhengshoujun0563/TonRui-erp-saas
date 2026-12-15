<template>
  <div class="app-shell">
    <!-- 左侧高雅云白侧边栏 -->
    <aside class="sidebar" :class="{ collapsed }">
      <div class="sidebar-top">
        <BrandLogo variant="light" :collapsed="collapsed" />
        <button class="collapse-btn" type="button" :title="collapsed ? '展开菜单' : '收起菜单'" @click="collapsed = !collapsed">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
            <path v-if="!collapsed" d="M15 18l-6-6 6-6" />
            <path v-else d="M9 18l6-6-6-6" />
          </svg>
        </button>
      </div>

      <nav class="nav-scroll">
        <div class="nav-group">
          <div v-if="!collapsed" class="nav-group-label">工作台</div>
          <router-link to="/dashboard" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <rect x="3" y="3" width="8" height="8" rx="2" />
                <rect x="13" y="3" width="8" height="5" rx="2" />
                <rect x="13" y="10" width="8" height="11" rx="2" />
                <rect x="3" y="13" width="8" height="8" rx="2" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">经营工作台</span>
          </router-link>
        </div>

        <div class="nav-group">
          <div v-if="!collapsed" class="nav-group-label">基础档案与库存</div>
          <router-link to="/skus" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z" />
                <path d="M3.3 7l8.7 5 8.7-5M12 22V12" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">商品档案</span>
          </router-link>

          <router-link to="/partners" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" />
                <circle cx="9" cy="7" r="4" />
                <path d="M23 21v-2a4 4 0 0 0-3-3.87" />
                <path d="M16 3.13a4 4 0 0 1 0 7.75" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">客户与供应商</span>
          </router-link>

          <router-link to="/master-aux" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <path d="M3 21h18M5 21V7l7-4 7 4v14" />
                <path d="M9 21v-6h6v6" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">仓库 · 账户 · 组织</span>
          </router-link>

          <router-link to="/other-stock-ins" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <path d="M12 3v12m0 0l-4-4m4 4l4-4" />
                <path d="M4 15v4a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-4" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">其他入库单</span>
          </router-link>
        </div>

        <div class="nav-group">
          <div v-if="!collapsed" class="nav-group-label">系统管理与期初</div>
          <router-link to="/opening-init" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
                <polyline points="22 4 12 14.01 9 11.01" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">期初建账向导</span>
          </router-link>

          <router-link to="/system-settings" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <circle cx="12" cy="12" r="3" />
                <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.6.85 1 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">系统设置中心</span>
          </router-link>

          <router-link to="/roles-permissions" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">角色与权限</span>
          </router-link>

          <router-link to="/audit-recycle" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <polyline points="3 6 5 6 21 6" />
                <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6" />
                <path d="M10 11v6M14 11v6" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">回收站与审计日志</span>
          </router-link>

          <router-link to="/platform-tenants" class="nav-item" active-class="active">
            <span class="nav-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9">
                <circle cx="12" cy="12" r="10" />
                <line x1="2" y1="12" x2="22" y2="12" />
                <path d="M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" />
              </svg>
            </span>
            <span v-if="!collapsed" class="nav-label">平台租户运营</span>
          </router-link>
        </div>

        <div class="nav-group">
          <div v-if="!collapsed" class="nav-group-label">后续切片路线图</div>
          <button
            v-for="mod in upcomingModules"
            :key="mod.name"
            type="button"
            class="nav-item upcoming"
            @click="notifyRoadmap(mod)"
          >
            <span class="nav-icon" v-html="mod.icon"></span>
            <span v-if="!collapsed" class="nav-label">{{ mod.name }}</span>
            <span v-if="!collapsed" class="slice-tag">{{ mod.slice }}</span>
          </button>
        </div>
      </nav>

      <!-- 底部当前企业租户卡片 -->
      <div class="tenant-card" :class="{ compact: collapsed }">
        <div class="tenant-avatar">{{ tenantInitial }}</div>
        <div v-if="!collapsed" class="tenant-info">
          <div class="tenant-name" :title="auth.user?.tenantName">{{ auth.user?.tenantName }}</div>
          <div class="tenant-meta">
            <span class="status-dot"></span>
            <span>{{ auth.user?.tenantCode }} · 账套 #{{ auth.user?.bookId }}</span>
          </div>
        </div>
      </div>
    </aside>

    <!-- 右侧主工作区 -->
    <div class="main-column">
      <header class="topbar">
        <div class="topbar-left">
          <h1 class="topbar-title">{{ currentTitle }}</h1>
          <span v-if="currentSubtitle" class="topbar-sub">{{ currentSubtitle }}</span>
        </div>

        <div class="topbar-right">
          <el-button @click="router.push('/opening-init')">期初建账</el-button>
          <el-button type="primary" size="default" @click="router.push('/other-stock-ins')">
            + 快捷入库开单
          </el-button>

          <el-dropdown trigger="click" @command="handleUserCommand">
            <div class="user-pill">
              <div class="user-avatar">{{ userInitial }}</div>
              <div class="user-meta">
                <strong>{{ auth.user?.displayName }}</strong>
                <span>{{ auth.user?.roleCodes?.join(' / ') || '管理员' }}</span>
              </div>
              <svg class="chevron" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                <path d="m6 9 6 6 6-6" />
              </svg>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>企业编码：{{ auth.user?.tenantCode }}</el-dropdown-item>
                <el-dropdown-item disabled>当前账套：#{{ auth.user?.bookId }}</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录 / 切换租户</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="page-body">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'
import BrandLogo from '../components/BrandLogo.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const collapsed = ref(false)

const currentTitle = computed(() => (route.meta.title as string) || '生意通')
const currentSubtitle = computed(() => (route.meta.subtitle as string) || '')
const tenantInitial = computed(() => (auth.user?.tenantName || '生').slice(0, 1))
const userInitial = computed(() => (auth.user?.displayName || '管').slice(0, 1))

const upcomingModules = [
  {
    name: '采购与应付付款',
    slice: 'S2',
    desc: '采购订单、分批进货单、进货退货与供应商对账将在 S2 切片开放',
    icon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"/><path d="M3 6h18"/><path d="M16 10a4 4 0 0 1-8 0"/></svg>'
  },
  {
    name: '销售与应收收款',
    slice: 'S3',
    desc: '销售订单、销货出库、客户对账与毛利分析将在 S3 切片开放',
    icon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 3v18h18"/><path d="m19 9-5 5-4-4-3 3"/></svg>'
  },
  {
    name: '调拨盘点与锁账',
    slice: 'S4',
    desc: '跨仓调拨、库存盘点、收发存汇总与日月结锁账将在 S4 切片开放',
    icon: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="11" width="18" height="11" rx="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4"/></svg>'
  }
]

function notifyRoadmap(mod: { name: string; slice: string; desc: string }) {
  ElMessage.info(`【${mod.slice} 规划中】${mod.desc}`)
}

async function handleUserCommand(cmd: string) {
  if (cmd === 'logout') {
    await auth.logout()
    await router.push('/login')
  }
}
</script>

<style scoped>
.app-shell {
  display: flex;
  height: 100vh;
  overflow: hidden;
  background: var(--syt-bg);
}

.sidebar {
  width: 248px;
  flex-shrink: 0;
  background: #ffffff;
  border-right: 1px solid rgba(15, 23, 42, 0.06);
  display: flex;
  flex-direction: column;
  transition: width 0.22s ease;
  z-index: 10;
}

.sidebar.collapsed {
  width: 78px;
}

.sidebar-top {
  height: 68px;
  padding: 0 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-bottom: 1px solid #f1f5f9;
}

.collapse-btn {
  width: 28px;
  height: 28px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #64748b;
  display: grid;
  place-items: center;
  cursor: pointer;
  transition: all 0.15s ease;
}

.collapse-btn:hover {
  color: #2563eb;
  border-color: #bfdbfe;
  background: #eff6ff;
}

.collapse-btn svg {
  width: 15px;
  height: 15px;
}

.nav-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 14px 12px;
}

.nav-group {
  margin-bottom: 14px;
}

.nav-group-label {
  padding: 0 12px 6px;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.06em;
  color: #94a3b8;
  text-transform: uppercase;
}

.nav-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 11px;
  padding: 9px 12px;
  margin-bottom: 3px;
  border-radius: 11px;
  color: #475569;
  text-decoration: none;
  font-size: 13.5px;
  font-weight: 500;
  background: transparent;
  border: none;
  cursor: pointer;
  text-align: left;
  transition: all 0.16s ease;
}

.nav-item:hover {
  background: #f1f5f9;
  color: #0f172a;
}

.nav-item.active {
  background: linear-gradient(135deg, #eff6ff 0%, #e0eeff 100%);
  color: #1d4ed8;
  font-weight: 700;
  box-shadow: inset 0 0 0 1px rgba(37, 99, 235, 0.14);
}

.nav-item.upcoming {
  color: #94a3b8;
}

.nav-item.upcoming:hover {
  background: #f8fafc;
  color: #64748b;
}

.nav-icon {
  width: 19px;
  height: 19px;
  flex-shrink: 0;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.nav-icon :deep(svg) {
  width: 18px;
  height: 18px;
}

.nav-label {
  flex: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.slice-tag {
  font-size: 10px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #64748b;
}

.tenant-card {
  margin: 12px;
  padding: 12px;
  border-radius: 14px;
  background: linear-gradient(135deg, #f8fbff 0%, #eff6ff 100%);
  border: 1px solid #dbeafe;
  display: flex;
  align-items: center;
  gap: 10px;
}

.tenant-card.compact {
  justify-content: center;
  padding: 10px;
}

.tenant-avatar {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2563eb 0%, #0ea5e9 100%);
  color: #ffffff;
  font-weight: 800;
  font-size: 15px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.tenant-info {
  min-width: 0;
}

.tenant-name {
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tenant-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: #64748b;
  margin-top: 3px;
}

.status-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #10b981;
  flex-shrink: 0;
}

.main-column {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.topbar {
  height: 68px;
  padding: 0 28px;
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: blur(12px);
  border-bottom: 1px solid rgba(15, 23, 42, 0.06);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-shrink: 0;
}

.topbar-left {
  display: flex;
  align-items: baseline;
  gap: 12px;
  min-width: 0;
}

.topbar-title {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  color: #0f172a;
}

.topbar-sub {
  font-size: 13px;
  color: #94a3b8;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-pill {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 5px 10px 5px 6px;
  border-radius: 999px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  cursor: pointer;
  transition: all 0.16s ease;
}

.user-pill:hover {
  background: #eff6ff;
  border-color: #bfdbfe;
}

.user-avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: linear-gradient(135deg, #1d4ed8 0%, #3b82f6 100%);
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  display: grid;
  place-items: center;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.user-meta strong {
  font-size: 13px;
  color: #0f172a;
}

.user-meta span {
  font-size: 11px;
  color: #64748b;
}

.chevron {
  width: 14px;
  height: 14px;
  color: #94a3b8;
}

.page-body {
  flex: 1;
  overflow-y: auto;
  padding: 22px 26px 30px;
}
</style>
