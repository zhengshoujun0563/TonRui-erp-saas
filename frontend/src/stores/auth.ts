import { defineStore } from 'pinia'
import { ref } from 'vue'
import { http, type ApiResponse } from '../api/http'

export interface CurrentUser {
  userId: string
  memberId: string
  displayName: string
  tenantId: string
  tenantCode: string
  tenantName: string
  bookId: string
  bookInitStatus: string
  roleCodes: string[]
  permCodes: string[]
  fieldPerms: {
    canViewPurchasePrice: boolean
    canViewInventoryCost: boolean
    canViewGrossProfit: boolean
    canViewContactMobile: boolean
  }
}

export const useAuthStore = defineStore('auth', () => {
  const user = ref<CurrentUser | null>(null)
  const initialized = ref(false)

  async function fetchMe() {
    try {
      const { data } = await http.get<ApiResponse<CurrentUser>>('/auth/me')
      user.value = data.data
    } catch {
      user.value = null
    } finally {
      initialized.value = true
    }
  }

  async function login(tenantCode: string, username: string, password: string) {
    const { data } = await http.post<ApiResponse<CurrentUser>>('/auth/login', {
      tenantCode,
      username,
      password
    })
    user.value = data.data
    initialized.value = true
  }

  async function logout() {
    await http.post('/auth/logout')
    user.value = null
  }

  return { user, initialized, fetchMe, login, logout }
})
