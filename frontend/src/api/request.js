import axios from 'axios'
import { toast } from '../utils/toast'

const service = axios.create({
  baseURL: '/api',
  timeout: 15000
})

service.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) config.headers.satoken = token
  return config
})

service.interceptors.response.use(
  response => {
    const res = response.data
    if (res.code !== 200) {
      if (res.code === 401) {
        // Auth error - don't toast, let caller handle
        return Promise.reject(new Error('AUTH'))
      }
      toast(res.message || '请求失败', 'error')
      return Promise.reject(new Error(res.message))
    }
    return res
  },
  error => {
    if (error.message === 'AUTH') {
      return Promise.reject(error)
    }
    if (error.response) {
      if (error.response.status === 401) {
        localStorage.removeItem('token')
        localStorage.removeItem('user')
        localStorage.removeItem('userId')
        window.location.href = '/login'
      } else if (error.response.status === 429) {
        toast('请求过于频繁', 'warning')
      } else {
        toast('服务异常，请稍后再试', 'error')
      }
    } else if (error.code === 'ECONNABORTED') {
      toast('请求超时，请稍后重试', 'error')
    } else if (error.message !== 'AUTH') {
      toast('网络异常，请检查连接', 'error')
    }
    return Promise.reject(error)
  }
)

export default service
