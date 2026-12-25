<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { ArrowLeft, ArrowRight, Back, Bell, Calendar, Clock, Fold, House, OfficeBuilding, Odometer, SwitchButton, Tickets } from '@element-plus/icons-vue'
import BrandMark from '@/components/BrandMark.vue'
import { getAdminOverview } from '@/api'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const mobileOpen = ref(false)
const pendingCount = ref(0)
const title = computed(() => route.meta.title || '管理后台')
const today = new Intl.DateTimeFormat('zh-CN', { year: 'numeric', month: 'long', day: 'numeric', weekday: 'long' }).format(new Date())
const avatarChar = computed(() => (auth.user?.nickname || auth.user?.username || '管').slice(0, 1))
const menu = computed(() => [
  { to: '/admin', label: '运营总览', icon: Odometer, exact: true },
  { to: '/admin/reports', label: '余位上报审核', icon: Tickets, badge: pendingCount.value },
  { to: '/admin/lots', label: '停车场管理', icon: OfficeBuilding },
  { to: '/admin/holidays', label: '节假日配置', icon: Calendar },
])

async function loadPending() {
  try { const data = await getAdminOverview(); pendingCount.value = data.pendingReportCount || 0 } catch { /* 总览请求失败由各页面自行展示 */ }
}

async function logout() {
  try {
    await ElMessageBox.confirm('确定退出管理工作台吗？', '退出登录', { confirmButtonText: '退出', cancelButtonText: '留下', type: 'warning' })
  } catch { return }
  auth.logout()
  router.push('/login')
}

watch(() => route.fullPath, () => { mobileOpen.value = false; loadPending() })
onMounted(async () => {
  loadPending()
  try {
    const me = await auth.fetchMe()
    if (me?.role !== 'ADMIN') router.replace('/')
  } catch (err) {
    if (err.status === 401) router.replace({ path: '/login', query: { redirect: route.fullPath } })
  }
})
</script>

<template>
  <div class="admin-root">
    <div v-if="mobileOpen" class="admin-mask" @click="mobileOpen = false"></div>
    <aside class="admin-side" :class="{ 'is-open': mobileOpen }" aria-label="管理后台导航">
      <div class="admin-brand">
        <RouterLink to="/admin" class="brand-row" aria-label="姑苏停管理后台"><BrandMark :size="39" light :label="false" /><div><strong>姑苏停 · 管理台</strong><small>GUSU PARKING STUDIO</small></div></RouterLink>
      </div>
      <div class="admin-side-label">WORKSPACE · 运营工作区</div>
      <nav class="admin-menu">
        <RouterLink v-for="item in menu" :key="item.to" :to="item.to" :class="{ active: (item.exact ? route.path === '/admin' : route.path.startsWith(item.to)) }">
          <el-icon><component :is="item.icon" /></el-icon><span>{{ item.label }}</span><em v-if="item.badge" class="menu-badge">{{ item.badge > 99 ? '99+' : item.badge }}</em>
        </RouterLink>
      </nav>
      <div class="admin-side-spacer"></div>
      <div class="admin-side-note"><span>今日值班手记</span><p>一次及时审核，能让一位远道而来的车主少绕一段路。感谢你认真对待每一条现场分享。</p></div>
      <div class="admin-side-links"><RouterLink to="/"><el-icon><House /></el-icon>返回前台</RouterLink><RouterLink to="/account"><el-icon><Back /></el-icon>个人中心</RouterLink></div>
    </aside>

    <div class="admin-workspace">
      <header class="admin-topbar">
        <button type="button" class="admin-mobile-trigger" aria-label="打开导航菜单" @click="mobileOpen = true"><el-icon><Fold /></el-icon></button>
        <div class="admin-breadcrumb"><span>管理后台</span><el-icon><ArrowRight /></el-icon><b>{{ title }}</b></div>
        <div class="admin-top-right">
          <span class="admin-today"><el-icon><Clock /></el-icon>{{ today }}</span>
          <div class="admin-identity"><span class="admin-avatar">{{ avatarChar }}</span><div><small>平台管理员</small><strong>{{ auth.user?.nickname || auth.user?.username || '管理员' }}</strong></div></div>
          <button type="button" class="admin-action-link danger" title="退出登录" @click="logout"><el-icon><SwitchButton /></el-icon><span>退出</span></button>
        </div>
      </header>
      <main class="admin-main"><RouterView /></main>
    </div>
  </div>
</template>

<style scoped>
.admin-brand a { display: block; }
.admin-menu a.active { color: #fceaed; background: linear-gradient(100deg, rgba(235, 201, 196,.20), rgba(235, 201, 196,.08)); border-color: rgba(233, 200, 195,.17); box-shadow: inset 3px 0 0 #cd9f98; }
.admin-menu a.active .el-icon { color: #ddb1ab; }
.admin-menu em { font-style: normal; }
.admin-brand :deep(.brand-mark) { flex-shrink: 0; }
.admin-mobile-trigger .el-icon { font-size: 18px; }
</style>
