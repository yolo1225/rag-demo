<template>
  <el-container style="height:100vh">
    <el-header style="background:#409eff;color:#fff;display:flex;align-items:center">
      <span style="margin-right:auto">知识库系统</span>
      <span v-if="user">{{ user.name }}</span>
      <el-button text @click="logout" v-if="user">退出</el-button>
    </el-header>
    <el-main>
      <router-view />
    </el-main>
  </el-container>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
const router = useRouter()
const user = computed(() => {
  try { return JSON.parse(localStorage.token) } catch { return null }
})
function logout() {
  localStorage.removeItem('token')
  router.push('/login')
}
</script>