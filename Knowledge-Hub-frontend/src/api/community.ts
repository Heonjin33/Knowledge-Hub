import { ApiError, apiClient, type AxiosResponse } from '@/utils/request'
import type {
  ApiResponse,
  CommunityCommentCreatedVO,
  CommunityCommentDeletedVO,
  CommunityCommentPage,
  CommunityPageQuery,
  CommunityPostLikeVO,
  CommunityPostPage,
  CommunityPostQuery,
  CommunityPostViewVO,
  CommunityPostVO,
} from '@/types'

const POSTS_URL = '/community/posts'

function postUrl(postId: string) {
  return `${POSTS_URL}/${encodeURIComponent(postId)}`
}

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
  return readCommunityResponse(apiClient.get(postUrl(postId)))
}

export function createCommunityPost(content: string): Promise<CommunityPostVO> {
  return readCommunityResponse(apiClient.post(POSTS_URL, { content }))
}

export function updateCommunityPost(postId: string, content: string): Promise<CommunityPostVO> {
  return readCommunityResponse(apiClient.put(postUrl(postId), { content }))
}

export function deleteCommunityPost(postId: string): Promise<boolean> {
  return readCommunityResponse(apiClient.delete(postUrl(postId)))
}

export function listCommunityComments(postId: string, params: CommunityPageQuery): Promise<CommunityCommentPage> {
  return readCommunityResponse(apiClient.get(`${postUrl(postId)}/comments`, { params }))
}

export function createCommunityComment(postId: string, content: string): Promise<CommunityCommentCreatedVO> {
  return readCommunityResponse(apiClient.post(`${postUrl(postId)}/comments`, { content }))
}

export function deleteCommunityComment(postId: string, commentId: string): Promise<CommunityCommentDeletedVO> {
  return readCommunityResponse(apiClient.delete(`${postUrl(postId)}/comments/${encodeURIComponent(commentId)}`))
}

export function setCommunityPostLiked(postId: string, liked: boolean): Promise<CommunityPostLikeVO> {
  const url = `${postUrl(postId)}/like`
  return readCommunityResponse(liked ? apiClient.put(url) : apiClient.delete(url))
}

export function reportCommunityPostView(postId: string): Promise<CommunityPostViewVO> {
  return readCommunityResponse(apiClient.post(`${postUrl(postId)}/views`))
}
