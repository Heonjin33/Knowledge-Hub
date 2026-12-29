import { ApiError, apiClient, type AxiosResponse } from '@/utils/request'
import type { ApiResponse, CommunityPostPage, CommunityPostQuery, CommunityPostVO } from '@/types'

const POSTS_URL = '/community/posts'

async function readCommunityResponse<T>(request: Promise<AxiosResponse<ApiResponse<T>>>): Promise<T> {
  try {
    return (await request).data.data
  } catch (error) {
    // 登录过期也可能通过 HTTP 200 和业务错误码返回。
    if (error instanceof ApiError && error.code === 40100) {
      window.location.replace('/login')
    }
    throw error
  }
}

export function listCommunityPosts(params: CommunityPostQuery): Promise<CommunityPostPage> {
  return readCommunityResponse(apiClient.get(POSTS_URL, { params }))
}

export function getCommunityPost(postId: string): Promise<CommunityPostVO> {
  return readCommunityResponse(apiClient.get(`${POSTS_URL}/${encodeURIComponent(postId)}`))
}

export function createCommunityPost(content: string): Promise<CommunityPostVO> {
  return readCommunityResponse(apiClient.post(POSTS_URL, { content }))
}

export function updateCommunityPost(postId: string, content: string): Promise<CommunityPostVO> {
  return readCommunityResponse(apiClient.put(`${POSTS_URL}/${encodeURIComponent(postId)}`, { content }))
}

export function deleteCommunityPost(postId: string): Promise<boolean> {
  return readCommunityResponse(apiClient.delete(`${POSTS_URL}/${encodeURIComponent(postId)}`))
}
