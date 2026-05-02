import { apiClient, type AxiosResponse } from '@/utils/request'
import type {
  ApiResponse,
  ClassMemberOperationRequest,
  ClassMemberPageRequest,
  ClassMemberRemarkRequest,
  ClassMemberVO,
  ClassroomCreateRequest,
  ClassroomJoinRequest,
  ClassroomPageRequest,
  ClassroomUpdateRequest,
  ClassroomVO,
  MyClassRemarkRequest,
  PageResult
} from '@/types'

export function createClassroom(
  data: ClassroomCreateRequest
): Promise<AxiosResponse<ApiResponse<ClassroomVO>>> {
  return apiClient.post('/classroom/create', data)
}

export function getCreatedClassrooms(
  data: ClassroomPageRequest
): Promise<AxiosResponse<ApiResponse<PageResult<ClassroomVO>>>> {
  return apiClient.post('/classroom/teacher/list', data)
}

export function updateClassroom(
  data: ClassroomUpdateRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.put('/classroom/update', data)
}

export function getClassStudents(
  classId: string,
  data: ClassMemberPageRequest
): Promise<AxiosResponse<ApiResponse<PageResult<ClassMemberVO>>>> {
  return apiClient.post(`/classroom/${classId}/students`, data)
}

export function getClassroomDetail(
  classId: string
): Promise<AxiosResponse<ApiResponse<ClassroomVO>>> {
  return apiClient.get(`/classroom/detail/${classId}`)
}

export function removeStudent(
  data: ClassMemberOperationRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/remove-student', data)
}

export function disableClassroom(classId: string): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/disable', { classId })
}

export function enableClassroom(classId: string): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/enable', { classId })
}

export function deleteClassroom(classId: string): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/delete', { classId })
}

export function joinClassroom(
  data: ClassroomJoinRequest
): Promise<AxiosResponse<ApiResponse<ClassroomVO>>> {
  return apiClient.post('/classroom/join', data)
}

export function getClassroomByCode(code: string): Promise<AxiosResponse<ApiResponse<ClassroomVO>>> {
  return apiClient.get(`/classroom/code/${code}`)
}

export function getJoinedClassrooms(
  data: ClassroomPageRequest
): Promise<AxiosResponse<ApiResponse<PageResult<ClassroomVO>>>> {
  return apiClient.post('/classroom/my/list', data)
}

export function exitClassroom(classId: string): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/exit', { classId })
}

export function updateTeacherRemark(
  data: ClassMemberRemarkRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/teacher-remark', data)
}

export function updateMyClassRemark(
  data: MyClassRemarkRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/my-remark', data)
}

export function setAssistant(
  data: ClassMemberOperationRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/assistant/set', data)
}

export function cancelAssistant(
  data: ClassMemberOperationRequest
): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/classroom/assistant/cancel', data)
}
