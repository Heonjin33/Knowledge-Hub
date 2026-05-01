import { apiClient, type AxiosResponse } from '@/utils/request'
import type {
  ApiResponse,
  ChatConversation,
  ChatMessage,
  ChatRequest,
  ConversationAddRequest,
  ConversationDeleteRequest,
  ConversationRenameRequest,
  PageResult
} from '@/types'

interface ChatStreamHandlers {
  onChunk: (chunk: string) => void
  onDone?: () => void
}

const API_BASE_URL = '/api'

export function addChatConversation(
  data: ConversationAddRequest
): Promise<AxiosResponse<ApiResponse<string>>> {
  return apiClient.post<ApiResponse<string>>('/ai/add', data, { timeout: 30000 })
}

export function deleteChatConversation(
  data: ConversationDeleteRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/ai/delete', data)
}

export function renameChatConversation(
  data: ConversationRenameRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/ai/conversation/rename', data)
}

export function getChatConversationList(): Promise<AxiosResponse<ApiResponse<ChatConversation[]>>> {
  return apiClient.get('/ai/conversation/list')
}

export function getChatHistoryByPage(
  conversationId: string,
  pageSize = 10,
  lastCreateTime?: string
): Promise<AxiosResponse<ApiResponse<PageResult<ChatMessage>>>> {
  return apiClient.get<ApiResponse<PageResult<ChatMessage>>>(`/ai/conversation/history/${conversationId}`, {
    params: {
      pageSize,
      ...(lastCreateTime ? { lastCreateTime } : {})
    }
  })
}

export async function chatWithAiStream(
  data: ChatRequest,
  handlers: ChatStreamHandlers,
  signal?: AbortSignal
): Promise<void> {
  if (!data.conversationId) {
    throw new Error('缺少会话 ID，请先创建会话')
  }

  const response = await fetch(`${API_BASE_URL}/ai/chat/stream`, {
    method: 'POST',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify(data),
    signal
  })

  if (!response.ok || !response.body) {
    const errorText = await response.text()
    throw new Error(errorText || `请求失败 (${response.status})`)
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break

    buffer += decoder.decode(value, { stream: true })
    const events = buffer.split(/\r?\n\r?\n/)
    buffer = events.pop() || ''

    for (const eventBlock of events) {
      handleSseEvent(eventBlock, handlers)
    }
  }

  if (buffer.trim()) {
    handleSseEvent(buffer, handlers)
  }
}

function handleSseEvent(eventBlock: string, handlers: ChatStreamHandlers) {
  const lines = eventBlock.split(/\r?\n/)
  let eventName = ''
  let data = ''

  for (const line of lines) {
    if (line.startsWith('event:')) {
      eventName = line.slice(6).trim()
      continue
    }

    if (line.startsWith('data:')) {
      data += line.slice(5).trimStart()
    }
  }

  if (!data) return

  if (eventName === 'done' || data === '[DONE]') {
    handlers.onDone?.()
    return
  }

  try {
    const payload = JSON.parse(data) as { d?: string }
    handlers.onChunk(payload.d || '')
  } catch {
    handlers.onChunk(data)
  }
}
