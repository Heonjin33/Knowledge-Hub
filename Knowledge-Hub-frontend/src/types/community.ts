export type CommunityPostScope = 'all' | 'mine'

export interface CommunityPageQuery {
  pageNum: number
  pageSize: number
}

export interface CommunityPostQuery extends CommunityPageQuery {
  scope: CommunityPostScope
}

export interface CommunityPostVO {
  id: string
  authorId: string
  authorNickname: string | null
  authorAvatar: string | null
  content: string
  createTime: string
  updateTime: string
  canEdit: boolean
  canDelete: boolean
  commentCount: string
  likeCount: string
  viewCount: string
  likedByMe: boolean
}

export type CommunityPostUpdate = Partial<Omit<CommunityPostVO, 'id'>>

interface CommunityPage<T> {
  records: T[]
  // 分页字段和雪花 ID 一样，服务端按字符串序列化 Long。
  total: string
  size: string
  current: string
  pages: string
}

export type CommunityPostPage = CommunityPage<CommunityPostVO>
export type CommunityCommentPage = CommunityPage<CommunityCommentVO>

export interface CommunityCommentVO {
  id: string
  postId: string
  authorId: string
  authorNickname: string | null
  authorAvatar: string | null
  content: string
  createTime: string
  canDelete: boolean
}

export interface CommunityCommentDeletedVO {
  commentCount: string
}

export interface CommunityCommentCreatedVO {
  comment: CommunityCommentVO
  commentCount: string
}

export interface CommunityPostLikeVO {
  likedByMe: boolean
  likeCount: string
}

export interface CommunityPostViewVO {
  viewCount: string
}
