<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Bell, Clock, Document, Location, Search, StarFilled, SwitchButton, User } from '@element-plus/icons-vue'
import PageIntro from '@/components/PageIntro.vue'
import { getMyReports } from '@/api'
import { REPORT_STATUS, crowdLabel, dateTime, hourLabel, priceText, shortDateTime } from '@/utils/format'
import { useAuthStore } from '@/stores/auth'
import { useFavoritesStore } from '@/stores/favorites'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const favorites = useFavoritesStore()
const favoriteBusy = ref(null)
const reportsLoading = ref(true)
const reportsError = ref('')
const reports = ref([])
const reportTotal = ref(0)
const reportPage = ref(1)
const reportSize = 5
const reportsLoaded = ref(false)

const user = computed(() => auth.user || {})
const avatarChar = computed(() => (user.value.nickname || user.value.username || '客').slice(0, 1))
const joinDate = computed(() => dateTime(user.value.createdAt).slice(0, 10))
const pendingCount = computed(() => reports.value.filter((r) => r.status === 'PENDING').length)
const approvedCount = computed(() => reports.value.filter((r) => r.status === 'APPROVED').length)
const roleLabel = computed(() => (auth.isAdmin ? '平台管理员' : '认证车主'))

async function loadReports(page = reportPage.value) {
  reportsLoading.value = true
  reportsError.value = ''
  try {
    const data = await getMyReports({ page, size: reportSize })
    reports.value = data.records || []
    reportTotal.value = data.total || 0
    reportPage.value = data.page || page
    reportsLoaded.value = true
  } catch (err) {
    reportsError.value = err.message || '上报记录加载失败'
  } finally { reportsLoading.value = false }
}

async function loadFavorites() {
  try { await favorites.fetch(true) } catch (err) { ElMessage.error(err.message || '收藏列表加载失败') }
}

async function removeFavorite(lot) {
  if (favoriteBusy.value) return
  favoriteBusy.value = lot.id
  try { await favorites.toggle(lot.id); ElMessage.success(`已取消收藏「${lot.name}」`) } catch (err) { ElMessage.error(err.message || '取消收藏失败') } finally { favoriteBusy.value = null }
}

function logout() {
  auth.logout()
  favorites.clear()
  ElMessage.success('已安全退出，期待下次再会')
  router.push('/')
}

onMounted(async () => {
  if (auth.token) {
    auth.fetchMe().then((me) => {
      if (me && !me) return
    }).catch((err) => {
      if (err.status === 401) router.replace({ path: '/login', query: { redirect: route.fullPath } })
    })
  }
  loadFavorites()
  loadReports(1)
})
</script>

<template>
  <div class="account-page">
    <PageIntro eyebrow="PERSONAL JOURNEY · 我的出行空间" :title="`${auth.displayName}，欢迎回到你的从容角落。`" description="收藏想再去的车场，记录每一次现场分享。你的偏好与贡献，都安放在这里。">
      <template #extra>
        <div class="intro-stats">
          <div><strong>{{ favorites.items.length }}</strong><small>收藏车场</small></div><span></span>
          <div><strong>{{ reportTotal }}</strong><small>累计上报</small></div>
          <span></span>
          <div><strong>{{ user.id ? `No.${String(user.id).padStart(3, '0')}` : '—' }}</strong><small>车主编号</small></div>
        </div>
      </template>
    </PageIntro>

    <div class="container account-body">
      <section class="profile-card paper-card">
        <div class="profile-main">
          <div class="profile-avatar">{{ avatarChar }}<i></i></div>
          <div class="profile-info">
            <div class="profile-name"><h2>{{ user.nickname || user.username }}</h2><span class="role-pill" :class="{ admin: auth.isAdmin }">{{ roleLabel }}</span></div>
            <p class="profile-account"><el-icon><User /></el-icon>@{{ user.username }} <span></span> <el-icon><Clock /></el-icon>{{ joinDate ? `${joinDate} 加入姑苏停` : '姑苏停认证车主' }}</p>
            <p class="profile-motto">“ 慢下来，才看得见苏州的晨雾与灯火。 ”</p>
          </div>
        </div>
        <div class="profile-actions">
          <RouterLink v-if="auth.isAdmin" to="/admin" class="btn btn-primary btn-sm"><el-icon><Document /></el-icon>进入管理后台</RouterLink>
          <RouterLink to="/finder" class="btn btn-outline btn-sm"><el-icon><Search /></el-icon>再去找个车位</RouterLink>
          <button type="button" class="btn btn-ghost btn-sm logout-btn" @click="logout"><el-icon><SwitchButton /></el-icon>退出登录</button>
        </div>
      </section>

      <div class="account-nav paper-card"><a href="#favorites"><el-icon><StarFilled /></el-icon>我的收藏<em>{{ favorites.items.length }}</em></a><a href="#reports"><el-icon><Bell /></el-icon>我的上报<em>{{ reportTotal }}</em></a><span class="nav-note">个人空间 · {{ user.nickname || user.username }}</span></div>

      <section id="favorites" class="account-section">
        <div class="section-title"><div><span class="eyebrow">SAVED PLACES · 常去之处</span><h2>我的收藏车场</h2></div><small>收藏是私密的，只有你能看到这份清单</small></div>
        <div v-if="favorites.loading && !favorites.loaded" class="fav-skeleton paper-card"><el-skeleton :rows="4" animated /></div>
        <div v-else-if="favorites.items.length" class="fav-grid">
          <article v-for="fav in favorites.items" :key="fav.id || fav.lot.id" class="saved-card paper-card">
            <div class="saved-top"><span class="saved-district"><el-icon><Location /></el-icon>{{ fav.lot.district }}</span><button type="button" class="saved-remove" :disabled="favoriteBusy === fav.lot.id" aria-label="取消收藏" title="取消收藏" @click="removeFavorite(fav.lot)"><el-icon><StarFilled /></el-icon></button></div>
            <h3><RouterLink :to="`/lots/${fav.lot.id}`">{{ fav.lot.name }}</RouterLink></h3>
            <p class="saved-address">{{ fav.lot.address }}</p>
            <div class="saved-tags"><span v-if="fav.lot.hasCharging">充电桩</span><span v-if="fav.lot.hasAccessible">无障碍</span><span v-if="fav.lot.hasGuard">值守</span><span class="price">{{ priceText(fav.lot.pricePerHour) }} / 小时</span></div>
            <div class="saved-meta"><div><small>当前余位</small><strong>{{ fav.lot.freeSpaces }}<em>/ {{ fav.lot.totalSpaces }}</em></strong></div><div><small>开放时段</small><span>{{ fav.lot.openHours }}</span></div><div><small>余位状态</small><span class="state" :class="crowdLabel(fav.lot.freeSpaces, fav.lot.totalSpaces).key">{{ crowdLabel(fav.lot.freeSpaces, fav.lot.totalSpaces).label }}</span></div></div>
            <div class="saved-foot"><small v-if="fav.createdAt">收藏于 {{ shortDateTime(fav.createdAt) }}</small><small v-else>你的常去车场</small><RouterLink :to="`/lots/${fav.lot.id}`">查看详情与预测 <el-icon><ArrowRight /></el-icon></RouterLink></div>
          </article>
        </div>
        <div v-else class="empty-box paper-card"><span class="empty-glyph">藏</span><div><h3>还没有收藏的车场</h3><p>在停车场卡片或详情页点亮星标，常去的地方就会出现在这里。</p></div><RouterLink to="/finder" class="btn btn-primary btn-sm"><el-icon><Search /></el-icon>去找心仪车位</RouterLink></div>
      </section>

      <section id="reports" class="account-section">
        <div class="section-title"><div><span class="eyebrow">MY CONTRIBUTIONS · 我的分享</span><h2>我的余位上报</h2></div><small>每一份现场消息，都在帮助后来的车主</small></div>
        <div class="reports-card paper-card">
          <div class="reports-summary"><span>本页共 {{ reports.length }} 条记录</span><span v-if="reportsLoaded"><i class="dot pending"></i>待审核 {{ pendingCount }} <i class="dot approved"></i>已采纳 {{ approvedCount }}</span><span v-else>正在整理你的分享记录…</span></div>
          <div v-if="reportsError" class="reports-error"><p>{{ reportsError }}</p><button type="button" class="btn btn-outline btn-sm" @click="loadReports(reportPage)">重新加载</button></div>
          <div v-else-if="reportsLoading" class="reports-loading"><el-skeleton :rows="5" animated /></div>
          <div v-else-if="reports.length" class="my-reports">
            <div v-for="rep in reports" :key="rep.id" class="my-report">
              <div class="mr-icon"><span>报</span></div>
              <div class="mr-main">
                <div class="mr-head"><h3>{{ rep.lotName || '停车场 #' + rep.lotId }}</h3><span class="status-tag" :class="rep.status?.toLowerCase()"><i></i>{{ REPORT_STATUS[rep.status]?.label || rep.status }}</span></div>
                <p class="mr-sub"><el-icon><Location /></el-icon>{{ rep.lotDistrict || '苏州' }} <span></span> {{ shortDateTime(rep.createdAt) }} 提交</p>
                <p class="mr-count">你当时看到 <strong>{{ rep.reportedFree }}</strong> 个空位<template v-if="rep.remark"> · “{{ rep.remark }}”</template></p>
                <div v-if="rep.reviewNote || rep.reviewedAt" class="review-note"><strong>管理员回复</strong><p>{{ rep.reviewNote || '已查看你的上报' }}<small v-if="rep.reviewedAt"> · {{ shortDateTime(rep.reviewedAt) }} 审核</small></p></div>
                <p v-else class="wait-note">等待管理员审核，采纳后其他车主也能看到你的分享。</p>
              </div>
            </div>
          </div>
          <div v-else class="reports-empty"><span>笺</span><h3>还没有上报记录</h3><p>下次在停车场看到空位情况，不妨在详情页顺手报一声。</p><RouterLink to="/finder" class="btn btn-outline btn-sm">去停车场详情页</RouterLink></div>
          <div v-if="reportTotal > reportSize" class="pager-row"><el-pagination v-model:current-page="reportPage" :page-size="reportSize" :total="reportTotal" layout="prev, pager, next" background @current-change="loadReports" /></div>
        </div>
      </section>

      <div class="account-footnote"><span>姑苏停 · 姑苏车主手帖</span><p>感谢你与这座城市分享每一次真实的到达。收藏与上报记录均持久化保存在平台数据库中。</p></div>
    </div>
  </div>
</template>

<style scoped>
.account-page { padding-bottom: 84px; }
.intro-stats { display: flex; align-items: center; gap: 15px; padding: 4px 5px; }
.intro-stats > div { display: flex; flex-direction: column; align-items: flex-start; gap: 4px; }
.intro-stats strong { font-family: Georgia, 'Times New Roman', serif; font-weight: 700; font-size: 23px; line-height: 1.2; color: #fdf5f6; letter-spacing: .01em; }
.intro-stats small { font-size: 12px; color: rgba(253, 245, 246,.59); letter-spacing: .06em; }
.intro-stats > span { width: 1px; height: 28px; background: rgba(252, 238, 240,.2); }
.account-body { padding-top: 31px; }
.profile-card { display: flex; align-items: center; justify-content: space-between; gap: 20px; padding: 22px 25px; border-radius: 20px; background: linear-gradient(112deg, #fdf5f7, #f7e3e6); border-color: rgba(199, 176, 172,.72); position: relative; overflow: hidden; }
.profile-card::after { content: ""; position: absolute; right: 28%; top: -57px; width: 150px; height: 150px; border-radius: 50%; border: 22px solid rgba(173, 128, 121,.05); pointer-events: none; }
.profile-main { display: flex; align-items: center; gap: 16px; min-width: 0; position: relative; z-index: 1; }
.profile-avatar { position: relative; width: 68px; height: 68px; flex-shrink: 0; border-radius: 21px 21px 21px 6px; background: linear-gradient(140deg, #c36482, #973654); display: flex; align-items: center; justify-content: center; color: #fcebed; font-family: var(--font-serif); font-weight: 800; font-size: 32px; box-shadow: 0 11px 19px -12px rgba(148, 52, 83,.7); border: 2px solid rgba(253, 244, 246,.7); }
.profile-avatar::after { content: ""; position: absolute; inset: 4px; border: 1px solid rgba(252, 235, 238,.22); border-radius: 16px 16px 16px 4px; pointer-events: none; }
.profile-avatar i { position: absolute; width: 12px; height: 12px; right: -4px; bottom: -3px; background: #cd7490; border-radius: 50%; border: 2px solid #fbeff1; z-index: 1; }
.profile-info { min-width: 0; }
.profile-name { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 5px; }
.profile-name h2 { margin: 0; font-family: var(--font-serif); font-weight: 800; color: var(--ink); font-size: 24px; line-height: 1.4; letter-spacing: .02em; overflow-wrap: anywhere; }
.role-pill { font-size: 12px; font-weight: 600; color: #8d5951; background: #f3d3d9; border: 1px solid #dfc5c1; border-radius: 10px; padding: 1px 7px; white-space: nowrap; line-height: 1.6; }
.role-pill.admin { color: #a35462; background: #f6e8ea; border-color: #e6cad0; }
.profile-account { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; margin: 0 0 8px; color: var(--ink-3); font-size: 12px; }
.profile-account .el-icon { font-size: 12px; }
.profile-account > span { display: inline-block; width: 3px; height: 3px; border-radius: 50%; background: #bdabb0; margin: 0 4px; }
.profile-motto { margin: 0; font-family: var(--font-serif); font-size: 12px; color: #9b6e68; letter-spacing: .03em; }
.profile-actions { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 7px; flex-shrink: 0; position: relative; z-index: 1; }
.profile-actions .btn { padding: 8px 10px; font-size: 12px; }
.logout-btn { color: var(--ink-3); }
.account-nav { display: flex; align-items: center; gap: 24px; padding: 0 22px; margin-top: 16px; border-radius: 13px; background: rgba(253, 245, 247,.67); }
.account-nav a { display: inline-flex; align-items: center; gap: 5px; padding: 12px 2px; color: var(--ink-2); font-size: 12px; font-weight: 600; border-bottom: 2px solid transparent; transition: all .2s; }
.account-nav a:hover { color: var(--jade); border-color: var(--jade); }
.account-nav a .el-icon { color: var(--gold); font-size: 13px; }
.account-nav a:nth-child(2) .el-icon { color: var(--vermilion); }
.account-nav em { font-style: normal; font-family: Georgia, serif; font-weight: 600; background: rgba(173, 128, 121,.11); color: #925c53; border-radius: 8px; min-width: 19px; padding: 0 5px; text-align: center; font-size: 12px; line-height: 1.7; }
.nav-note { margin-left: auto; color: var(--ink-4); font-size: 12px; letter-spacing: .04em; }
.account-section { scroll-margin-top: 92px; margin-top: 30px; }
.section-title { display: flex; align-items: flex-end; justify-content: space-between; gap: 12px; margin-bottom: 13px; padding: 0 2px; }
.eyebrow { color: #9d6f68; font-size: 12px; font-weight: 600; letter-spacing: .12em; }
.section-title h2 { margin: 4px 0 0; font-family: var(--font-serif); font-size: 24px; line-height: 1.35; font-weight: 800; letter-spacing: .025em; color: var(--ink); }
.section-title > small { color: var(--ink-3); font-size: 12px; margin-bottom: 4px; }
.fav-skeleton { padding: 26px; border-radius: 18px; }
.fav-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.saved-card { position: relative; border-radius: 18px; padding: 18px 19px 14px; background: rgba(253, 245, 247,.86); overflow: hidden; transition: transform .25s, box-shadow .25s; display: flex; flex-direction: column; }
.saved-card:hover { transform: translateY(-3px); box-shadow: 0 18px 30px -24px rgba(87, 59, 55,.52); }
.saved-card::before { content: ""; position: absolute; left: 19px; top: 0; width: 30px; height: 2px; background: var(--jade); opacity: .75; border-radius: 0 0 2px 2px; }
.saved-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 9px; }
.saved-district { display: inline-flex; align-items: center; gap: 3px; color: var(--jade); font-size: 12px; font-weight: 600; }
.saved-district .el-icon { font-size: 12px; }
.saved-remove { display: inline-flex; align-items: center; justify-content: center; width: 27px; height: 27px; border-radius: 50%; border: 1px solid #eed4d9; background: #fdf8f9; color: var(--vermilion); font-size: 14px; cursor: pointer; transition: all .2s; }
.saved-remove:hover { background: var(--vermilion); color: #fdf5f7; border-color: var(--vermilion); }
.saved-remove:disabled { opacity: .45; cursor: wait; }
.saved-card h3 { margin: 0 0 5px; font-family: var(--font-serif); font-size: 18px; line-height: 1.45; font-weight: 800; color: var(--ink); }
.saved-card h3 a:hover { color: var(--jade); }
.saved-address { margin: 0 0 11px; color: var(--ink-3); font-size: 12px; line-height: 1.65; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.saved-tags { display: flex; flex-wrap: wrap; align-items: center; gap: 5px; margin-bottom: 13px; }
.saved-tags span { font-size: 12px; color: #c37c92; background: rgba(178, 63, 99,.07); border: 1px solid rgba(178, 63, 99,.12); border-radius: 4px; padding: 1px 5px; line-height: 1.6; }
.saved-tags .price { margin-left: auto; color: #91574e; background: rgba(173, 128, 121,.1); border-color: rgba(173, 128, 121,.19); font-family: Georgia, serif; font-size: 12px; }
.saved-meta { display: grid; grid-template-columns: .88fr 1.08fr .88fr; align-items: stretch; background: rgba(248, 233, 235,.72); border: 1px solid rgba(226, 212, 210,.65); border-radius: 10px; padding: 10px 0; margin-top: auto; }
.saved-meta > div { padding: 0 9px; border-right: 1px solid rgba(211, 193, 191,.65); display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.saved-meta > div:last-child { border-right: 0; }
.saved-meta small { font-size: 12px; color: var(--ink-3); white-space: nowrap; }
.saved-meta strong { font-family: Georgia, serif; font-size: 21px; font-weight: 700; line-height: 1.2; color: var(--jade); }
.saved-meta strong em { font-style: normal; font-family: var(--font-sans); font-size: 12px; color: var(--ink-3); font-weight: 400; margin-left: 2px; }
.saved-meta span { color: var(--ink-2); font-size: 12px; line-height: 1.7; overflow-wrap: anywhere; }
.saved-meta .state { font-weight: 600; }
.saved-meta .state.ample { color: var(--jade); }
.saved-meta .state.medium { color: #9b5e55; }
.saved-meta .state.tight { color: var(--vermilion); }
.saved-foot { display: flex; align-items: center; justify-content: space-between; gap: 6px; margin-top: 11px; padding-top: 10px; border-top: 1px dashed rgba(202, 182, 179,.82); }
.saved-foot small { color: var(--ink-4); font-size: 12px; }
.saved-foot a { display: inline-flex; align-items: center; gap: 2px; color: var(--jade); font-weight: 600; font-size: 12px; white-space: nowrap; transition: gap .2s; }
.saved-foot a:hover { gap: 6px; }
.empty-box { display: flex; align-items: center; gap: 14px; padding: 24px; border-radius: 17px; background: rgba(253, 245, 247,.75); border-style: dashed; }
.empty-glyph { width: 46px; height: 46px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center; border: 1px dashed var(--gold); border-radius: 12px; color: var(--gold); font-family: var(--font-serif); font-size: 21px; font-weight: 700; transform: rotate(-3deg); }
.empty-box h3 { margin: 0 0 4px; font-family: var(--font-serif); font-size: 17px; color: var(--ink); }
.empty-box p { margin: 0; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.empty-box .btn { flex-shrink: 0; margin-left: auto; font-size: 12px; }
.reports-card { border-radius: 19px; padding: 20px 23px 13px; background: rgba(253, 245, 247,.86); }
.reports-summary { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 5px; padding-bottom: 11px; border-bottom: 1px solid var(--line-soft); color: var(--ink-3); font-size: 12px; }
.reports-summary > span:last-child { display: inline-flex; align-items: center; gap: 4px; margin-left: auto; color: var(--ink-3); }
.reports-summary .dot { display: inline-block; width: 5px; height: 5px; border-radius: 50%; margin-left: 6px; }
.reports-summary .dot.pending { background: #b88077; }
.reports-summary .dot.approved { background: var(--jade); }
.my-report { display: flex; align-items: flex-start; gap: 11px; padding: 15px 1px 14px; border-bottom: 1px dashed rgba(204, 184, 180,.78); }
.mr-icon { flex-shrink: 0; margin-top: 2px; }
.mr-icon span { width: 33px; height: 33px; display: inline-flex; align-items: center; justify-content: center; background: #f8e5e8; border: 1px solid #e5d2cf; border-radius: 9px; color: #9f6e67; font-family: var(--font-serif); font-size: 15px; font-weight: 700; }
.mr-main { flex: 1; min-width: 0; }
.mr-head { display: flex; flex-wrap: wrap; align-items: center; gap: 5px 9px; margin-bottom: 3px; }
.mr-head h3 { margin: 0; font-family: var(--font-serif); font-size: 15px; font-weight: 800; color: var(--ink); }
.status-tag { display: inline-flex; align-items: center; gap: 4px; padding: 1px 7px; border-radius: 9px; font-size: 12px; font-weight: 500; line-height: 1.7; }
.status-tag i { width: 4px; height: 4px; border-radius: 50%; background: currentColor; }
.status-tag.pending { color: #9e635a; background: #f9dde2; }
.status-tag.approved { color: #b03e62; background: #f8eef1; }
.status-tag.rejected { color: #ac5162; background: #f9ecee; }
.mr-sub { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; color: var(--ink-3); font-size: 12px; margin: 0 0 6px; }
.mr-sub .el-icon { font-size: 12px; }
.mr-sub > span { width: 3px; height: 3px; border-radius: 50%; background: #bda7a3; margin: 0 3px; }
.mr-count { margin: 0; color: var(--ink-2); font-size: 12px; line-height: 1.8; overflow-wrap: anywhere; }
.mr-count strong { color: var(--jade); font-family: Georgia, serif; font-size: 17px; font-weight: 700; margin: 0 2px; }
.review-note { margin-top: 7px; padding: 7px 9px; border-radius: 7px; background: #fceff1; border-left: 2px solid #c09c96; }
.review-note strong { color: #8d5c54; font-size: 12px; letter-spacing: .04em; }
.review-note p { display: inline; margin: 0 0 0 6px; color: #7b5954; font-size: 12px; line-height: 1.8; overflow-wrap: anywhere; }
.review-note small { color: var(--ink-4); font-size: 12px; }
.wait-note { margin: 6px 0 0; color: var(--ink-3); font-size: 12px; line-height: 1.7; }
.reports-error { text-align: center; padding: 32px 10px; }
.reports-error p { color: var(--ink-3); font-size: 12px; margin: 0 0 11px; }
.reports-loading { padding: 18px 3px 8px; }
.reports-empty { text-align: center; padding: 33px 10px 31px; }
.reports-empty > span { display: inline-flex; width: 39px; height: 39px; align-items: center; justify-content: center; border: 1px dashed var(--gold); border-radius: 10px; color: var(--gold); font-family: var(--font-serif); font-size: 18px; transform: rotate(-4deg); margin-bottom: 10px; }
.reports-empty h3 { margin: 0 0 5px; font-family: var(--font-serif); font-size: 17px; color: var(--ink); }
.reports-empty p { margin: 0 0 12px; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.reports-empty .btn { font-size: 12px; }
.pager-row { display: flex; justify-content: center; padding: 13px 0 3px; }
.pager-row :deep(.el-pagination.is-background .el-pager li), .pager-row :deep(.el-pagination.is-background .btn-next), .pager-row :deep(.el-pagination.is-background .btn-prev) { background: #f8e8ea; color: var(--ink-2); border-radius: 6px; font-size: 12px; min-width: 27px; height: 27px; }
.pager-row :deep(.el-pagination.is-background .el-pager li.is-active) { background: var(--jade); color: #fff; }
.account-footnote { text-align: center; margin-top: 31px; padding-top: 19px; border-top: 1px dashed rgba(191, 169, 166,.68); }
.account-footnote span { font-family: var(--font-serif); font-size: 12px; color: #9f7b76; letter-spacing: .1em; }
.account-footnote p { margin: 5px 0 0; color: var(--ink-4); font-size: 12px; line-height: 1.75; }
@media (max-width: 1020px) {
  .fav-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .profile-card { flex-wrap: wrap; padding: 20px; }
  .profile-actions { flex-basis: 100%; justify-content: flex-start; padding-left: 84px; margin-top: -5px; }
}
@media (max-width: 650px) {
  .account-page { padding-bottom: 55px; }
  .intro-stats { display: none; }
  .account-body { padding-top: 20px; }
  .profile-card { padding: 17px 15px; gap: 14px; border-radius: 17px; }
  .profile-main { gap: 11px; }
  .profile-avatar { width: 54px; height: 54px; font-size: 26px; border-radius: 16px 16px 16px 5px; }
  .profile-name h2 { font-size: 20px; }
  .profile-account { margin-bottom: 6px; font-size: 12px; }
  .profile-motto { font-size: 12px; }
  .profile-actions { padding-left: 0; margin-top: 0; gap: 6px; }
  .profile-actions .btn { padding: 7px 9px; font-size: 12px; }
  .account-nav { margin-top: 12px; padding: 0 13px; gap: 17px; border-radius: 11px; }
  .account-nav a { padding: 10px 1px; font-size: 12px; }
  .nav-note { display: none; }
  .account-section { margin-top: 24px; }
  .section-title { align-items: flex-start; flex-direction: column; gap: 4px; margin-bottom: 10px; }
  .section-title h2 { font-size: 21px; }
  .section-title > small { margin-bottom: 0; font-size: 12px; }
  .fav-grid { grid-template-columns: 1fr; gap: 12px; }
  .saved-card { padding: 17px 17px 13px; }
  .saved-meta { grid-template-columns: .95fr 1.1fr .88fr; }
  .empty-box { flex-wrap: wrap; padding: 19px; gap: 11px; }
  .empty-box .btn { margin-left: 0; }
  .reports-card { padding: 16px 14px 11px; border-radius: 16px; }
  .reports-summary > span:last-child { margin-left: 0; }
  .my-report { padding: 13px 0; gap: 8px; }
  .mr-icon span { width: 28px; height: 28px; font-size: 13px; border-radius: 8px; }
  .mr-head h3 { font-size: 14px; }
  .review-note p { display: block; margin: 2px 0 0; }
}
</style>
