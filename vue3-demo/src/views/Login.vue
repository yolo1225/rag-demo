<template>
  <div class="box">
    
    <el-input v-model="form.name" placeholder="账号" />
    <el-input v-model="form.pwd" type="password" placeholder="密码" />
    <el-button type="primary" @click="login">登录</el-button>
  </div>
</template>

<script setup>
import { reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../utils/api.js'

const router = useRouter()
const form = reactive({ name: '', pwd: '' })

async function login() {
  try {
    const response = await api.post('/login', form)
    localStorage.token = JSON.stringify({...response.user, name: form.name})   // 确保包含name字段
    ElMessage.success(`欢迎 ${form.name} 登录成功`)
    router.push('/upload')
  } catch (error) {
    ElMessage.error(error || '登录失败')
  }
}
</script>

<style scoped>
.box{width:300px;margin:100px auto;}
</style>