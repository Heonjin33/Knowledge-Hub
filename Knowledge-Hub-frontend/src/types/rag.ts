export interface RagDocument {
  id: string
  fileName: string
  originalName: string
  fileType: string
  fileSize: number
  status: number
  segmentCount: number
  vectorCount: number
  errorMessage?: string | null
  createdBy: string
  createTime: string
  updateTime: string
}

export interface RagSearchTestRequest {
  query: string
  maxResults?: number
  minScore?: number
}

export interface RagSearchMatch {
  embeddingId: string
  score: number
  text: string
  documentId?: string | null
  fileName?: string | null
  chunkIndex?: number | null
}
