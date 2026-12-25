<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowDown, Menu, SwitchButton, User, Setting } from '@element-plus/icons-vue'
import BrandMark from './BrandMark.vue'
import { useAuthStore } from '@/stores/auth'
import { useFavoritesStore } from '@/stores/favorites'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const favorites = useFavoritesStore()
const scrolled = ref(false)
const mobileOpen = ref(false)

const navs = [
  { label: '首页', path: '/' },
  { label: '智慧找位', path: '/finder' },
  { label: '停车地图', path: '/map' },
  { label: '节假日日历', path: '/calendar' },
  { label: '出行助手', path: '/assistant' },
]

function onScroll() { scrolled.value = window.scrollY > 6 }
onMounted(() => { window.addEventListener('scroll', onScroll, { passive: true }); onScroll() })
onBeforeUnmount(() => window.removeEventListener('scroll', onScroll))
watch(() => route.fullPath, () => { mobileOpen.value = false })

function isActive(path) { return path === '/' ? route.path === '/' : route.path.startsWith(path) }

async function handleCommand(command) {
  if (command === 'logout') {
    auth.logout()
    favorites.clear()
    ElMessage.success('已退出登录')
    if (route.meta.requiresAuth || route.path.startsWith('/admin')) router.push('/')
  } else {
    router.push(command)
  }
}
</script>

<template>
  <header class="site-header" :class="{ scrolled }">
    <div class="container header-inner">
      <RouterLink to="/" class="brand-link" aria-label="姑苏停首页"><BrandMark /></RouterLink>
      <nav class="desktop-nav" aria-label="主导航">
        <RouterLink v-for="item in navs" :key="item.path" :to="item.path" class="nav-link" :class="{ active: isActive(item.path) }">{{ item.label }}</RouterLink>
      </nav>
      <div class="header-actions">
        <template v-if="auth.isLoggedIn">
          <el-dropdown trigger="click" @command="handleCommand">
            <button class="user-chip" type="button" aria-label="打开用户菜单">
              <span class="avatar">{{ auth.displayName.slice(0, 1) }}</span>
              <span class="user-name">{{ auth.displayName }}</span>
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="/account" :icon="User">个人中心</el-dropdown-item>
                <el-dropdown-item v-if="auth.isAdmin" command="/admin" :icon="Setting">管理后台</el-dropdown-item>
                <el-dropdown-item divided command="logout" :icon="SwitchButton">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
        <template v-else>
          <RouterLink :to="{ path: '/login', query: { redirect: route.fullPath } }" class="login-link">登录</RouterLink>
          <RouterLink :to="{ path: '/register', query: { redirect: route.fullPath } }" class="btn btn-primary btn-sm header-register">注册</RouterLink>
        </template>
        <button class="mobile-toggle" type="button" aria-label="打开导航菜单" @click="mobileOpen = true"><el-icon :size="22"><Menu /></el-icon></button>
      </div>
    </div>
  </header>

  <el-drawer v-model="mobileOpen" direction="rtl" size="82%" :with-header="true" title="姑苏停 · 导航">
    <div class="mobile-panel">
      <RouterLink v-for="item in navs" :key="item.path" :to="item.path" class="mobile-link" :class="{ active: isActive(item.path) }">{{ item.label }}</RouterLink>
      <div class="mobile-auth">
        <template v-if="auth.isLoggedIn">
          <div class="mobile-user"><span class="avatar">{{ auth.displayName.slice(0, 1) }}</span><div><strong>{{ auth.displayName }}</strong><small>@{{ auth.user.username }}</small></div></div>
          <RouterLink to="/account" class="btn btn-ghost btn-block">个人中心</RouterLink>
          <RouterLink v-if="auth.isAdmin" to="/admin" class="btn btn-ghost btn-block">管理后台</RouterLink>
          <button class="btn btn-primary btn-block" type="button" @click="handleCommand('logout')">退出登录</button>
        </template>
        <template v-else>
          <RouterLink :to="{ path: '/login', query: { redirect: route.fullPath } }" class="btn btn-primary btn-block">登录</RouterLink>
          <RouterLink :to="{ path: '/register', query: { redirect: route.fullPath } }" class="btn btn-ghost btn-block">注册新用户</RouterLink>
        </template>
      </div>
    </div>
  </el-drawer>
</template>

<style scoped>
.site-header { position: fixed; inset: 0 0 auto 0; z-index: 100; height: var(--header-h); background: rgba(255, 250, 251, 0.94); border-bottom: 1px solid var(--line-soft); backdrop-filter: blur(12px); transition: box-shadow 0.2s, border-color 0.2s; }
.site-header.scrolled { border-bottom-color: var(--line); box-shadow: 0 4px 16px rgba(72, 42, 52, 0.055); }
.header-inner { height: 100%; display: flex; align-items: center; gap: 24px; }
.brand-link { flex-shrink: 0; }
.desktop-nav { display: flex; align-items: center; gap: 2px; margin-left: auto; }
.nav-link { position: relative; padding: 9px 15px; color: var(--ink-2); font-size: 15px; font-weight: 500; border-radius: 8px; transition: color 0.18s, background 0.18s; white-space: nowrap; }
.nav-link:hover { color: var(--jade-deep); background: var(--jade-mist); }
.nav-link.active { color: var(--jade-deep); font-weight: 700; background: var(--jade-soft); }
.header-actions { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.login-link { padding: 8px 8px; font-size: 15px; color: var(--ink-2); font-weight: 600; }
.login-link:hover { color: var(--jade); }
.header-register { height: 38px; }
.user-chip { display: inline-flex; align-items: center; gap: 8px; padding: 4px 10px 4px 4px; border: 1px solid var(--line); background: var(--surface); border-radius: 10px; cursor: pointer; color: var(--ink-2); transition: border-color 0.2s; }
.user-chip:hover { border-color: var(--jade); }
.avatar { width: 32px; height: 32px; display: inline-flex; align-items: center; justify-content: center; border-radius: 8px; background: var(--jade); color: #fff; font-weight: 700; font-size: 15px; flex-shrink: 0; }
.user-name { max-width: 84px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 14px; font-weight: 600; }
.mobile-toggle { display: none; align-items: center; justify-content: center; width: 40px; height: 40px; border: 1px solid var(--line); border-radius: 10px; background: var(--surface); color: var(--ink); cursor: pointer; }
.mobile-panel { display: flex; flex-direction: column; gap: 6px; }
.mobile-link { display: flex; align-items: center; padding: 13px 14px; border-radius: 10px; font-size: 17px; font-weight: 600; color: var(--ink-2); }
.mobile-link.active { background: var(--jade-soft); color: var(--jade-deep); }
.mobile-auth { display: flex; flex-direction: column; gap: 10px; margin-top: 22px; padding-top: 22px; border-top: 1px solid var(--line); }
.mobile-user { display: flex; align-items: center; gap: 12px; margin-bottom: 6px; }
.mobile-user strong { display: block; font-size: 16px; line-height: 1.3; }
.mobile-user small { color: var(--ink-3); }
@media (max-width: 1040px) { .nav-link { padding: 9px 10px; } .header-inner { gap: 16px; } }
@media (max-width: 920px) { .desktop-nav, .login-link, .header-register, .user-chip { display: none; } .header-actions { margin-left: auto; } .mobile-toggle { display: inline-flex; } }
</style>
