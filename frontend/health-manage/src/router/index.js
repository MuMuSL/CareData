import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'

const routes = [
  {
    path: '/auth',
    component: () => import('@/views/auth/AuthLayout.vue'),
    children: [
      { path: 'login',    name: 'Login',    component: () => import('@/views/auth/LoginView.vue') },
      { path: 'register', name: 'Register', component: () => import('@/views/auth/RegisterView.vue') }
    ]
  },
  {
    path: '/',
    component: () => import('@/views/dashboard/MainLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      { path: '',        name: 'Home',    component: () => import('@/views/dashboard/HomeView.vue') },
      { path: 'monitor', name: 'Monitor', component: () => import('@/views/dashboard/MonitorView.vue') },
      { path: 'weekly',  name: 'Weekly',  component: () => import('@/views/weekly/WeeklyView.vue') },
      { path: 'report',  name: 'Report',  component: () => import('@/views/report/ReportView.vue') },
      { path: 'alert',   name: 'Alert',   component: () => import('@/views/dashboard/AlertView.vue') },
      { path: 'profile', name: 'Profile', component: () => import('@/views/dashboard/ProfileView.vue') }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const userStore = useUserStore()
  if (to.meta.requiresAuth && !userStore.token) {
    next('/auth/login')
  } else if (to.path === '/auth/login' && userStore.token) {
    next('/')
  } else {
    next()
  }
})

export default router