import axios from 'axios'
import { ElMessage } from 'element-plus'

export interface ApiResponse<T> {
  code: string
  message: string
  data: T
  traceId: string
}

export interface PageResult<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export const http = axios.create({
  baseURL: '/api/v1',
  withCredentials: true,
  timeout: 15000
})

http.interceptors.response.use(
  (resp) => {
    const body = resp.data as ApiResponse<unknown>
    if (body && body.code !== 'OK') {
      ElMessage.error(body.message || '请求失败')
      return Promise.reject(new Error(body.message || body.code))
    }
    return resp
  },
  (err) => {
    const msg = err?.response?.data?.message || err.message || '网络异常'
    if (err?.response?.status === 401 && window.location.pathname !== '/login') {
      window.location.href = '/login'
    } else {
      ElMessage.error(msg)
    }
    return Promise.reject(err)
  }
)

export function newIdempotencyKey(): string {
  return crypto.randomUUID()
}
