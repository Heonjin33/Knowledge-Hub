import { apiClient, type AxiosResponse } from '@/utils/request'
import type {
  AnnouncementCreateRequest,
  AnnouncementReadStatusVO,
  AnnouncementUpdateRequest,
  ApiResponse,
  CalendarEventSaveRequest,
  ClassAnnouncementVO,
  ClassCalendarEventVO,
  ClassMemberVO,
  ClassSharedFileVO
} from '@/types'

export function getClassSpaceMembers(
  classId: string
): Promise<AxiosResponse<ApiResponse<ClassMemberVO[]>>> {
  return apiClient.get(`/classroom/space/${classId}/members`)
}

export function uploadClassSharedFile(
  classId: string,
  file: File,
  description?: string
): Promise<AxiosResponse<ApiResponse<ClassSharedFileVO>>> {
  const formData = new FormData()
  formData.append('classId', classId)
  formData.append('file', file)
  if (description) {
    formData.append('description', description)
  }
  return apiClient.post('/classroom/space/files/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export function getClassSharedFiles(
  classId: string
): Promise<AxiosResponse<ApiResponse<ClassSharedFileVO[]>>> {
  return apiClient.get(`/classroom/space/${classId}/files`)
}

export function deleteClassSharedFile(fileId: string): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/space/files/delete', { fileId })
}

export function createClassAnnouncement(
  data: AnnouncementCreateRequest
): Promise<AxiosResponse<ApiResponse<ClassAnnouncementVO>>> {
  return apiClient.post('/classroom/space/announcements/create', data)
}

export function getClassAnnouncements(
  classId: string
): Promise<AxiosResponse<ApiResponse<ClassAnnouncementVO[]>>> {
  return apiClient.get(`/classroom/space/${classId}/announcements`)
}

export function markClassAnnouncementRead(
  announcementId: string
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/space/announcements/read', { announcementId })
}

export function getClassAnnouncementReadStatus(
  announcementId: string
): Promise<AxiosResponse<ApiResponse<AnnouncementReadStatusVO>>> {
  return apiClient.post('/classroom/space/announcements/read-status', { announcementId })
}

export function updateClassAnnouncement(
  data: AnnouncementUpdateRequest
): Promise<AxiosResponse<ApiResponse<ClassAnnouncementVO>>> {
  return apiClient.post('/classroom/space/announcements/update', data)
}

export function withdrawClassAnnouncement(
  announcementId: string
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/space/announcements/withdraw', { announcementId })
}

export function deleteClassAnnouncement(
  announcementId: string
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/space/announcements/delete', { announcementId })
}

export function saveClassCalendarEvent(
  data: CalendarEventSaveRequest
): Promise<AxiosResponse<ApiResponse<ClassCalendarEventVO>>> {
  return apiClient.post('/classroom/space/calendar/save', data)
}

export function getClassCalendarEvents(
  classId: string
): Promise<AxiosResponse<ApiResponse<ClassCalendarEventVO[]>>> {
  return apiClient.get(`/classroom/space/${classId}/calendar`)
}

export function deleteClassCalendarEvent(
  eventId: string
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/space/calendar/delete', { eventId })
}
