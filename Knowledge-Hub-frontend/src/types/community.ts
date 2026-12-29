export type CommunityPostScope = 'all' | 'mine'

export interface CommunityPostQuery {
  scope: CommunityPostScope
  pageNum: number
  pageSize: number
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

export interface CommunityPostPage {
  records: CommunityPostVO[]
  // 分页字段和雪花 ID 一样，服务端按字符串序列化 Long。
  total: string
  size: string
  current: string
  pages: string
}
