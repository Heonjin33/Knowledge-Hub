export type CommunityPostScope = 'all' | 'mine'
export type CommunityPostFormat = 'PLAIN' | 'MARKDOWN'
export type CommunityCommentSort = 'latest' | 'hot'

export interface CommunityPageQuery {
  pageNum: number
  pageSize: number
}

export interface CommunityPostQuery extends CommunityPageQuery {
  scope: CommunityPostScope
}

export interface CommunityCommentQuery extends CommunityPageQuery {
  sort: CommunityCommentSort
}

export interface CommunityPostVO {
  id: string
  authorId: string
  authorNickname: string | null
  authorAvatar: string | null
  contentFormat: CommunityPostFormat
  title: string | null
  summary: string
  createTime: string
  updateTime: string
  canEdit: boolean
  canDelete: boolean
  commentCount: string
  likeCount: string
  viewCount: string
  likedByMe: boolean
}

export interface CommunityPostDetailVO extends CommunityPostVO {
  content: string
}

export interface CommunityPostListItemVO extends CommunityPostVO {
  topComment: CommunityTopCommentVO | null
}

export interface CommunityTopCommentVO {
  id: string
  authorNickname: string | null
  content: string
}

export type CommunityPostWrite = { content: string } & (
  { contentFormat?: 'PLAIN'; title?: null } | { contentFormat: 'MARKDOWN'; title: string }
)

export type CommunityPostUpdate = Partial<Omit<CommunityPostVO, 'id'>> &
  Partial<Pick<CommunityPostDetailVO, 'content'> & Pick<CommunityPostListItemVO, 'topComment'>>

interface CommunityPage<T> {
  records: T[]
  // 分页字段和雪花 ID 一样，服务端按字符串序列化 Long。
  total: string
  size: string
  current: string
  pages: string
}

export type CommunityPostPage = CommunityPage<CommunityPostListItemVO>
export type CommunityCommentPage = CommunityPage<CommunityCommentVO> & {
  topComment: CommunityTopCommentVO | null
}

export interface CommunityCommentVO {
  id: string
  postId: string
  authorId: string
  authorNickname: string | null
  authorAvatar: string | null
  content: string
  createTime: string
  canDelete: boolean
  likeCount: string
  likedByMe: boolean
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

export interface CommunityImageUploadVO {
  imageId: string
  url: string
  expireTime: string
}
