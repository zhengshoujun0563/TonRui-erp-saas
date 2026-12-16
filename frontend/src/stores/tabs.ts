import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { RouteLocationNormalizedLoaded } from 'vue-router'

export interface WorkspaceTab {
  path: string
  title: string
  componentName: string
  closable: boolean
}

const HOME_TAB: WorkspaceTab = {
  path: '/dashboard',
  title: '首页',
  componentName: 'DashboardView',
  closable: false
}

export const useTabsStore = defineStore('workspace-tabs', () => {
  const tabs = ref<WorkspaceTab[]>([{ ...HOME_TAB }])
  const activePath = ref<string>('/dashboard')
  const refreshingName = ref<string | null>(null)

  const cachedNames = computed(() =>
    tabs.value
      .map((t) => t.componentName)
      .filter((name) => Boolean(name) && name !== refreshingName.value)
  )

  function openFromRoute(route: RouteLocationNormalizedLoaded) {
    const path = route.path
    if (!path || path === '/login') return
    activePath.value = path
    const exists = tabs.value.find((t) => t.path === path)
    if (exists) return

    const title = (route.meta?.title as string) || '未命名页签'
    const componentName = (route.meta?.componentName as string) || ''
    tabs.value.push({
      path,
      title,
      componentName,
      closable: path !== '/dashboard'
    })
  }

  function closeTab(path: string): string {
    const idx = tabs.value.findIndex((t) => t.path === path)
    if (idx === -1 || !tabs.value[idx].closable) return activePath.value
    tabs.value.splice(idx, 1)
    if (activePath.value === path) {
      const next = tabs.value[idx] || tabs.value[idx - 1] || tabs.value[0]
      activePath.value = next.path
    }
    return activePath.value
  }

  function closeOtherTabs(path: string) {
    tabs.value = tabs.value.filter((t) => !t.closable || t.path === path)
    activePath.value = path
  }

  function closeRightTabs(path: string) {
    const idx = tabs.value.findIndex((t) => t.path === path)
    if (idx === -1) return
    tabs.value = tabs.value.filter((t, i) => !t.closable || i <= idx)
    if (!tabs.value.some((t) => t.path === activePath.value)) {
      activePath.value = path
    }
  }

  function closeAllTabs(): string {
    tabs.value = [{ ...HOME_TAB }]
    activePath.value = '/dashboard'
    return '/dashboard'
  }

  function triggerRefresh(path: string) {
    const tab = tabs.value.find((t) => t.path === path)
    if (!tab || !tab.componentName) return
    refreshingName.value = tab.componentName
    setTimeout(() => {
      refreshingName.value = null
    }, 60)
  }

  function reset() {
    tabs.value = [{ ...HOME_TAB }]
    activePath.value = '/dashboard'
    refreshingName.value = null
  }

  return {
    tabs,
    activePath,
    cachedNames,
    refreshingName,
    openFromRoute,
    closeTab,
    closeOtherTabs,
    closeRightTabs,
    closeAllTabs,
    triggerRefresh,
    reset
  }
})
