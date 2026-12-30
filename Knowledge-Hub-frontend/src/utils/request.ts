import axios, { AxiosInstance, InternalAxiosRequestConfig, type AxiosResponse, type AxiosError } from 'axios'
import type { ApiResponse } from '@/types'

declare module 'axios' {
  interface AxiosRequestConfig {
    preserveOnAuthError?: boolean
  }
}

const API_BASE_URL = '/api'

class ApiError extends Error {
  constructor(readonly code: number, message: string) {
    super(message)
    this.name = 'ApiError'
  }
}

const apiClient: AxiosInstance = axios.create({
  baseURL: API_BASE_URL,
  timeout: 10000,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json'
  }
})

apiClient.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    return config
  },
  (error: AxiosError) => {
    return Promise.reject(error)
  }
)

apiClient.interceptors.response.use(
  (response: AxiosResponse<ApiResponse>) => {
    if (response.data.code !== 0) {
      return Promise.reject(new ApiError(
        response.data.code, response.data.message || `请求失败 (${response.data.code})`
      ))
    }
    return response
  },
  (error: AxiosError<ApiResponse>) => {
    if (error.response) {
      const { code, message } = error.response.data || {}
      
      if (code === 40100 && !error.config?.preserveOnAuthError) {
        window.location.href = '/login'
        return Promise.reject(new Error('请先登录'))
      }
      
      const errorMessage = message || `请求失败 (${code})`
      return Promise.reject(typeof code === 'number' ? new ApiError(code, errorMessage) : new Error(errorMessage))
    }
    
    if (error.request) {
      return Promise.reject(new Error('网络连接失败，请检查网络'))
    }
    
    return Promise.reject(error)
  }
)

export { ApiError, apiClient, type AxiosResponse }
