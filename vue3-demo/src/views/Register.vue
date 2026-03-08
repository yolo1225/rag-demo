<template>
  <div class="register-wrap">
    <div class="register-container">
      <div class="left-panel">
        <div class="logo">✨</div>
        <h3 class="slogan">开启全新体验</h3>
        <p class="sub-slogan">加入我们，探索无限可能</p>
        <div class="devices">
          <i class="el-icon-monitor"></i>
          <i class="el-icon-mobile-phone"></i>
          <i class="el-icon-tablet"></i>
        </div>
      </div>
      <div class="right-panel">
        <div class="form-header">
          <h2 class="title">创建新账号</h2>
          <p class="subtitle">填写以下信息开始您的旅程</p>
        </div>
        <el-form :model="form" size="large" @submit.prevent="register" class="register-form">
          <el-form-item>
            <el-input
<<<<<<< HEAD
              v-model="form.username"
=======
              v-model="form.name"
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
              prefix-icon="User"
              placeholder="请输入用户名"
              clearable
              class="custom-input"
            />
          </el-form-item>
          <el-form-item>
            <el-input
<<<<<<< HEAD
              v-model="form.password"
=======
              v-model="form.pwd"
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
              prefix-icon="Lock"
              type="password"
              placeholder="请输入密码"
              clearable
              show-password
              class="custom-input"
            />
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="form.confirmPwd"
              prefix-icon="Lock"
              type="password"
              placeholder="请确认密码"
              clearable
              show-password
              class="custom-input"
            />
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            :loading="loading"
            native-type="submit"
            class="register-btn"
          >
            注册账号
          </el-button>
        </el-form>
        <div class="actions">
          <span>已有账号？</span>
          <span @click="goToLogin" class="login-link">立即登录</span>
        </div>
        <div class="tips">
          <span>用户名长度3-50位，密码长度不少于6位</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../utils/api.js'

const router = useRouter()
const loading = ref(false)
const form = reactive({ 
<<<<<<< HEAD
  username: '', 
  password: '', 
=======
  name: '', 
  pwd: '', 
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  confirmPwd: '' 
})

async function register() {
<<<<<<< HEAD
  if (!form.username || !form.password || !form.confirmPwd) {
=======
  if (!form.name || !form.pwd || !form.confirmPwd) {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    ElMessage.warning('请填写完整信息')
    return
  }
  
<<<<<<< HEAD
  if (form.password !== form.confirmPwd) {
=======
  if (form.pwd !== form.confirmPwd) {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    ElMessage.warning('两次输入的密码不一致')
    return
  }
  
  loading.value = true
  try {
    const res = await api.post('/register', {
<<<<<<< HEAD
      username: form.username,
      password: form.password
=======
      name: form.name,
      pwd: form.pwd
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    })
    
    ElMessage.success('注册成功！正在跳转登录页面...')
    setTimeout(() => {
      router.push('/login')
    }, 1500)
  } catch (e) {
    ElMessage.error(typeof e === 'string' ? e : '注册失败')
  } finally {
    loading.value = false
  }
}

function goToLogin() {
  router.push('/login')
}
</script>

<style scoped>
.register-wrap {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  position: relative;
  overflow: hidden;
}

/* 装饰性背景元素 */
.register-wrap::before {
  content: '';
  position: absolute;
  width: 200px;
  height: 200px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.1);
  top: 10%;
  left: 20%;
  animation: float 6s ease-in-out infinite;
}

.register-wrap::after {
  content: '';
  position: absolute;
  width: 150px;
  height: 150px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.15);
  bottom: 15%;
  right: 25%;
  animation: float 8s ease-in-out infinite reverse;
}

@keyframes float {
  0%, 100% {
    transform: translateY(0px);
  }
  50% {
    transform: translateY(-20px);
  }
}

.register-container {
  display: flex;
  width: 900px;
  height: 550px;
  border-radius: 20px;
  overflow: hidden;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.3);
  background: white;
  backdrop-filter: blur(10px);
  transition: all 0.3s ease;
  position: relative;
  z-index: 10;
}

.register-container:hover {
  box-shadow: 0 25px 70px rgba(0, 0, 0, 0.4);
  transform: translateY(-5px);
}

.left-panel {
  width: 45%;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  color: white;
  padding: 40px;
  position: relative;
  overflow: hidden;
}

.left-panel::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: url('data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100"><defs><pattern id="grid" width="10" height="10" patternUnits="userSpaceOnUse"><path d="M 10 0 L 0 0 0 10" fill="none" stroke="rgba(255,255,255,0.1)" stroke-width="0.5"/></pattern></defs><rect width="100" height="100" fill="url(%23grid)"/></svg>');
  opacity: 0.3;
}

.logo {
  font-size: 100px;
  margin-bottom: 30px;
  animation: pulse 2s ease-in-out infinite;
  z-index: 1;
}

@keyframes pulse {
  0%, 100% {
    transform: scale(1);
  }
  50% {
    transform: scale(1.05);
  }
}

.slogan {
  font-size: 28px;
  font-weight: 600;
  margin-bottom: 10px;
  text-align: center;
  z-index: 1;
}

.sub-slogan {
  font-size: 16px;
  opacity: 0.9;
  margin-bottom: 40px;
  text-align: center;
  z-index: 1;
}

.devices {
  display: flex;
  justify-content: space-around;
  width: 100%;
  font-size: 40px;
  z-index: 1;
}

.devices i {
  transition: transform 0.3s ease;
}

.devices i:hover {
  transform: scale(1.2);
}

.right-panel {
  width: 55%;
  background: white;
  padding: 60px 50px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.form-header {
  text-align: center;
  margin-bottom: 40px;
}

.title {
  font-size: 32px;
  font-weight: 700;
  color: #2d3748;
  margin-bottom: 10px;
}

.subtitle {
  font-size: 16px;
  color: #718096;
}

.register-form {
  width: 100%;
}

.custom-input {
  border-radius: 12px;
  border: 2px solid #e2e8f0;
  transition: all 0.3s ease;
  font-size: 16px;
}

.custom-input:focus {
  border-color: #667eea;
  box-shadow: 0 0 0 3px rgba(102, 126, 234, 0.1);
}

.register-btn {
  width: 100%;
  height: 50px;
  border-radius: 12px;
  font-size: 18px;
  font-weight: 600;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border: none;
  transition: all 0.3s ease;
  margin-top: 10px;
}

.register-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 20px rgba(102, 126, 234, 0.4);
  background: linear-gradient(135deg, #5a6fd8 0%, #6a408e 100%);
}

.register-btn:active {
  transform: translateY(0);
}

.actions {
  display: flex;
  justify-content: center;
  margin-top: 25px;
  font-size: 15px;
  color: #718096;
}

.login-link {
  color: #667eea;
  font-weight: 600;
  margin-left: 5px;
  cursor: pointer;
  transition: color 0.3s ease;
}

.login-link:hover {
  color: #5a6fd8;
  text-decoration: underline;
}

.tips {
  margin-top: 20px;
  text-align: center;
  color: #a0aec0;
  font-size: 13px;
}

/* 响应式设计 */
@media (max-width: 968px) {
  .register-container {
    width: 90%;
    height: auto;
    flex-direction: column;
  }
  
  .left-panel, .right-panel {
    width: 100%;
  }
  
  .left-panel {
    padding: 40px 20px;
    min-height: 300px;
  }
  
  .right-panel {
    padding: 40px 30px;
  }
  
  .title {
    font-size: 28px;
  }
}

@media (max-width: 480px) {
  .register-wrap::before,
  .register-wrap::after {
    display: none;
  }
  
  .right-panel {
    padding: 30px 20px;
  }
  
  .logo {
    font-size: 80px;
  }
  
  .slogan {
    font-size: 24px;
  }
  
  .devices {
    font-size: 30px;
  }
}
</style>