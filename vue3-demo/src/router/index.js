import { createRouter, createWebHistory } from 'vue-router'
import Login from '../views/Login.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: Login, meta: { title: '登录' } },
    { path: '/', redirect: '/upload' },
    {
      path: '/upload',
      component: () => import('../views/Upload.vue'),
      meta: { title: '文档上传', needLogin: true }
    },
    {
      path: '/user',
      component: () => import('../views/User.vue'),
      meta: { title: '用户管理', needLogin: true, role: ['super'] }
    }
  ]
})

// 极简守卫
router.beforeEach((to, from, next) => {
  const token = localStorage.token
  if (to.meta.needLogin && !token) return next('/login')
  if (to.meta.role) {
    const user = JSON.parse(token || '{}')
    if (!to.meta.role.includes(user.role)) return next('/upload')
  }
  next()
})

export default router