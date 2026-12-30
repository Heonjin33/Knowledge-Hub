import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { useUserStore } from '@/stores'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { requiresAuth: false, title: '登录' }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/register/index.vue'),
    meta: { requiresAuth: false, title: '注册' }
  },
  {
    path: '/forgot-password',
    name: 'ForgotPassword',
    component: () => import('@/views/forgot-password/index.vue'),
    meta: { requiresAuth: false, title: '找回密码' }
  },
  {
    path: '/community/articles/new',
    name: 'CommunityArticleNew',
    component: () => import('@/views/community/article.vue'),
    meta: { requiresAuth: true, title: '写文章' }
  },
  {
    path: '/community/posts/:postId/edit',
    name: 'CommunityArticleEdit',
    component: () => import('@/views/community/article.vue'),
    meta: { requiresAuth: true, title: '编辑文章' }
  },
  {
    path: '/',
    component: () => import('@/components/layout/MainLayout.vue'),
    meta: { requiresAuth: true, title: '首页' },
    children: [
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/home/index.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'ai-assistant/:conversationId?',
        name: 'AiAssistant',
        component: () => import('@/views/ai/index.vue'),
        meta: { title: 'AI 助教' }
      },
      {
        path: 'classroom',
        name: 'Classroom',
        component: () => import('@/views/classroom/index.vue'),
        meta: { title: '我的班级' }
      },
      {
        path: 'classroom/:classId',
        name: 'ClassroomDetail',
        component: () => import('@/views/classroom/detail.vue'),
        meta: { title: '班级空间' }
      },
      {
        path: 'community',
        name: 'Community',
        component: () => import('@/views/community/index.vue'),
        meta: { title: '动态广场' }
      },
      {
        path: 'community/posts/:postId',
        name: 'CommunityPostDetail',
        component: () => import('@/views/community/detail.vue'),
        meta: { title: '动态详情' }
      },
      {
        path: 'admin/rag',
        name: 'RagAdmin',
        component: () => import('@/views/admin/rag.vue'),
        meta: { title: 'RAG 知识库', requiresAdmin: true }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人信息' }
      },
      {
        path: 'profile/edit',
        name: 'ProfileEdit',
        component: () => import('@/views/profile/edit.vue'),
        meta: { title: '编辑资料' }
      },
      {
        path: 'profile/password',
        name: 'ChangePassword',
        component: () => import('@/views/profile/password.vue'),
        meta: { title: '修改密码' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to, _from, next) => {
  const userStore = useUserStore()
  const requiresAuth = to.matched.some(record => record.meta.requiresAuth)

  if (requiresAuth) {
    if (!userStore.isLoggedIn) {
      try {
        await userStore.fetchLoginUser()
      } catch {
        window.location.href = '/login'
        return
      }
    }

    if (!userStore.isLoggedIn) {
      window.location.href = '/login'
      return
    }

    if (to.matched.some(record => record.meta.requiresAdmin) && !userStore.isAdmin) {
      window.location.href = '/'
      return
    }
  }

  if (userStore.isLoggedIn && (to.path === '/login' || to.path === '/register' || to.path === '/forgot-password')) {
    window.location.href = '/'
    return
  }

  document.title = `${to.meta.title || '知学'} - 知学·师生智能学习平台`
  next()
})

export default router
