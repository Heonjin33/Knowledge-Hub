import { apiClient, type AxiosResponse } from '@/utils/request'
import type { ApiResponse, RagDocument, RagSearchMatch, RagSearchTestRequest } from '@/types'

export function uploadRagDocument(file: File): Promise<AxiosResponse<ApiResponse<RagDocument>>> {
  const formData = new FormData()
  formData.append('file', file)
  return apiClient.post<ApiResponse<RagDocument>>('/admin/rag/documents/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60000
  })
}

export function listRagDocuments(): Promise<AxiosResponse<ApiResponse<RagDocument[]>>> {
  return apiClient.get<ApiResponse<RagDocument[]>>('/admin/rag/documents/list')
}

export function ingestRagDocument(documentId: string): Promise<AxiosResponse<ApiResponse<RagDocument>>> {
  return apiClient.post<ApiResponse<RagDocument>>(`/admin/rag/documents/${documentId}/ingest`, {}, {
    timeout: 120000
  })
}

export function searchRagTest(
  data: RagSearchTestRequest
): Promise<AxiosResponse<ApiResponse<RagSearchMatch[]>>> {
  return apiClient.post<ApiResponse<RagSearchMatch[]>>('/admin/rag/search-test', data, {
    timeout: 60000
  })
}
