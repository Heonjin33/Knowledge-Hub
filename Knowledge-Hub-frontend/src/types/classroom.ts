export interface ClassroomVO {
  id: string
  name: string
  code: string
  joinPassword?: string
  teacherId: string
  teacherName?: string | null
  teacherAvatar?: string | null
  description?: string | null
  coverUrl?: string | null
  studentCount: number
  maxStudentCount?: number | null
  joinEnabled: number
  joinExpireTime?: string | null
  status: number
  memberRole?: number | null
  memberStatus?: number | null
  remark?: string | null
  createTime: string
  updateTime: string
}

export interface ClassMemberVO {
  id: string
  classId: string
  userId: string
  account?: string
  nickname?: string
  avatar?: string | null
  userRole?: string
  memberRole: number
  status: number
  remark?: string | null
  joinTime: string
  leaveTime?: string | null
}

export interface ClassroomCreateRequest {
  name: string
  description?: string
  coverUrl?: string
  maxStudentCount?: number | null
  joinEnabled?: number
  joinPassword?: string
  joinExpireTime?: string | null
}

export interface ClassroomUpdateRequest extends ClassroomCreateRequest {
  classId: string
  updateJoinExpireTime?: boolean
}

export interface ClassroomJoinRequest {
  code: string
  joinPassword: string
}

export interface ClassroomPageRequest {
  pageNum: number
  pageSize: number
  keyword?: string
  status?: number
}

export interface ClassMemberPageRequest {
  pageNum: number
  pageSize: number
  keyword?: string
}

export interface ClassMemberOperationRequest {
  classId: string
  userId: string
}

export interface ClassMemberRemarkRequest extends ClassMemberOperationRequest {
  remark?: string
}

export interface MyClassRemarkRequest {
  classId: string
  remark?: string
}
