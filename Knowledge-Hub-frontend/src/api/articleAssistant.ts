import type { ApiResponse } from '@/types'
import { ApiError } from '@/utils/request'
import { readSse } from '@/utils/sse'

export interface ArticleQuestion {
  question: string
  selectedText?: string
}

interface ArticleQuestionRequest extends ArticleQuestion {
  turnId: string
  articleConversationId?: string
}

interface ArticleStreamHandlers {
  onSession: (conversationId: string) => void
  onChunk: (chunk: string) => void
}

const GENERATION_ERROR = '文章助手暂时无法完成回答，请重试'

export async function askArticleAssistant(
  postId: string,
  input: ArticleQuestionRequest,
  handlers: ArticleStreamHandlers,
  signal: AbortSignal
) {
  const response = await fetch(`/api/community/posts/${encodeURIComponent(postId)}/assistant/stream`, {
    method: 'POST',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream, application/json' },
    body: JSON.stringify(input),
    signal
  })

  const contentType = response.headers.get('Content-Type') ?? ''
  if (contentType.includes('application/json')) {
    const result = await response.json() as ApiResponse
    throw new ApiError(result.code, result.message || GENERATION_ERROR)
  }
  if (response.status === 401) throw new ApiError(40100, '登录已失效，请重新登录')
  if (!response.ok || !response.body || !contentType.includes('text/event-stream')) {
    throw new Error(GENERATION_ERROR)
  }

  let completed = false
  await readSse(response.body, ({ name, data }) => {
    if (completed) return
    if (name === 'done' && data === '[DONE]') {
      completed = true
      return
    }
    if (name === 'error') {
      const error = JSON.parse(data) as Pick<ApiResponse, 'code' | 'message'>
      throw new ApiError(error.code, error.message || GENERATION_ERROR)
    }
    if (name === 'session') {
      const payload = JSON.parse(data) as { articleConversationId?: unknown }
      if (typeof payload.articleConversationId === 'string') handlers.onSession(payload.articleConversationId)
      return
    }
    const payload = JSON.parse(data) as { d?: unknown }
    if (typeof payload.d === 'string') handlers.onChunk(payload.d)
  })
  if (!completed) throw new Error('回答连接已中断，请重试')
}
