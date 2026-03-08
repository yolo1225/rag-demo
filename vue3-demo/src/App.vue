<template>
  <el-container :class="['app-shell', { 'is-auth': isAuthPage }]" style="height: 100vh">
    <!-- 侧边栏 -->
    <el-aside v-if="$route.path !== '/login' && $route.path !== '/register'" width="200px" class="app-aside">
      <div class="aside-header">
        <span class="logo">RAG 知识库系统</span>
      </div>
      <el-menu 
        :default-active="activePath" 
        class="el-menu-vertical" 
        router
        :unique-opened="true"
      >
        <el-menu-item index="/kb">
          <el-icon><collection /></el-icon>
          <span>知识库管理</span>
        </el-menu-item>
        
        <el-menu-item index="/chat">
          <el-icon><chat-line-square /></el-icon>
          <span>在线聊天</span>
        </el-menu-item>
        <el-menu-item v-if="user && user.role === 'super'" index="/user">
          <el-icon><user /></el-icon>
          <span>用户管理</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    
 
    <el-container>
      <!-- 顶部导航栏 -->
      <el-header v-if="$route.path !== '/login' && $route.path !== '/register'" class="app-header">
        <div class="header-content">
          <h1 class="page-title">{{ currentPageTitle }}</h1>
          <div class="user-info">
            <el-dropdown trigger="click">
              <span class="user-avatar">
                <el-avatar size="small" :src="userAvatar">
<<<<<<< HEAD
                  {{ user?.username?.charAt(0) || '游' }}
                </el-avatar>
                <span class="user-name">{{ user?.username || '游客' }}</span>
=======
                  {{ user?.name?.charAt(0) || '游' }}
                </el-avatar>
                <span class="user-name">{{ user?.name || '游客' }}</span>
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="logout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
        </div>
      </el-header>

      <!-- 主内容区域 -->
      <el-main :class="['app-main', { 'is-auth': isAuthPage }]">
        <div v-if="!isAuthPage" class="app-main-inner">
          <router-view />
        </div>
        <router-view v-else />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, watch, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Collection, UploadFilled, ChatLineSquare, User } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { loginEvent } from '@/utils/event.js'
import api from '@/utils/api'
import userPng from '@/assets/avatar/user.png'

const router = useRouter()
const route = useRoute()

watch(loginEvent, () => {})

const isAuthPage = computed(() => route.path === '/login' || route.path === '/register')

const user = computed(() => {
  try {
    const t = localStorage.token
    return t ? JSON.parse(t) : null
  } catch {
    return null
  }
})

const userAvatar = userPng

// 当前激活的路由路径
const activePath = computed(() => {
  // 根据当前路由匹配对应的侧边栏项
  const path = route.path
  if (path.includes('/kb/') && path.includes('/files')) {
    return '/kb/:kbId/files'
  }
  return path
})

// 当前页面标题
const currentPageTitle = computed(() => {
  const path = route.path
  if (path === '/kb') return '知识库管理'
  if (path.includes('/kb/') && path.includes('/files')) return '知识上传'
  if (path === '/chat') return '在线演示'
  if (path === '/user') return '用户管理'
  return 'RAG 知识库系统'
})

function logout() {
  localStorage.removeItem('token')
  loginEvent.value += 1
  router.push('/login')
}

// 知识库选择弹窗相关状态
const showKbSelectDialog = ref(false)
const knowledgeBases = ref([])
const selectedKb = ref(null)
const loadingKbs = ref(false)

// 获取知识库列表
const fetchKnowledgeBases = async () => {
  loadingKbs.value = true
  try {
    const data = await api.get('/kb')
    knowledgeBases.value = Array.isArray(data) ? data : (data?.data ?? [])
  } catch (error) {
    console.error('获取知识库列表失败:', error)
    knowledgeBases.value = []
  } finally {
    loadingKbs.value = false
  }
}

// 处理知识上传点击事件
function handleUploadClick() {
  // 显示知识库选择弹窗
  fetchKnowledgeBases().then(() => {
    // 如果没有知识库，提示用户先创建
    if (knowledgeBases.value.length === 0) {
      ElMessage.warning('请先创建一个知识库')
      router.push('/kb')
      return
    }
    // 显示选择弹窗
    showKbSelectDialog.value = true
  })
  return false // 阻止默认的路由跳转
}

// 选择知识库并跳转
function selectKbAndNavigate() {
  if (selectedKb.value) {
    // 存储选中的知识库ID和名称
    localStorage.setItem('selectedKbId', selectedKb.value.id)
    localStorage.setItem('selectedKbName', selectedKb.value.name)
    // 跳转到知识上传页面
    router.push({ name: 'KbFiles', params: { kbId: selectedKb.value.id }, query: { kbName: selectedKb.value.name } })
    // 关闭弹窗
    showKbSelectDialog.value = false
    selectedKb.value = null
  }
}

// 关闭选择弹窗
function closeKbSelectDialog() {
  showKbSelectDialog.value = false
  selectedKb.value = null
}
</script>

<style scoped>
.app-shell.is-auth {
  background: transparent;
}

/* 侧边栏样式 */
.app-aside {
  background-color: #ffffff;
  color: #fff;
  box-shadow: 2px 0 6px rgba(0, 21, 41, 0.35);
  overflow: hidden;
}
.aside-header {
  padding: 20px;
  text-align: center;
  border-bottom: 1px solid #ffffff;
}
.aside-header .logo {
  font-size: 18px;
  font-weight: bold;
  color: #667eea;
}
.el-menu-vertical {
  border-right: none;
  height: calc(100vh - 60px);
}
.el-menu {
  background-color: #ffffff;
}
.el-menu-item {
  color: rgba(0, 0, 0, 0.65);
  height: 60px;
  line-height: 60px;
  padding: 0 20px;
}
.el-menu-item:hover {
  background-color: #667eea;
  color: #fff;
}
.el-menu-item.is-active {
  background-color: #667eea;
  color: #fff;
}
.el-menu-item__icon {
  margin-right: 10px;
}

/* 顶部导航栏样式 */
.app-header {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  padding: 0 20px;
  box-shadow: 0 8px 20px rgba(102, 126, 234, 0.25);
  z-index: 10;
}
.header-content {
  display: flex;
  justify-content: space-between;
  align-items: center;
  height: 60px;
}
.page-title {
  font-size: 20px;
  font-weight: bold;
  color: #fafafa;
  margin: 0;
}
.user-info {
  display: flex;
  align-items: center;
}
.user-avatar {
  display: flex;
  align-items: center;
  cursor: pointer;
}
.user-avatar .user-name {
  margin-left: 8px;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.9);
}

/* 主内容区域样式 */
.app-main {
  padding: 26px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  position: relative;
  overflow-y: auto;
}

.app-main::before {
  content: '';
  position: absolute;
  width: 200px;
  height: 200px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.1);
  top: 10%;
  left: 20%;
  animation: float 6s ease-in-out infinite;
  pointer-events: none;
}

.app-main::after {
  content: '';
  position: absolute;
  width: 150px;
  height: 150px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.15);
  bottom: 15%;
  right: 25%;
  animation: float 8s ease-in-out infinite reverse;
  pointer-events: none;
}

.app-main.is-auth {
  padding: 0;
  background: transparent;
}

.app-main-inner {
  position: relative;
  z-index: 1;
  max-width: 1260px;
  margin: 0 auto;
}

:deep(.el-card) {
  border: none;
  border-radius: 20px;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.22);
  background: rgba(255, 255, 255, 0.98);
  backdrop-filter: blur(10px);
}

:deep(.el-button--primary) {
  --el-button-bg-color: transparent;
  --el-button-border-color: transparent;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

:deep(.el-button--primary:hover) {
  background: linear-gradient(135deg, #5a6fd8 0%, #6a408e 100%);
}

@keyframes float {
  0%, 100% {
    transform: translateY(0px);
  }
  50% {
    transform: translateY(-20px);
  }
}

/* 知识库选择弹窗样式 */
.kb-select-content {
  max-height: 300px;
  overflow-y: auto;
}

.kb-select-item {
  margin-bottom: 10px;
  padding: 10px;
  border-radius: 4px;
  transition: all 0.3s;
}

.kb-select-item:hover {
  background-color: #f5f7fa;
}

.kb-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.kb-name {
  font-weight: 500;
  font-size: 14px;
}

.kb-desc {
  font-size: 12px;
  color: #606266;
  margin-top: 4px;
}

.no-kb-tip {
  text-align: center;
  color: #606266;
  padding: 40px 0;
}
</style>
