import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '@/utils/storage'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: { title: '登录', noAuth: true },
  },
  {
    path: '/',
    component: () => import('@/components/AppLayout.vue'),
    redirect: '/generate',
    children: [
      {
        path: 'generate',
        name: 'Generate',
        component: () => import('@/views/question/generate.vue'),
        meta: { title: '生成面试题' },
      },
      {
        path: 'history',
        name: 'History',
        component: () => import('@/views/question/history.vue'),
        meta: { title: '历史试题' },
      },
      {
        path: 'favorite',
        name: 'Favorite',
        component: () => import('@/views/question/favorite.vue'),
        meta: { title: '我的收藏' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

/**
 * 路由守卫：未登录时跳转到登录页
 */
router.beforeEach((to, _from, next) => {
  // 动态设置页面标题
  if (to.meta.title) {
    document.title = to.meta.title + ' - AI面试题生成平台'
  }

  // 免登录页面直接放行
  if (to.meta.noAuth) {
    next()
    return
  }

  // 校验登录态
  const token = getToken()
  if (!token) {
    next({ name: 'Login', query: { redirect: to.fullPath } })
    return
  }

  next()
})

export default router
