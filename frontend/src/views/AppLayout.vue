<template>
  <div class="hsy-shell">
    <!-- 左侧畅捷通·好生意风格清爽宽侧边栏（品牌 + 菜单搜索 + 图标文字并排 + 右侧多列 Mega-Menu） -->
    <aside class="hsy-sidebar" @mouseleave="scheduleCloseMega">
      <div class="hsy-brand-box" @click="goTo('/dashboard')">
        <div class="brand-mark">生</div>
        <div class="brand-meta">
          <div class="brand-name">生意通</div>
          <div class="brand-ver">标准版</div>
        </div>
      </div>

      <div class="hsy-menu-search">
        <el-select
          v-model="quickSearchPath"
          filterable
          clearable
          size="small"
          placeholder="搜索菜单"
          class="side-search-select"
          @change="onQuickJump"
        >
          <el-option
            v-for="m in searchableMenus"
            :key="m.path"
            :label="m.title"
            :value="m.path"
          >
            <div class="search-opt">
              <span class="search-opt-name">{{ m.title }}</span>
              <span class="search-opt-path">{{ m.moduleTitle }}</span>
            </div>
          </el-option>
        </el-select>
      </div>

      <nav class="hsy-primary-nav">
        <div
          v-for="mod in visibleMenus"
          :key="mod.key"
          class="nav-item"
          :class="{
            active: currentModuleKey === mod.key,
            hovering: hoveredModule?.key === mod.key
          }"
          @mouseenter="onHoverModule(mod, $event)"
          @click="onClickModule(mod, $event)"
        >
          <span class="nav-icon" v-html="ICON_SVGS[mod.icon] || ICON_SVGS.Files"></span>
          <span class="nav-label">{{ mod.title }}</span>
          <span v-if="mod.columns.length > 0" class="nav-arrow">›</span>
        </div>
      </nav>

      <!-- 右侧全工作区铺满多列分栏菜单面板（1:1 复刻好生意原版 Mega-Menu） -->
      <transition name="mega-fade">
        <div
          v-if="hoveredModule && hoveredModule.columns.length > 0"
          ref="megaPanelRef"
          class="mega-panel"
          :style="megaPanelStyle"
          @mouseenter="cancelCloseMega"
          @mouseleave="scheduleCloseMega"
        >
          <div
            class="mega-columns"
            :style="{ gridTemplateColumns: `repeat(${Math.min(hoveredModule.columns.length, 5)}, 168px)` }"
          >
            <div v-for="col in hoveredModule.columns" :key="col.groupTitle" class="mega-col">
              <div class="mega-col-title">
                <span class="mega-col-icon" v-html="groupIconSvg(col.groupTitle)"></span>
                <span>{{ col.groupTitle }}</span>
              </div>
              <div class="mega-col-items">
                <button
                  v-for="item in col.items"
                  :key="item.title"
                  type="button"
                  class="mega-link"
                  :class="{
                    disabled: item.disabled,
                    current: item.path && route.path === item.path
                  }"
                  @click="onSelectSubMenu(item)"
                >
                  <span class="mega-link-text">{{ item.title }}</span>
                  <span v-if="item.badge" class="mega-badge">{{ item.badge }}</span>
                </button>
              </div>
            </div>
          </div>
        </div>
      </transition>
    </aside>

    <!-- 右侧主区域：顶部企业工具栏 + 经典通栏品牌色多页签栏 + 主工作区 -->
    <div class="hsy-main" @mousedown="closeMegaImmediate">
      <!-- 顶栏 1：企业账套栏 & 快捷操作 & 账号下拉 -->
      <header class="hsy-topbar">
        <div class="topbar-left">
          <span class="tenant-title">{{ auth.user?.tenantName || '未命名企业' }}</span>
          <span class="tenant-code-pill">{{ auth.user?.tenantCode }}</span>
          <el-tag
            size="small"
            effect="light"
            :type="auth.user?.bookInitStatus === 'ENABLED' ? 'success' : 'warning'"
          >
            {{ auth.user?.bookInitStatus === 'ENABLED' ? '账套已启用' : '待初始化建账' }}
          </el-tag>
        </div>

        <div class="topbar-right">
          <button type="button" class="top-link-btn" @click="goTo('/system/options')">选项设置</button>
          <button type="button" class="top-link-btn" @click="goTo('/system/auth-setting')">权限设置</button>
          <button type="button" class="top-link-btn" @click="refreshActiveTab">刷新页签</button>

          <el-dropdown trigger="click">
            <div class="user-trigger">
              <div class="user-avatar">{{ (auth.user?.displayName || '管').slice(0, 1) }}</div>
              <span class="user-name">{{ auth.user?.displayName }}</span>
              <span class="inline-svg sm" v-html="ICON_SVGS.ArrowDown"></span>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  角色：{{ (auth.user?.roleCodes || []).join(' / ') || '成员' }}
                </el-dropdown-item>
                <el-dropdown-item divided @click="goTo('/system/options')">选项设置</el-dropdown-item>
                <el-dropdown-item @click="goTo('/system/auth-setting')">权限设置</el-dropdown-item>
                <el-dropdown-item @click="goTo('/system/audit-logs')">系统操作日志</el-dropdown-item>
                <el-dropdown-item divided @click="onLogout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <!-- 顶栏 2：好生意经典通栏品牌色多页签栏（Multi-Tab Bar） -->
      <div class="hsy-tabbar">
        <div class="tabbar-scroll">
          <div
            v-for="tab in tabsStore.tabs"
            :key="tab.path"
            class="hsy-tab"
            :class="{ active: tabsStore.activePath === tab.path }"
            @click="switchTab(tab.path)"
            @auxclick.middle.prevent="tab.closable && handleCloseTab(tab.path)"
          >
            <span v-if="!tab.closable" class="inline-svg sm" v-html="ICON_SVGS.HomeFilled"></span>
            <span class="tab-title">{{ tab.title }}</span>
            <span
              v-if="tab.closable"
              class="tab-close"
              title="关闭页签"
              @click.stop="handleCloseTab(tab.path)"
            >
              ×
            </span>
          </div>
        </div>

        <div class="tabbar-actions">
          <el-tooltip content="关闭全部页签" placement="bottom">
            <button type="button" class="tab-action-btn" @click="onTabOpsCommand('closeAll')">×</button>
          </el-tooltip>
          <el-dropdown trigger="click" @command="onTabOpsCommand">
            <button type="button" class="tab-action-btn" title="更多页签操作">▾</button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="refresh">刷新当前页签</el-dropdown-item>
                <el-dropdown-item command="closeCurrent" :disabled="tabsStore.activePath === '/dashboard'">
                  关闭当前页签
                </el-dropdown-item>
                <el-dropdown-item command="closeOther">关闭其他页签</el-dropdown-item>
                <el-dropdown-item command="closeRight">关闭右侧页签</el-dropdown-item>
                <el-dropdown-item divided command="closeAll">关闭全部页签</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>

      <!-- 主内容工作区：keep-alive 多页签保活 -->
      <main class="hsy-workspace">
        <router-view v-slot="{ Component, route: currentRoute }">
          <keep-alive :include="tabsStore.cachedNames">
            <component
              :is="Component"
              v-if="tabsStore.refreshingName !== currentRoute.meta?.componentName"
              :key="currentRoute.path"
            />
          </keep-alive>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { http } from '../api/http'
import { useAuthStore } from '../stores/auth'
import { useTabsStore } from '../stores/tabs'
import {
  PRIMARY_MENUS,
  findModuleKeyByPath,
  getSearchableMenus,
  type PrimaryMenuModule,
  type SubMenuItem
} from '../config/menu'

const auth = useAuthStore()
const tabsStore = useTabsStore()
const route = useRoute()
const router = useRouter()

const ICON_SVGS: Record<string, string> = {
  HomeFilled: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10.5L12 3l9 7.5"/><path d="M5 9.5V20a1 1 0 0 0 1 1h4v-6h4v6h4a1 1 0 0 0 1-1V9.5"/></svg>',
  Files: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/><path d="M8 13h8M8 17h5"/></svg>',
  ShoppingCart: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="9" cy="20" r="1.5"/><circle cx="18" cy="20" r="1.5"/><path d="M2 3h3l2.2 11.5a1 1 0 0 0 1 .8h9.8a1 1 0 0 0 1-.8L21 7H6"/></svg>',
  Sell: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><circle cx="7" cy="7" r="1.5"/></svg>',
  Box: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/><path d="M3.27 6.96L12 12.01l8.73-5.05M12 22.08V12"/></svg>',
  Wallet: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="5" width="20" height="14" rx="2"/><path d="M16 12h4"/><circle cx="16" cy="12" r="1"/></svg>',
  UserFilled: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 20c1.5-4 5-6 8-6s6.5 2 8 6"/></svg>',
  DataAnalysis: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 3v18h18"/><path d="M7 15l4-4 3 3 5-6"/></svg>',
  Setting: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.01a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51h.01a1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.01a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
  OfficeBuilding: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="3" width="16" height="18" rx="1"/><path d="M9 7h2M13 7h2M9 11h2M13 11h2M9 15h2M13 15h2M10 21v-3h4v3"/></svg>',
  ArrowDown: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9l6 6 6-6"/></svg>'
}

const hoveredModule = ref<PrimaryMenuModule | null>(null)
const megaPinned = ref(false)
const megaPanelRef = ref<HTMLElement | null>(null)
const megaTop = ref<number>(84)
const quickSearchPath = ref('')
let closeTimer: number | null = null

const visibleMenus = computed(() => {
  const perms = new Set(auth.user?.permCodes || [])
  return PRIMARY_MENUS.filter((mod) => mod.key !== 'platform' || perms.has('platform:tenant:manage'))
})

const searchableMenus = computed(() => {
  const perms = new Set(auth.user?.permCodes || [])
  return getSearchableMenus().filter((item) => item.path !== '/platform/tenants' || perms.has('platform:tenant:manage'))
})
const currentModuleKey = computed(() => findModuleKeyByPath(route.path))
const megaPanelStyle = computed(() => ({
  top: `${megaTop.value}px`
}))

function groupIconSvg(groupTitle: string): string {
  if (groupTitle.includes('个性化')) {
    return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>'
  }
  if (groupTitle.includes('期末')) {
    return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/></svg>'
  }
  if (groupTitle.includes('初始')) {
    return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 17l6-6 4 4 8-8"/><path d="M14 7h7v7"/></svg>'
  }
  if (groupTitle.includes('账套') || groupTitle.includes('基础') || groupTitle.includes('商品')) {
    return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="4" width="18" height="16" rx="2"/><line x1="3" y1="10" x2="21" y2="10"/></svg>'
  }
  return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>'
}

watch(
  () => route.path,
  () => {
    tabsStore.openFromRoute(route)
  },
  { immediate: true }
)

async function applyGlobalUiOptions() {
  try {
    const res = await http.get('/system/options?group=GENERAL')
    const map: Record<string, string> = {}
    for (const o of res.data.data || []) map[o.optionKey] = o.optionValue
    document.body.classList.remove('table-font-large', 'table-font-xlarge', 'table-row-compact', 'table-row-medium', 'table-row-loose')
    if (map.table_font_size === 'LARGE') document.body.classList.add('table-font-large')
    if (map.table_font_size === 'XLARGE') document.body.classList.add('table-font-xlarge')
    if (map.table_row_height === 'COMPACT') document.body.classList.add('table-row-compact')
    if (map.table_row_height === 'LOOSE') document.body.classList.add('table-row-loose')
  } catch {
    // 非管理员若无选项查看权限时静默跳过
  }
}

onMounted(() => {
  applyGlobalUiOptions()
})

function alignMegaPanel(el: HTMLElement | null) {
  if (!el) return
  const rect = el.getBoundingClientRect()
  const minTop = 82
  const marginBottom = 16
  nextTick(() => {
    const panelH = megaPanelRef.value?.offsetHeight || 280
    const maxTop = Math.max(minTop, window.innerHeight - panelH - marginBottom)
    const bottomAligned = rect.bottom + 8 - panelH
    if (rect.top >= 340 || rect.top + panelH + marginBottom > window.innerHeight) {
      // 中下区模块（如经营管理、系统管理、平台管理）或下方空间不足：面板底边紧贴当前节点底边向上展开
      megaTop.value = Math.max(minTop, Math.min(maxTop, bottomAligned))
    } else if (rect.top >= 240) {
      // 中间区模块（如库存核算、资金管理、客户中心）：平滑居中偏上紧跟当前节点
      const centeredTop = rect.top + rect.height / 2 - panelH * 0.55
      megaTop.value = Math.max(minTop, Math.min(maxTop, Math.round(centeredTop)))
    } else {
      // 上半区模块（如基础信息、采购管理、销售管理）：面板顶边紧贴当前节点顶边向下展开
      megaTop.value = Math.max(minTop, Math.min(maxTop, Math.round(rect.top - 6)))
    }
  })
}

function onHoverModule(mod: PrimaryMenuModule, ev: MouseEvent) {
  cancelCloseMega()
  if (mod.columns.length === 0) {
    if (!megaPinned.value) hoveredModule.value = null
    return
  }
  hoveredModule.value = mod
  alignMegaPanel(ev.currentTarget as HTMLElement | null)
}

function onClickModule(mod: PrimaryMenuModule, ev: MouseEvent) {
  if (mod.directPath) {
    closeMegaImmediate()
    goTo(mod.directPath)
    return
  }
  cancelCloseMega()
  if (megaPinned.value && hoveredModule.value?.key === mod.key) {
    closeMegaImmediate()
    return
  }
  hoveredModule.value = mod
  megaPinned.value = true
  alignMegaPanel(ev.currentTarget as HTMLElement | null)
}

function closeMegaImmediate() {
  cancelCloseMega()
  hoveredModule.value = null
  megaPinned.value = false
}

function scheduleCloseMega() {
  if (megaPinned.value) return
  cancelCloseMega()
  closeTimer = window.setTimeout(() => {
    hoveredModule.value = null
  }, 240)
}

function cancelCloseMega() {
  if (closeTimer !== null) {
    clearTimeout(closeTimer)
    closeTimer = null
  }
}

function onSelectSubMenu(item: SubMenuItem) {
  if (item.disabled || !item.path) {
    ElMessage.info(`「${item.title}」规划于 ${item.badge || '后续阶段'} 上线`)
    return
  }
  closeMegaImmediate()
  goTo(item.path)
}

function goTo(path: string) {
  if (route.path !== path) {
    router.push(path)
  }
}

function onQuickJump(path: string) {
  if (!path) return
  goTo(path)
  quickSearchPath.value = ''
}

function switchTab(path: string) {
  goTo(path)
}

function handleCloseTab(path: string) {
  const nextPath = tabsStore.closeTab(path)
  if (nextPath !== route.path) {
    router.push(nextPath)
  }
}

function refreshActiveTab() {
  tabsStore.triggerRefresh(tabsStore.activePath)
}

function onTabOpsCommand(cmd: string) {
  if (cmd === 'refresh') {
    refreshActiveTab()
  } else if (cmd === 'closeCurrent') {
    handleCloseTab(tabsStore.activePath)
  } else if (cmd === 'closeOther') {
    tabsStore.closeOtherTabs(tabsStore.activePath)
  } else if (cmd === 'closeRight') {
    tabsStore.closeRightTabs(tabsStore.activePath)
  } else if (cmd === 'closeAll') {
    const home = tabsStore.closeAllTabs()
    if (route.path !== home) router.push(home)
  }
}

async function onLogout() {
  await auth.logout()
  tabsStore.reset()
  ElMessage.success('已安全退出登录')
  router.replace('/login')
}
</script>

<style scoped>
.hsy-shell {
  display: flex;
  height: 100vh;
  width: 100vw;
  overflow: hidden;
  background: #f2f4f8;
}

/* 左侧好生意清爽亮白宽侧边栏 */
.hsy-sidebar {
  position: relative;
  width: 158px;
  flex-shrink: 0;
  background: #ffffff;
  border-right: 1px solid #e4e9f2;
  display: flex;
  flex-direction: column;
  z-index: 40;
}

.hsy-brand-box {
  height: 46px;
  padding: 0 11px;
  display: flex;
  align-items: center;
  gap: 7px;
  cursor: pointer;
  border-bottom: 1px solid #f0f3f8;
  overflow: hidden;
}

.brand-mark {
  width: 26px;
  height: 26px;
  flex-shrink: 0;
  border-radius: 7px;
  background: linear-gradient(135deg, #1a8cff 0%, #096dd9 100%);
  color: #ffffff;
  font-weight: 800;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-meta {
  display: flex;
  align-items: center;
  gap: 4px;
  white-space: nowrap;
  min-width: 0;
}

.brand-name {
  font-size: 15.5px;
  font-weight: 800;
  color: #1a8cff;
  letter-spacing: 0.01em;
  white-space: nowrap;
}

.brand-ver {
  font-size: 10px;
  color: #1a8cff;
  background: #edf6ff;
  padding: 1px 4px;
  border-radius: 3px;
  white-space: nowrap;
}

.hsy-menu-search {
  padding: 9px 10px 6px;
}

.side-search-select {
  width: 100%;
}

.hsy-primary-nav {
  flex: 1;
  overflow-y: auto;
  padding: 4px 8px 12px;
  scrollbar-width: none;
}

.hsy-primary-nav::-webkit-scrollbar {
  display: none;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 9px;
  height: 40px;
  padding: 0 10px;
  margin-bottom: 2px;
  border-radius: 6px;
  cursor: pointer;
  color: #374151;
  font-size: 14.5px;
  font-weight: 500;
  transition: background-color 0.14s ease, color 0.14s ease;
}

.nav-item:hover,
.nav-item.hovering {
  background: #edf6ff;
  color: #1a8cff;
}

.nav-item.active {
  background: #1a8cff;
  color: #ffffff;
  font-weight: 600;
}

.nav-icon {
  width: 16px;
  height: 16px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.nav-icon :deep(svg) {
  width: 16px;
  height: 16px;
}

.nav-label {
  flex: 1;
  white-space: nowrap;
}

.nav-arrow {
  font-size: 14px;
  opacity: 0.45;
}

.inline-svg {
  width: 14px;
  height: 14px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
}

.inline-svg.sm {
  width: 13px;
  height: 13px;
}

.inline-svg :deep(svg) {
  width: 100%;
  height: 100%;
}

/* 右侧紧跟模块节点展开的多列 Mega-Menu（淡暖橙分组标题 + 紧凑尺寸） */
.mega-panel {
  position: fixed;
  left: 158px;
  width: fit-content;
  max-width: calc(100vw - 180px);
  max-height: calc(100vh - 104px);
  overflow: auto;
  background: #ffffff;
  border: 1px solid #dbe4f0;
  border-left: none;
  border-radius: 0 8px 8px 0;
  box-shadow: 6px 10px 28px rgba(15, 23, 42, 0.14);
  padding: 16px 20px 20px;
  z-index: 90;
  color: #1f2937;
}

.mega-panel::before {
  content: '';
  position: absolute;
  top: 0;
  bottom: 0;
  left: -14px;
  width: 14px;
}

.mega-columns {
  display: grid;
  gap: 14px 18px;
  align-items: start;
}

.mega-col {
  width: 168px;
}

.mega-col-title {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 14.5px;
  font-weight: 700;
  color: #ea7828;
  background: linear-gradient(90deg, #fff5ec 0%, #fffaf5 100%);
  padding: 7px 10px;
  margin-bottom: 8px;
  border-radius: 5px;
}

.mega-col-icon {
  width: 16px;
  height: 16px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: #f97316;
  flex-shrink: 0;
}

.mega-col-icon :deep(svg) {
  width: 100%;
  height: 100%;
}

.mega-col-items {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.mega-link {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  width: 100%;
  padding: 7px 10px;
  border: none;
  background: transparent;
  border-radius: 5px;
  font-size: 14px;
  color: #1f2937;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.12s ease, color 0.12s ease;
}

.mega-link:hover:not(.disabled) {
  background: #edf6ff;
  color: #1a8cff;
}

.mega-link.current {
  background: #dceeff;
  color: #096dd9;
  font-weight: 600;
}

.mega-link.disabled {
  color: #9ca3af;
  cursor: default;
}

.mega-badge {
  font-size: 10px;
  padding: 1px 5px;
  border-radius: 4px;
  background: #f3f4f6;
  color: #9ca3af;
}

.mega-fade-enter-active,
.mega-fade-leave-active {
  transition: opacity 0.12s ease, transform 0.12s ease;
}
.mega-fade-enter-from,
.mega-fade-leave-to {
  opacity: 0;
  transform: translateX(-5px);
}

/* 右侧主区 */
.hsy-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

/* 顶栏 1：企业工具栏 */
.hsy-topbar {
  height: 44px;
  flex-shrink: 0;
  background: #ffffff;
  border-bottom: 1px solid #e6ebf2;
  padding: 0 16px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.tenant-title {
  font-size: 15px;
  font-weight: 700;
  color: #1f2937;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tenant-code-pill {
  font-size: 12px;
  font-weight: 600;
  color: #4b5563;
  background: #f3f4f6;
  padding: 2px 7px;
  border-radius: 4px;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.top-link-btn {
  border: none;
  background: transparent;
  color: #4b5563;
  font-size: 13.5px;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 4px;
}

.top-link-btn:hover {
  color: #1a8cff;
  background: #edf6ff;
}

.search-opt {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}

.search-opt-name {
  font-weight: 600;
  color: #1f2937;
}

.search-opt-path {
  font-size: 11px;
  color: #9ca3af;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 3px 9px 3px 4px;
  border-radius: 999px;
  background: #f8fafc;
  border: 1px solid #e5eaf3;
  cursor: pointer;
}

.user-avatar {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #1a8cff;
  color: #ffffff;
  font-size: 13px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
}

.user-name {
  font-size: 13.5px;
  font-weight: 600;
  color: #1f2937;
}

/* 顶栏 2：好生意经典通栏品牌蓝多页签条 */
.hsy-tabbar {
  height: 36px;
  flex-shrink: 0;
  background: #1a8cff;
  display: flex;
  align-items: flex-end;
  padding: 0 8px;
  gap: 6px;
}

.tabbar-scroll {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: flex-end;
  gap: 3px;
  overflow-x: auto;
  scrollbar-width: none;
  padding-top: 4px;
}

.tabbar-scroll::-webkit-scrollbar {
  display: none;
}

.hsy-tab {
  position: relative;
  height: 32px;
  padding: 0 12px;
  border-radius: 5px 5px 0 0;
  background: rgba(255, 255, 255, 0.16);
  color: rgba(255, 255, 255, 0.92);
  font-size: 13.5px;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  white-space: nowrap;
  user-select: none;
  transition: background-color 0.12s ease, color 0.12s ease;
}

.hsy-tab:hover {
  background: rgba(255, 255, 255, 0.28);
  color: #ffffff;
}

.hsy-tab.active {
  background: #f2f4f8;
  color: #1a8cff;
  font-weight: 700;
}

.tab-close {
  width: 15px;
  height: 15px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  line-height: 1;
  opacity: 0.72;
}

.tab-close:hover {
  background: rgba(0, 0, 0, 0.12);
  opacity: 1;
}

.tabbar-actions {
  display: flex;
  align-items: center;
  gap: 4px;
  align-self: center;
}

.tab-action-btn {
  width: 24px;
  height: 24px;
  border-radius: 4px;
  border: none;
  background: rgba(255, 255, 255, 0.18);
  color: #ffffff;
  font-size: 13px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.tab-action-btn:hover {
  background: rgba(255, 255, 255, 0.32);
}

/* 主工作区 */
.hsy-workspace {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 12px 14px 20px;
  background: #f2f4f8;
}
</style>
