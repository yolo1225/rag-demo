import { createRouter, createWebHistory } from 'vue-router'
import Login from '@/views/Login.vue'
import Register from '@/views/Register.vue'
import Chat from '@/views/chat.vue'
import KbList from '@/views/KbList.vue'
import Upload from '@/views/Upload.vue'
import UserList from '@/views/User.vue'
import FileSegments from '@/views/FileSegments.vue'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: Login
  },
  {
    path: '/register',
    name: 'Register',
    component: Register
  },
  {
    path: '/chat',
    name: 'Chat',
    component: Chat
  },
  {
    path: '/kb',
    name: 'KbList',
    component: KbList
  },
  {
    path: '/kb/:kbId/files',
    name: 'KbFiles',
    component: Upload,
    props: true
  },
  {
    path: '/kb/:kbId/files/:fileId/segments',
    name: 'FileSegments',
    component: FileSegments,
    props: true
  },
  {
    path: '/user',
    name: 'UserList',
    component: UserList
  },
  {
    path: '/',
    redirect: '/login'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

export default router