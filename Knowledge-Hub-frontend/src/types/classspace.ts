import type { ClassMemberVO } from './classroom'

export interface ClassSharedFileVO {
  id: string
  classId: string
  uploaderId: string
  uploaderName?: string | null
  uploaderAvatar?: string | null
  originalName: string
  contentType?: string | null
  fileSize: number
  description?: string | null
  downloadUrl: string
  previewUrl?: string | null
  createTime: string
}

export interface ClassAnnouncementVO {
  id: string
  classId: string
  publisherId: string
  publisherName?: string | null
  publisherAvatar?: string | null
  title: string
  content: string
  pinned: number
  publishTime: string
  status: number
  read: boolean
  readCount: number
  unreadCount: number
  createTime: string
  updateTime: string
}

export interface AnnouncementReadStatusVO {
  announcementId: string
  readCount: number
  unreadCount: number
  readMembers: ClassMemberVO[]
  unreadMembers: ClassMemberVO[]
}

export interface AnnouncementCreateRequest {
  classId: string
  title: string
  content: string
  pinned?: number
  publishTime?: string | null
}

export interface AnnouncementUpdateRequest {
  announcementId: string
  title: string
  content: string
  pinned?: number
  publishTime?: string | null
}

export interface ClassCalendarEventVO {
  id: string
  classId: string
  creatorId: string
  creatorName?: string | null
  creatorAvatar?: string | null
  title: string
  content?: string | null
  eventType: string
  startTime: string
  endTime?: string | null
  relatedId?: string | null
  createTime: string
}

export interface CalendarEventSaveRequest {
  eventId?: string
  classId?: string
  title: string
  content?: string
  eventType?: string
  startTime: string
  endTime?: string | null
  relatedId?: string | null
}
