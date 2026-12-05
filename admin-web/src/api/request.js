import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

const request = axios.create({
  baseURL: '',
  timeout: 10000
})

request.interceptors.request.use(config => {
  const token = localStorage.getItem('admin_token')
  if (token) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

request.interceptors.response.use(
  res => {
    const body = res.data
    if (body.code === 200) {
      return body.data
    }
    if (body.code === 401 || body.code === 403) {
      ElMessage.error(body.message || '请使用管理员账号登录')
      localStorage.removeItem('admin_token')
      localStorage.removeItem('admin_user')
      router.push('/login')
      return Promise.reject(body)
    }
    ElMessage.error(body.message || '操作失败')
    return Promise.reject(body)
  },
  err => {
    ElMessage.error('无法连接后端服务，请确认 8080 端口已启动')
    return Promise.reject(err)
  }
)

export default request
