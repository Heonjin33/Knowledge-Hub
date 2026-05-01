export interface ChatRequest {
  conversationId: string
  userMessage: string
}

export interface ConversationAddRequest {
  initPrompt: string
}

export interface ConversationDeleteRequest {
  conversationId: string
}

export interface ConversationRenameRequest {
  conversationId: string
  title: string
}

export interface ChatMessage {
  id: string
  conversationId: string
  role: 'USER' | 'AI' | 'user' | 'ai' | string
  userId: string
  content: string
  referenceDocs?: unknown
  tokenCount?: number | null
  latencyMs?: number | null
  createTime: string
  isDelete?: number
}

export interface ChatConversation {
  id: string
  userId: string
  title: string
  model?: string | null
  status?: number
  tokenUsage?: number
  messageCount?: number
  createTime: string
  updateTime: string
  isDelete?: number
  initPrompt?: string
}

export interface PageResult<T> {
  records: T[]
  total: number
  size: number
  current: number
  pages: number
}

export interface LocalAiConversation {
  id: string
  title: string
  updateTime: string
}
