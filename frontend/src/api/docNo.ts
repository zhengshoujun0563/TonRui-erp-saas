import { http, type ApiResponse } from './http'

/** 打开新草稿时按单据编码规则取号。保存时把返回的 docNo 原样提交，避免再取一次。 */
export async function reserveDocumentNo(type: string, bizDate?: string) {
  const resp = await http.get<ApiResponse<{ codingMode: string; docNo: string }>>('/system/code-rules/next', {
    params: { type, bizDate: bizDate || undefined }
  })
  return resp.data.data
}

/** 打开新增档案时按档案编码规则取号。take=false 只读编码方式，不消耗流水。 */
export async function reserveArchiveNo(type: string, take = true) {
  const resp = await http.get<ApiResponse<{ codingMode: string; docNo: string; code: string }>>('/system/code-rules/next', {
    params: { category: 'MASTER', type, take }
  })
  return resp.data.data
}

export async function applyArchiveCode(target: Record<string, any>, field: string, type: string, isNew: boolean) {
  const reserved = await reserveArchiveNo(type, isNew)
  const mode = reserved.codingMode || 'AUTO'
  if (isNew) target[field] = mode === 'AUTO' ? (reserved.code || reserved.docNo || '') : ''
  return mode
}
