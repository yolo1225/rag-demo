import axios from 'axios'

const api = axios.create({
<<<<<<< HEAD
  baseURL: 'http://localhost:8081/api', // 本地开发环境直接连接后端
=======
  baseURL: 'http://localhost:8081/api', // ✅ 已带 /api
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  timeout: 300000, // 5分钟超时，适用于大文件上传
  headers: {
    'Content-Type': 'application/json'
  },
  withCredentials: true
})

// 请求拦截器
api.interceptors.request.use(
  config => {
    const tokenStr = localStorage.getItem('token')
    if (tokenStr) {
      try {
<<<<<<< HEAD
        const userInfo = JSON.parse(tokenStr)
        config.headers['Authorization'] = `Bearer ${userInfo.token}`
=======
        const token = JSON.parse(tokenStr)
        config.headers['Authorization'] = `Bearer ${token.id}`
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      } catch (e) {
        console.error('Token解析失败', e)
      }
    }
    return config
  },
  error => Promise.reject(error)
)

// 响应拦截器：直接返回 data
api.interceptors.response.use(
  response => ({ data: response.data, status: response.status }), // ← 包成对象
  error => {
    if (axios.isCancel(error) || error.code === 'ERR_CANCELED') {
      return Promise.reject(error)
    }
    if (error.response) {
      return Promise.reject(error.response.data?.error || '服务器错误')
    }
    return Promise.reject('网络错误，请稍后重试')
  }
)
export default api
