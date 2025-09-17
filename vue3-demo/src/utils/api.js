import axios from 'axios'

const api = axios.create({
  baseURL: 'http://localhost:8080/api',
  timeout: 5000,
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
        const token = JSON.parse(tokenStr)
        // 根据后端期望的格式设置认证头
        config.headers['Authorization'] = `Bearer ${token.id}`
      } catch (e) {
        console.error('Token解析失败', e)
      }
    }
    return config
  },
  error => {
    return Promise.reject(error)
  }
)

// 响应拦截器
api.interceptors.response.use(
  response => {
    return response.data
  },
  error => {
    if (error.response) {
      // 服务器返回了错误状态码
      const { data } = error.response
      return Promise.reject(data.error || '服务器错误')
    } else {
      // 请求被取消或网络错误
      return Promise.reject('网络错误，请稍后重试')
    }
  }
)

export default api