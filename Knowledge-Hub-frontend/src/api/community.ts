import { ApiError, apiClient, type AxiosResponse } from '@/utils/request'
import type {
  ApiResponse,
  CommunityCommentCreatedVO,
  CommunityCommentDeletedVO,
  CommunityCommentPage,
  CommunityCommentQuery,
  CommunityImageUploadVO,
  CommunityPostDetailVO,
  CommunityPostLikeVO,
  CommunityPostPage,
  CommunityPostQuery,
  CommunityPostViewVO,
  CommunityPostWrite,
} from '@/types'

const POSTS_URL = '/community/posts'

function postUrl(postId: string) {
  return `${POSTS_URL}/${encodeURIComponent(postId)}`
}

async function readCommunityResponse<T>(
  request: Promise<AxiosResponse<ApiResponse<T>>>, redirectOnAuthError = true,
): Promise<T> {
  try {
    return (await request).data.data
  } catch (error) {
    // 登录过期也可能通过 HTTP 200 和业务错误码返回。
    if (redirectOnAuthError && error instanceof ApiError && error.code === 40100) {
      window.location.replace('/login')
    }
    throw error
  }
}

export function listCommunityPosts(params: CommunityPostQuery): Promise<CommunityPostPage> {
  return readCommunityResponse(apiClient.get(POSTS_URL, { params }))
}

export function getCommunityPost(postId: string): Promise<CommunityPostDetailVO> {
  return readCommunityResponse(apiClient.get(postUrl(postId)))
}

export function createCommunityPost(body: CommunityPostWrite): Promise<CommunityPostDetailVO> {
  const keepDraft = body.contentFormat === 'MARKDOWN'
  return readCommunityResponse(apiClient.post(POSTS_URL, body, { preserveOnAuthError: keepDraft }), !keepDraft)
}

export function updateCommunityPost(postId: string, body: CommunityPostWrite): Promise<CommunityPostDetailVO> {
  const keepDraft = body.contentFormat === 'MARKDOWN'
  return readCommunityResponse(apiClient.put(postUrl(postId), body, { preserveOnAuthError: keepDraft }), !keepDraft)
}

export function deleteCommunityPost(postId: string): Promise<boolean> {
  return readCommunityResponse(apiClient.delete(postUrl(postId)))
}

export function listCommunityComments(postId: string, params: CommunityCommentQuery): Promise<CommunityCommentPage> {
  return readCommunityResponse(apiClient.get(`${postUrl(postId)}/comments`, { params }))
}

export function createCommunityComment(postId: string, content: string): Promise<CommunityCommentCreatedVO> {
  return readCommunityResponse(apiClient.post(`${postUrl(postId)}/comments`, { content }))
}

function commentUrl(postId: string, commentId: string) {
  return `${postUrl(postId)}/comments/${encodeURIComponent(commentId)}`
}

export function deleteCommunityComment(postId: string, commentId: string): Promise<CommunityCommentDeletedVO> {
  return readCommunityResponse(apiClient.delete(commentUrl(postId, commentId)))
}

export function setCommunityCommentLiked(postId: string, commentId: string, liked: boolean): Promise<CommunityPostLikeVO> {
  const url = `${commentUrl(postId, commentId)}/like`
  return readCommunityResponse(liked ? apiClient.put(url) : apiClient.delete(url))
}

export function setCommunityPostLiked(postId: string, liked: boolean): Promise<CommunityPostLikeVO> {
  const url = `${postUrl(postId)}/like`
  return readCommunityResponse(liked ? apiClient.put(url) : apiClient.delete(url))
}

export function reportCommunityPostView(postId: string): Promise<CommunityPostViewVO> {
  return readCommunityResponse(apiClient.post(`${postUrl(postId)}/views`))
}

export function uploadCommunityImage(file: File): Promise<CommunityImageUploadVO> {
  const form = new FormData()
  form.append('file', file)
  return readCommunityResponse(apiClient.post('/file/upload/community-image', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60_000,
    preserveOnAuthError: true,
  }), false)
}
