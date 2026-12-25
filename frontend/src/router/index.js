import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import PublicLayout from '@/layouts/PublicLayout.vue'

const routes = [
  {
    path: '/',
    component: PublicLayout,
    children: [
      { path: '', name: 'home', component: () => import('@/views/HomeView.vue'), meta: { title: '首页' } },
      { path: 'finder', alias: '/find', name: 'finder', component: () => import('@/views/FinderView.vue'), meta: { title: '智慧找位' } },
      { path: 'map', name: 'map', component: () => import('@/views/MapView.vue'), meta: { title: '停车地图' } },
      { path: 'calendar', name: 'calendar', component: () => import('@/views/CalendarView.vue'), meta: { title: '节假日日历' } },
      { path: 'assistant', name: 'assistant', component: () => import('@/views/AssistantView.vue'), meta: { title: '出行助手' } },
      { path: 'lots/:id', name: 'lot-detail', component: () => import('@/views/LotDetailView.vue'), meta: { title: '停车场详情' } },
      { path: 'account', name: 'account', component: () => import('@/views/AccountView.vue'), meta: { title: '个人中心', requiresAuth: true } },
    ],
  },
  { path: '/login', name: 'login', component: () => import('@/views/AuthView.vue'), props: { mode: 'login' }, meta: { title: '登录' } },
  { path: '/register', name: 'register', component: () => import('@/views/AuthView.vue'), props: { mode: 'register' }, meta: { title: '注册' } },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, requiresAdmin: true },
    children: [
      { path: '', name: 'admin-overview', component: () => import('@/views/admin/OverviewView.vue'), meta: { title: '管理总览', requiresAuth: true, requiresAdmin: true } },
      { path: 'reports', name: 'admin-reports', component: () => import('@/views/admin/ReportsView.vue'), meta: { title: '余位审核', requiresAuth: true, requiresAdmin: true } },
      { path: 'lots', name: 'admin-lots', component: () => import('@/views/admin/LotsView.vue'), meta: { title: '停车场管理', requiresAuth: true, requiresAdmin: true } },
      { path: 'holidays', name: 'admin-holidays', component: () => import('@/views/admin/HolidaysView.vue'), meta: { title: '节假日配置', requiresAuth: true, requiresAdmin: true } },
    ],
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash, behavior: 'smooth', top: 90 }
    return { top: 0 }
  },
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    window.dispatchEvent(new CustomEvent('gusu:toast', { detail: { type: 'warning', message: '该页面仅管理员可以访问' } }))
    return { path: '/' }
  }
  if ((to.name === 'login' || to.name === 'register') && auth.isLoggedIn) {
    return auth.isAdmin ? { path: '/admin' } : { path: '/account' }
  }
  return true
})

router.afterEach((to) => {
  const base = '姑苏停 · 苏州节假日智慧停车'
  document.title = to.meta.title ? `${to.meta.title} | ${base}` : base
})

export default router
