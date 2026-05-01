export interface ApiResponse<T = unknown> {
  code: number
  data: T
  message: string
}

export interface LoginUserVO {
  id: number
  account: string
  nickname: string
  avatar: string | null
  role: string
  emailVerified: number
  createTime: string
  updateTime: string
}

export interface UserInformationVO {
  account: string
  nickname: string
  phone: string | null
  email: string
  avatar: string | null
  gender: number
  role: string
  vip_open_time: string | null
  vip_expire_time: string | null
  vip_level: number | null
}

export interface AccountLoginRequest {
  userAccount: string
  userPassword: string
}

export interface EmailLoginRequest {
  email: string
  code: string
}

export interface RegisterRequest {
  userAccount: string
  userPassword: string
  checkPassword: string
  email: string
  code: string
}

export interface SendCodeRequest {
  email: string
  type: 'register' | 'login' | 'changePassword' | 'forgetPassword' | 'bind'
}

export interface UpdateProfileRequest {
  nickname?: string
  phone?: string
  avatar?: string
  gender?: number
}

export interface UpdatePasswordRequest {
  oldPassword: string
  newPassword: string
  confirmNewPassword: string
  code: string
}

export interface ForgetPasswordRequest {
  email: string
  newPassword: string
  confirmNewPassword: string
  code: string
}
