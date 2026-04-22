import axios, { AxiosInstance, InternalAxiosRequestConfig, type AxiosResponse, type AxiosError } from 'axios'
import type { ApiResponse } from '@/types'

const API_BASE_URL = '/api'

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
      return Promise.reject(new Error(response.data.message || `请求失败 (${response.data.code})`))
    }
    return response
  },
  (error: AxiosError<ApiResponse>) => {
    if (error.response) {
      const { code, message } = error.response.data || {}
      
      if (code === 40100) {
        window.location.href = '/login'
        return Promise.reject(new Error('请先登录'))
      }
      
      return Promise.reject(new Error(message || `请求失败 (${code})`))
    }
    
    if (error.request) {
      return Promise.reject(new Error('网络连接失败，请检查网络'))
    }
    
    return Promise.reject(error)
  }
)

export { apiClient, type AxiosResponse }
