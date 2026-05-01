import { apiClient, type AxiosResponse } from '@/utils/request'
import type { ApiResponse, LoginUserVO, UserInformationVO, AccountLoginRequest, EmailLoginRequest, RegisterRequest, SendCodeRequest, UpdateProfileRequest, UpdatePasswordRequest, ForgetPasswordRequest } from '@/types'

/* 用户注册 */
export function register(data: RegisterRequest): Promise<AxiosResponse<ApiResponse<number>>> {
  return apiClient.post('/user/register', data)
}

/* 账号密码登录 */
export function loginByAccount(data: AccountLoginRequest): Promise<AxiosResponse<ApiResponse<LoginUserVO>>> {
  return apiClient.post('/user/loginByAccount', data)
}

/* 邮箱验证码登录 */
export function loginByEmail(data: EmailLoginRequest): Promise<AxiosResponse<ApiResponse<LoginUserVO>>> {
  return apiClient.post('/user/loginByEmail', data)
}

/* 获取当前登录用户 */
export function getLoginUser(): Promise<AxiosResponse<ApiResponse<LoginUserVO>>> {
  return apiClient.get('/user/get/login')
}

/* 获取个人完整信息 */
export function getUserProfile(): Promise<AxiosResponse<ApiResponse<UserInformationVO>>> {
  return apiClient.get('/user/get')
}

/* 修改个人信息 */
export function updateProfile(data: UpdateProfileRequest): Promise<AxiosResponse<ApiResponse<UserInformationVO>>> {
  return apiClient.put('/user/update', data)
}

/* 修改密码 */
export function updatePassword(data: UpdatePasswordRequest): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.put('/user/update/password', data)
}

/* 找回密码 */
export function forgetPassword(data: ForgetPasswordRequest): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.put('/user/forget/password', data)
}

/* 用户注销 */
export function logout(): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/user/logout')
}

/* 发送邮箱验证码 */
export function sendCode(data: SendCodeRequest): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/email/sendCode', data)
}

/* 发送修改密码验证码（后端自动从Session获取邮箱） */
export function sendChangePasswordCode(): Promise<AxiosResponse<ApiResponse<boolean>>> {
  return apiClient.post('/user/sendCode/changePassword')
}

/* 上传头像 */
export function uploadAvatar(file: File): Promise<AxiosResponse<ApiResponse<string>>> {
  const formData = new FormData()
  formData.append('file', file)
  return apiClient.post('/file/upload/avatar', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}
