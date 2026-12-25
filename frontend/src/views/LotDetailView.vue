<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, ArrowRight, Calendar, ChatLineRound, Clock, Coin, Compass, EditPen, Lightning, Location, MapLocation, Opportunity, Search, Star, StarFilled, Timer, User, Wallet } from '@element-plus/icons-vue'
import ForecastChart from '@/components/ForecastChart.vue'
import MapChart from '@/components/MapChart.vue'
import { addDays, crowdLabel, dateTime, hourLabel, money, priceText, shortDate, shortDateTime, todayStr } from '@/utils/format'
import { createReport, getLotDetail } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useFavoritesStore } from '@/stores/favorites'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const favorites = useFavoritesStore()
const today = todayStr()
const loading = ref(true)
const error = ref('')
const detail = ref(null)
const selectedDate = ref(today)
const selectedHour = ref(-1)
const favBusy = ref(false)
const reportBusy = ref(false)
const reportForm = reactive({ reportedFree: null, remark: '' })
let reqSeq = 0

const lot = computed(() => detail.value?.lot || null)
const forecasts = computed(() => detail.value?.hourlyForecasts || [])
const openHoursForecast = computed(() => forecasts.value.filter((h) => h.open))
const selectedForecast = computed(() => forecasts.value.find((h) => h.hour === selectedHour.value) || null)
const peakForecast = computed(() => openHoursForecast.value.reduce((best, cur) => (!best || cur.predictedFreeSpaces > best.predictedFreeSpaces ? cur : best), null))
const bestHours = computed(() => [...openHoursForecast.value].sort((a, b) => b.predictedFreeSpaces - a.predictedFreeSpaces).slice(0, 3))
const crowd = computed(() => lot.value ? crowdLabel(lot.value.freeSpaces, lot.value.totalSpaces) : { key: 'unknown', label: '暂无数据' })
const freePercent = computed(() => lot.value?.totalSpaces ? Math.max(0, Math.min(100, Math.round(lot.value.freeSpaces / lot.value.totalSpaces * 100))) : 0)
const isFavorite = computed(() => auth.isLoggedIn && lot.value && favorites.has(lot.value.id))
const displayForecast = computed(() => selectedForecast.value || peakForecast.value)
const statusLabel = computed(() => ({ OPEN: '正常开放', CLOSED: '暂停开放', MAINTENANCE: '维护中' }[lot.value?.status] || '状态未知'))
const dayClass = computed(() => (detail.value?.dayType || 'WORKDAY').toLowerCase())

function disabledDate(date) { return date < new Date(new Date().toDateString()) - 0 ? false : false }
function isBeforeToday(date) {
  const y = date.getFullYear(); const m = String(date.getMonth() + 1).padStart(2, '0'); const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}` < today
}

async function loadDetail() {
  const seq = ++reqSeq
  loading.value = true
  error.value = ''
  try {
    const data = await getLotDetail(route.params.id, selectedDate.value)
    if (seq !== reqSeq) return
    detail.value = data
    const queryHour = Number(route.query.hour)
    if (!Number.isInteger(Number(route.query.hour)) || route.query.hour == null || queryHour < 0 || queryHour > 23) selectedHour.value = -1
  } catch (err) {
    if (seq !== reqSeq) return
    error.value = err.message || '暂时无法获取停车场信息'
    detail.value = null
  } finally { if (seq === reqSeq) loading.value = false }
}

function changeDate(step) {
  selectedDate.value = addDays(selectedDate.value, step)
  if (selectedDate.value < today) selectedDate.value = today
  selectedHour.value = -1
  syncQueryAndLoad()
}
function onPickerChange() { selectedHour.value = -1; syncQueryAndLoad() }
function syncQueryAndLoad() {
  router.replace({ query: { ...route.query, date: selectedDate.value, hour: undefined } })
  loadDetail()
}
function chooseHour(hour) { selectedHour.value = hour }

async function toggleFavorite() {
  if (!auth.isLoggedIn) {
    ElMessage.info('登录后即可收藏常去的停车场')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (favBusy.value) return
  favBusy.value = true
  try {
    const now = await favorites.toggle(lot.value.id)
    ElMessage.success(now ? '已加入我的收藏' : '已取消收藏')
  } catch (err) { ElMessage.error(err.message || '收藏操作失败') } finally { favBusy.value = false }
}

function goPlanHere() {
  router.push({ name: 'finder', query: { destination: detail.value?.nearbyDestinations?.[0]?.destination?.id, date: selectedDate.value, hour: selectedHour.value >= 0 ? selectedHour.value : undefined, auto: detail.value?.nearbyDestinations?.length ? 1 : undefined } })
}
function goLogin() { router.push({ path: '/login', query: { redirect: route.fullPath } }) }

async function submitReport() {
  if (!auth.isLoggedIn) { goLogin(); return }
  if (reportForm.reportedFree === null || reportForm.reportedFree === undefined || reportForm.reportedFree === '') { ElMessage.warning('请填写现场看到的余位数量'); return }
  if (Number(reportForm.reportedFree) < 0 || Number(reportForm.reportedFree) > 20000) { ElMessage.warning('余位应为 0–20000 之间的整数'); return }
  if (reportBusy.value) return
  reportBusy.value = true
  try {
    await createReport({ lotId: Number(route.params.id), reportedFree: Number(reportForm.reportedFree), remark: reportForm.remark.trim() || undefined })
    ElMessage.success('上报成功，管理员审核后将展示给其他车主')
    reportForm.reportedFree = null
    reportForm.remark = ''
  } catch (err) { ElMessage.error(err.message || '上报失败，请稍后再试') } finally { reportBusy.value = false }
}

function setInitialDate() {
  const qd = typeof route.query.date === 'string' ? route.query.date.slice(0, 10) : ''
  selectedDate.value = /^\d{4}-\d{2}-\d{2}$/.test(qd) && qd >= today ? qd : today
}
watch(() => route.params.id, () => {
  setInitialDate()
  if (route.query.hour != null) { const h = Number(route.query.hour); if (Number.isInteger(h) && h >= 0 && h <= 23) selectedHour.value = h }
  loadDetail()
})

onMounted(() => {
  setInitialDate()
  if (route.query.hour != null) { const h = Number(route.query.hour); if (Number.isInteger(h) && h >= 0 && h <= 23) selectedHour.value = h }
  loadDetail()
  if (auth.isLoggedIn) favorites.fetch().catch(() => {})
})
</script>

<template>
  <div class="detail-page">
    <div class="detail-top">
      <div class="container">
        <button type="button" class="back-btn" @click="router.back()"><el-icon><ArrowLeft /></el-icon>返回上一页</button>
        <template v-if="lot">
          <div class="detail-hero">
            <div class="hero-main">
              <div class="hero-eyebrow"><span class="hero-dot"></span>{{ lot.district }} · PARKING IN DETAIL</div>
              <h1>{{ lot.name }}</h1>
              <p class="hero-address"><el-icon><Location /></el-icon>{{ lot.address }}</p>
              <div class="hero-tags">
                <span class="hero-status" :class="lot.status?.toLowerCase()"><i></i>{{ statusLabel }}</span>
                <span v-if="lot.hasCharging"><el-icon><Lightning /></el-icon>充电桩</span>
                <span v-if="lot.hasAccessible">无障碍车位</span>
                <span v-if="lot.hasGuard">现场值守</span>
                <span v-if="lot.operator">{{ lot.operator }}</span>
              </div>
            </div>
            <div class="hero-actions">
              <button type="button" class="hero-fav" :class="{ active: isFavorite }" :disabled="favBusy" @click="toggleFavorite"><el-icon><StarFilled v-if="isFavorite" /><Star v-else /></el-icon>{{ isFavorite ? '已收藏' : '收藏车场' }}</button>
              <button type="button" class="hero-plan" @click="goPlanHere"><el-icon><Compass /></el-icon>把它作为停车备选</button>
            </div>
          </div>
        </template>
        <div v-else class="hero-placeholder"><el-skeleton :rows="3" animated :throttle="300" /></div>
      </div>
    </div>

    <div class="container detail-body">
      <div v-if="error" class="load-error paper-card"><span class="err-seal">憾</span><h3>这一页暂时没能打开</h3><p>{{ error }}</p><div><button type="button" class="btn btn-outline btn-sm" @click="router.push('/finder')">去智慧找位</button><button type="button" class="btn btn-primary btn-sm" @click="loadDetail">再试一次</button></div></div>
      <template v-else-if="lot">
        <section class="overview-row">
          <div class="realtime-card paper-card">
            <div class="rt-head"><span class="eyebrow">LIVE AVAILABILITY · 当前余位</span><span class="rt-time"><el-icon><Clock /></el-icon>登记更新 {{ shortDateTime(lot.updatedAt) }}</span></div>
            <div class="rt-main">
              <div class="rt-number"><strong>{{ lot.freeSpaces }}</strong><span>个空位 / 共 {{ lot.totalSpaces }} 个</span></div>
              <span class="crowd-pill" :class="crowd.key"><i></i>{{ crowd.label }}</span>
            </div>
            <div class="rt-progress"><span :class="crowd.key" :style="{ width: `${freePercent}%` }"></span></div>
            <div class="rt-foot"><span>当前空置率约 {{ freePercent }}%</span><span>车位数据仅供参考，请以现场为准</span></div>
          </div>
          <div class="quick-info paper-card">
            <div class="qi-item"><span class="qi-icon jade"><el-icon><Wallet /></el-icon></span><div><small>参考停车价</small><strong>{{ priceText(lot.pricePerHour) }}<em> / 小时</em></strong><p>{{ Number(lot.dailyCap) > 0 ? `当日封顶 ${money(lot.dailyCap)}` : '不设当日封顶' }}</p></div></div>
            <div class="qi-item"><span class="qi-icon gold"><el-icon><Clock /></el-icon></span><div><small>开放时段</small><strong class="smaller">{{ lot.openHours }}</strong><p>请留意入场截止时间</p></div></div>
            <div class="qi-item"><span class="qi-icon clay"><el-icon><Coin /></el-icon></span><div><small>运营单位</small><strong class="smaller">{{ lot.operator || '公共停车设施' }}</strong><p>{{ lot.dataSource || '平台登记数据' }}</p></div></div>
          </div>
        </section>

        <section class="forecast-card paper-card">
          <div class="section-head forecast-head">
            <div><span class="eyebrow">24H FORECAST · 余位预测</span><h2>{{ shortDate(selectedDate) }} <small>{{ detail.weekdayLabel }}</small><span class="day-tag" :class="dayClass">{{ detail.holidayName || detail.dayTypeLabel }}</span></h2></div>
            <div class="date-switch">
              <button type="button" aria-label="前一天" :disabled="selectedDate <= today" @click="changeDate(-1)"><el-icon><ArrowLeft /></el-icon></button>
              <el-date-picker v-model="selectedDate" type="date" value-format="YYYY-MM-DD" format="YYYY年MM月DD日" :clearable="false" :disabled-date="isBeforeToday" :editable="false" class="date-input" @change="onPickerChange" />
              <button type="button" aria-label="后一天" @click="changeDate(1)"><el-icon><ArrowRight /></el-icon></button>
            </div>
          </div>
          <p v-if="detail.description" class="day-desc"><span>{{ detail.dayType === 'HOLIDAY' ? '假' : detail.dayType === 'WEEKEND' ? '憩' : detail.dayType === 'ADJUSTED_WORKDAY' ? '勤' : '常' }}</span>{{ detail.description }}</p>
          <div class="forecast-insights">
            <div class="insight primary"><small>预计最宽裕</small><strong>{{ peakForecast?.label || '—' }}</strong><span>约 {{ peakForecast?.predictedFreeSpaces ?? '—' }} 个空位 <template v-if="peakForecast">（{{ peakForecast.freeRangeLow }}–{{ peakForecast.freeRangeHigh }}）</template></span></div>
            <div class="insight"><small>{{ selectedForecast ? '你计划到达的时段' : '点选下方时段查看' }}</small><strong>{{ selectedForecast?.label || '尚未选择' }}</strong><span v-if="selectedForecast">预计 {{ selectedForecast.predictedFreeSpaces }} 个 · 置信 {{ Math.round(selectedForecast.confidence * 100) }}%</span><span v-else>红色虚线会标出你的到达时间</span></div>
            <div class="hour-picks"><small>宽裕时段速选</small><div><button v-for="h in bestHours" :key="h.hour" type="button" :class="{ active: selectedHour === h.hour }" @click="chooseHour(h.hour)">{{ h.label }} <em>{{ h.predictedFreeSpaces }}</em></button></div></div>
          </div>
          <ForecastChart :forecasts="forecasts" :total="lot.totalSpaces" :highlight-hour="selectedHour" />
          <div class="chart-legend"><span><i class="line"></i>预计余位</span><span><i class="band"></i>可能波动区间</span><span v-if="selectedHour >= 0"><i class="dash"></i>计划到达 {{ hourLabel(selectedHour) }}</span><small>预测区间越收窄、置信度越高，越适合据此规划。未开放时段的数值仅供趋势参考。</small></div>
        </section>

        <section class="info-grid">
          <div class="forecast-card paper-card tips-card">
            <div class="section-head"><div><span class="eyebrow">SERVICE DETAILS · 车场档案</span><h2>服务与收费</h2></div></div>
            <div v-if="lot.notice" class="notice-box"><span>告</span><p>{{ lot.notice }}</p></div>
            <div v-if="detail.nearbyDestinations?.length" class="nearby-box">
              <h3><el-icon><MapLocation /></el-icon>附近可步行抵达的目的地</h3>
              <div class="nearby-list"><div v-for="near in detail.nearbyDestinations" :key="near.destination.id" class="nearby-row"><div><strong>{{ near.destination.name }}</strong><small>{{ near.destination.district }} · {{ near.destination.category }}</small></div><span>约 {{ near.distanceMeters }} 米 <em>/ 步行 {{ near.walkingMinutes }} 分钟</em></span></div></div>
            </div>
            <div class="mini-map"><MapChart :lots="[lot]" :selected-id="lot.id" height="305px" /></div>
            <p class="map-note">地图为苏州市区县示意图，点位按登记经纬度绘制，仅作位置示意，不替代导航。出发前请以实际道路与现场标识为准。</p>
          </div>

          <div class="reports-col">
            <div class="forecast-card paper-card report-form-card">
              <div class="section-head"><div><span class="eyebrow">SHARE WHAT YOU SEE · 余位众报</span><h2>现场余位，顺手报一声</h2></div></div>
              <p class="report-intro">预测总有偏差，你此刻看到的情况最有价值。上报经管理员审核后，会展示在下方供其他车主参考。</p>
              <template v-if="auth.isLoggedIn">
                <form class="report-form" @submit.prevent="submitReport">
                  <label>现场大约还有多少空位？<span>*</span></label>
                  <div class="report-number"><el-input-number v-model="reportForm.reportedFree" :min="0" :max="20000" :step="1" :precision="0" controls-position="right" placeholder="填写整数" /><em>个</em></div>
                  <label>补充一句现场情况 <small>选填，最多 200 字</small></label>
                  <el-input v-model="reportForm.remark" type="textarea" :rows="3" maxlength="200" show-word-limit resize="none" placeholder="例如：北入口排队较短，地面仍有少量空位…" />
                  <button type="submit" class="btn btn-primary btn-block report-submit" :disabled="reportBusy"><el-icon><EditPen /></el-icon>{{ reportBusy ? '正在上报…' : '提交余位上报' }}</button>
                  <p class="report-rule"><el-icon><User /></el-icon>将以「{{ auth.user?.nickname || '当前账号' }}」身份提交，公开时昵称会脱敏展示。</p>
                </form>
              </template>
              <div v-else class="report-login"><span class="login-seal"><el-icon><User /></el-icon></span><p>登录后即可上报现场余位，也可以收藏这个车场。</p><button type="button" class="btn btn-primary btn-block" @click="goLogin">登录后上报</button></div>
            </div>

            <div class="forecast-card paper-card recent-reports">
              <div class="section-head"><div><span class="eyebrow">COMMUNITY REPORTS · 已采纳上报</span><h2>来自现场的车主消息</h2></div></div>
              <div v-if="detail.recentReports?.length" class="report-list">
                <div v-for="rep in detail.recentReports" :key="rep.id" class="report-item">
                  <span class="rep-avatar">{{ (rep.nickname || '车')[0] }}</span>
                  <div class="rep-body"><div class="rep-meta"><strong>{{ rep.nickname || '热心车主' }}</strong><span>{{ shortDateTime(rep.createdAt) }} 上报</span></div><p class="rep-count">现场看到 <strong>{{ rep.reportedFree }}</strong> 个空位</p><p v-if="rep.remark" class="rep-remark">{{ rep.remark }}</p></div>
                </div>
              </div>
              <div v-else class="report-empty"><span>报</span><p>这个车场还没有已采纳的现场上报，欢迎成为第一位分享消息的车主。</p></div>
            </div>
          </div>
        </section>

        <div class="detail-cta"><div><span class="eyebrow">MAKE A CHOICE · 继续规划</span><h3>还想比比附近其他车场？</h3><p>告诉智慧找位你的目的地、到达时间与偏好，让匹配分替你综合余位预测、距离和价格。</p></div><button type="button" class="btn btn-gold" @click="goPlanHere"><el-icon><Search /></el-icon>以附近目的地重新找位</button></div>
      </template>
      <div v-else class="detail-loading"><el-skeleton :rows="12" animated /></div>
    </div>
  </div>
</template>

<style scoped>
.detail-page { padding-bottom: 85px; }
.detail-top { padding: 23px 0 30px; background: linear-gradient(118deg, #7d3048 0%, #953755 52%, #ad4465 100%); color: #fdf5f7; position: relative; overflow: hidden; }
.detail-top::after { content: "停"; position: absolute; right: 5%; top: -44px; font-family: var(--font-serif); font-size: 250px; line-height: 1; color: rgba(253, 245, 247,.035); pointer-events: none; }
.detail-top .container { position: relative; z-index: 1; }
.back-btn { display: inline-flex; align-items: center; gap: 4px; padding: 0; margin-bottom: 20px; background: transparent; border: 0; color: rgba(253, 245, 247,.7); font-family: inherit; font-size: 12px; cursor: pointer; transition: color .2s; }
.back-btn:hover { color: #f6cdd4; }
.hero-main { min-width: 0; }
.hero-eyebrow { display: flex; align-items: center; gap: 6px; color: #ddb9b4; font-size: 12px; letter-spacing: .14em; margin-bottom: 8px; }
.hero-dot { width: 4px; height: 4px; border-radius: 50%; background: #ddb9b4; }
.detail-hero { display: flex; align-items: flex-end; justify-content: space-between; gap: 25px; }
.hero-main h1 { margin: 0 0 10px; font-family: var(--font-serif); font-weight: 800; font-size: clamp(28px, 3.5vw, 42px); line-height: 1.3; letter-spacing: .035em; color: #fdf5f7; }
.hero-address { display: flex; align-items: center; gap: 5px; flex-wrap: wrap; margin: 0 0 17px; color: rgba(253, 245, 247,.68); font-size: 12px; }
.hero-tags { display: flex; flex-wrap: wrap; gap: 7px; }
.hero-tags > span { display: inline-flex; align-items: center; gap: 4px; padding: 4px 9px; font-size: 12px; border-radius: 5px; border: 1px solid rgba(253, 245, 247,.2); background: rgba(253, 245, 247,.065); color: rgba(253, 245, 247,.82); line-height: 1.6; }
.hero-tags .hero-status { border-color: rgba(220, 147, 170,.31); color: #e4acbe; background: rgba(227, 187, 200,.11); }
.hero-status i { display: inline-block; width: 5px; height: 5px; background: currentColor; border-radius: 50%; }
.hero-status.closed, .hero-status.maintenance { color: #e7bab3; background: rgba(205, 110, 128,.14); border-color: rgba(231, 186, 179,.27); }
.hero-actions { display: flex; flex-wrap: wrap; gap: 8px; flex-shrink: 0; }
.hero-actions button { display: inline-flex; align-items: center; gap: 5px; height: 36px; padding: 0 13px; border-radius: 9px; font-family: inherit; font-size: 12px; cursor: pointer; transition: all .2s; white-space: nowrap; }
.hero-fav { border: 1px solid rgba(253, 245, 247,.32); background: rgba(253, 245, 247,.04); color: #fdf5f7; }
.hero-fav:hover, .hero-fav.active { background: rgba(227, 182, 175,.17); border-color: #ddb9b4; color: #ecccc7; }
.hero-plan { border: 1px solid #e1c2bd; background: #f4c9d0; color: #8c3c55; font-weight: 600; }
.hero-plan:hover { background: #fbe6ea; transform: translateY(-1px); }
.hero-placeholder { min-height: 130px; max-width: 650px; }
.hero-placeholder :deep(.el-skeleton__item) { background: rgba(255, 255, 255,.16); }
.detail-body { padding-top: 25px; }
.overview-row { display: grid; grid-template-columns: 1.08fr .92fr; gap: 17px; margin-bottom: 18px; }
.realtime-card { padding: 20px 23px 16px; border-radius: 19px; background: linear-gradient(120deg, #fdf5f7, #fae9eb); }
.rt-head { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 6px 10px; margin-bottom: 12px; }
.rt-time { display: inline-flex; align-items: center; gap: 4px; font-size: 12px; color: var(--ink-3); }
.eyebrow { font-size: 12px; font-weight: 600; letter-spacing: .11em; color: #9d6e67; }
.rt-main { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 7px 10px; }
.rt-number { display: flex; align-items: baseline; gap: 7px; }
.rt-number strong { font-family: Georgia, 'Times New Roman', serif; font-size: 52px; line-height: 1; font-weight: 700; color: var(--jade); letter-spacing: -.03em; }
.rt-number span { color: var(--ink-3); font-size: 12px; }
.crowd-pill { display: inline-flex; align-items: center; gap: 5px; border-radius: 12px; padding: 4px 9px; font-size: 12px; line-height: 1.6; }
.crowd-pill i { width: 5px; height: 5px; border-radius: 50%; background: currentColor; }
.crowd-pill.ample { color: var(--jade); background: rgba(178, 63, 99,.09); }
.crowd-pill.medium { color: #a1645b; background: rgba(173, 128, 121,.13); }
.crowd-pill.tight { color: var(--vermilion); background: rgba(188, 94, 111,.1); }
.rt-progress { height: 6px; background: #f2d8dd; border-radius: 6px; overflow: hidden; margin: 10px 0 9px; }
.rt-progress span { display: block; height: 100%; border-radius: inherit; transition: width .5s; }
.rt-progress span.ample { background: linear-gradient(90deg, #e9cad3, var(--jade)); }
.rt-progress span.medium { background: linear-gradient(90deg, #cba099, var(--gold)); }
.rt-progress span.tight { background: linear-gradient(90deg, #d697a3, var(--vermilion)); }
.rt-foot { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 4px 12px; color: var(--ink-3); font-size: 12px; }
.rt-foot span:last-child { color: var(--ink-4); }
.quick-info { display: grid; grid-template-columns: repeat(3, 1fr); gap: 0; align-items: stretch; padding: 17px 13px; border-radius: 19px; background: rgba(253, 245, 247,.74); }
.qi-item { display: flex; flex-direction: column; align-items: flex-start; padding: 0 11px; border-right: 1px solid var(--line); min-width: 0; }
.qi-item:last-child { border-right: 0; }
.qi-icon { width: 27px; height: 27px; border-radius: 8px; display: inline-flex; align-items: center; justify-content: center; margin-bottom: 10px; font-size: 14px; }
.qi-icon.jade { background: #f7edf0; color: #ba466b; }
.qi-icon.gold { background: #f7e1e5; color: #a5675e; }
.qi-icon.clay { background: #f9e6e9; color: #b25b6b; }
.qi-item small { display: block; color: var(--ink-3); font-size: 12px; margin-bottom: 5px; white-space: nowrap; }
.qi-item strong { font-family: Georgia, 'Times New Roman', serif; font-size: 21px; font-weight: 700; color: var(--ink); line-height: 1.3; white-space: nowrap; }
.qi-item strong.smaller { font-family: var(--font-serif); font-size: 13px; font-weight: 700; line-height: 1.8; white-space: normal; overflow-wrap: anywhere; }
.qi-item strong em { font-style: normal; font-family: var(--font-sans); font-size: 12px; font-weight: 400; color: var(--ink-3); }
.qi-item p { margin: 6px 0 0; font-size: 12px; color: var(--ink-3); line-height: 1.65; overflow-wrap: anywhere; }
.forecast-card { border-radius: 20px; padding: 23px 25px 20px; background: rgba(253, 245, 247,.9); margin-bottom: 18px; min-width: 0; }
.section-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; margin-bottom: 12px; }
.section-head h2 { margin: 5px 0 0; font-family: var(--font-serif); font-size: 23px; font-weight: 800; color: var(--ink); line-height: 1.4; letter-spacing: .01em; }
.section-head h2 small { font-family: var(--font-sans); font-weight: 400; font-size: 12px; color: var(--ink-3); margin-left: 5px; letter-spacing: 0; }
.day-tag { display: inline-block; font-family: var(--font-sans); font-size: 12px; font-weight: 500; padding: 2px 6px; border-radius: 4px; background: rgba(178, 63, 99,.08); color: var(--jade); vertical-align: middle; margin-left: 6px; letter-spacing: 0; }
.day-tag.holiday { background: var(--vermilion-soft); color: var(--vermilion); }
.day-tag.weekend { background: rgba(178, 63, 99,.09); color: var(--jade); }
.day-tag.adjusted_workday { background: rgba(173, 128, 121,.16); color: #92584f; }
.date-switch { display: flex; align-items: center; gap: 5px; flex-shrink: 0; }
.date-switch > button { width: 27px; height: 30px; display: inline-flex; align-items: center; justify-content: center; border-radius: 7px; border: 1px solid var(--line); background: var(--surface-muted); cursor: pointer; color: var(--ink-2); transition: all .2s; font-size: 12px; }
.date-switch > button:hover:not(:disabled) { background: var(--jade); color: #fff; border-color: var(--jade); }
.date-switch > button:disabled { opacity: .33; cursor: not-allowed; }
.date-input { width: 138px !important; }
.date-input :deep(.el-input__wrapper) { box-shadow: 0 0 0 1px var(--line) inset; background: var(--surface-muted); border-radius: 7px; padding: 0 8px; min-height: 30px; }
.date-input :deep(.el-input__inner) { font-size: 12px; color: var(--ink-2); }
.day-desc { display: flex; align-items: flex-start; gap: 6px; color: var(--ink-3); font-size: 12px; line-height: 1.75; margin: 0 0 12px; }
.day-desc > span { width: 17px; height: 17px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center; border: 1px solid rgba(173, 128, 121,.4); border-radius: 4px; color: #9a635b; font-family: var(--font-serif); font-size: 12px; margin-top: 1px; }
.forecast-insights { display: grid; grid-template-columns: 1fr 1fr 1.15fr; gap: 8px; margin-bottom: 4px; }
.insight { background: rgba(250, 238, 240,.75); border: 1px solid rgba(226, 212, 210,.75); border-radius: 10px; padding: 10px 11px; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.insight.primary { background: linear-gradient(130deg, #faf3f5, #fbeff1); border-color: #ead3da; }
.insight small, .hour-picks > small { color: var(--ink-3); font-size: 12px; }
.insight strong { font-family: var(--font-serif); color: var(--jade); font-size: 18px; font-weight: 800; line-height: 1.35; }
.insight span { font-size: 12px; color: var(--ink-3); line-height: 1.6; }
.hour-picks { padding: 8px 0 0 8px; min-width: 0; }
.hour-picks > div { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 7px; }
.hour-picks button { border: 1px solid var(--line); background: transparent; border-radius: 6px; padding: 3px 5px; font-family: inherit; font-size: 12px; color: var(--ink-2); cursor: pointer; transition: all .2s; line-height: 1.5; }
.hour-picks button:hover, .hour-picks button.active { background: var(--jade); border-color: var(--jade); color: #fdf5f7; }
.hour-picks button em { font-style: normal; font-family: Georgia, serif; margin-left: 2px; opacity: .85; }
.chart-legend { display: flex; flex-wrap: wrap; gap: 5px 15px; align-items: center; margin-top: 5px; padding: 8px 0 0; border-top: 1px dashed var(--line); color: var(--ink-3); font-size: 12px; }
.chart-legend > span { display: inline-flex; align-items: center; gap: 4px; white-space: nowrap; }
.chart-legend i { display: inline-block; width: 13px; }
.chart-legend i.line { height: 2px; background: var(--jade); }
.chart-legend i.band { height: 7px; background: rgba(178, 63, 99,.15); border-radius: 2px; }
.chart-legend i.dash { border-top: 1px dashed var(--vermilion); }
.chart-legend small { flex-basis: 100%; color: var(--ink-4); font-size: 12px; line-height: 1.65; margin-top: 2px; }
.info-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 18px; align-items: start; }
.info-grid .forecast-card { margin-bottom: 0; }
.tips-card .section-head, .reports-col .section-head { margin-bottom: 15px; }
.notice-box { display: flex; gap: 8px; align-items: flex-start; padding: 10px 11px; border-radius: 9px; background: #fdf1f3; border: 1px solid #f1c7ce; margin-bottom: 15px; }
.notice-box > span { flex-shrink: 0; width: 18px; height: 18px; display: inline-flex; align-items: center; justify-content: center; font-family: var(--font-serif); font-size: 12px; font-weight: 700; background: #ad8079; color: #fdf5f7; border-radius: 4px; }
.notice-box p { margin: 0; color: #7e5751; font-size: 12px; line-height: 1.75; }
.nearby-box { margin-bottom: 14px; padding-bottom: 12px; border-bottom: 1px dashed var(--line); }
.nearby-box h3 { display: flex; align-items: center; gap: 4px; margin: 0 0 8px; font-family: var(--font-serif); font-size: 12.5px; font-weight: 700; color: var(--ink); }
.nearby-box h3 .el-icon { color: var(--gold); font-size: 14px; }
.nearby-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 7px 0; border-top: 1px dashed var(--line-soft); }
.nearby-row > div { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.nearby-row strong { font-family: var(--font-serif); font-size: 12px; color: var(--ink); font-weight: 700; }
.nearby-row small { color: var(--ink-3); font-size: 12px; }
.nearby-row > span { flex-shrink: 0; text-align: right; font-family: Georgia, serif; font-size: 12.5px; color: var(--jade); }
.nearby-row > span em { display: block; font-style: normal; font-family: var(--font-sans); font-size: 12px; color: var(--ink-3); margin-top: 2px; }
.mini-map { border: 1px solid var(--line-soft); border-radius: 13px; overflow: hidden; background: #fcf0f2; }
.map-note { margin: 9px 1px 0; color: var(--ink-4); font-size: 12px; line-height: 1.7; }
.reports-col { display: flex; flex-direction: column; gap: 16px; min-width: 0; }
.reports-col .forecast-card { margin-bottom: 0; }
.report-intro { margin: -4px 0 13px; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.report-form label { display: flex; align-items: center; gap: 5px; color: var(--ink-2); font-size: 12px; font-weight: 600; margin-bottom: 6px; }
.report-form label:not(:first-child) { margin-top: 11px; }
.report-form label > span { color: var(--vermilion); }
.report-form label small { font-weight: 400; color: var(--ink-4); font-size: 12px; margin-left: auto; }
.report-number { display: flex; align-items: center; gap: 7px; }
.report-number :deep(.el-input-number) { width: 147px; }
.report-number :deep(.el-input__wrapper) { background: #fdf5f7; box-shadow: 0 0 0 1px var(--line) inset; }
.report-number em { font-style: normal; font-size: 12px; color: var(--ink-3); }
.report-form :deep(.el-textarea__inner) { background: #fdf5f7; box-shadow: 0 0 0 1px var(--line) inset; border-radius: 8px; font-size: 12px; line-height: 1.75; padding: 8px 10px 22px; resize: none; font-family: inherit; }
.report-form :deep(.el-textarea__inner:focus) { box-shadow: 0 0 0 1px var(--jade) inset; }
.report-submit { margin-top: 13px; font-size: 12px; padding: 11px; }
.report-rule { display: flex; align-items: flex-start; gap: 4px; margin: 9px 0 0; color: var(--ink-4); font-size: 12px; line-height: 1.65; }
.report-rule .el-icon { flex-shrink: 0; margin-top: 2px; font-size: 12px; }
.report-login { background: rgba(250, 238, 240,.66); border: 1px dashed var(--line); border-radius: 11px; padding: 18px 14px 14px; text-align: center; }
.login-seal { width: 36px; height: 36px; display: inline-flex; align-items: center; justify-content: center; border-radius: 50%; color: var(--gold); background: rgba(173, 128, 121,.11); margin-bottom: 6px; font-size: 18px; }
.report-login p { margin: 0 0 12px; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.report-login .btn { font-size: 12px; padding: 10px; }
.report-list { display: flex; flex-direction: column; }
.report-item { display: flex; gap: 9px; padding: 10px 0; border-top: 1px dashed var(--line); }
.report-item:first-child { border-top: 0; padding-top: 0; }
.rep-avatar { width: 28px; height: 28px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center; border-radius: 50%; background: linear-gradient(135deg, #f7eef1, #eedae0); color: #bc5375; font-family: var(--font-serif); font-size: 12px; font-weight: 700; }
.rep-body { flex: 1; min-width: 0; }
.rep-meta { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 4px; }
.rep-meta strong { color: var(--ink); font-size: 12px; font-weight: 600; }
.rep-meta span { color: var(--ink-4); font-size: 12px; white-space: nowrap; }
.rep-count { margin: 0; color: var(--ink-3); font-size: 12px; }
.rep-count strong { color: var(--jade); font-family: Georgia, serif; font-size: 17px; font-weight: 700; margin: 0 2px; }
.rep-remark { margin: 5px 0 0; background: rgba(250, 238, 240,.68); padding: 6px 8px; border-radius: 6px; color: var(--ink-2); font-size: 12px; line-height: 1.75; overflow-wrap: anywhere; }
.report-empty { display: flex; align-items: center; gap: 9px; padding: 10px 1px 5px; }
.report-empty > span { width: 30px; height: 30px; flex-shrink: 0; display: inline-flex; align-items: center; justify-content: center; border: 1px dashed var(--gold); color: var(--gold); border-radius: 8px; font-family: var(--font-serif); font-size: 13px; }
.report-empty p { margin: 0; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.detail-cta { display: flex; align-items: center; justify-content: space-between; gap: 20px; margin-top: 23px; background: linear-gradient(130deg, #88344e, #a83f61); color: #fdf5f7; border-radius: 19px; padding: 23px 27px; overflow: hidden; position: relative; }
.detail-cta::after { content: ""; position: absolute; right: 25%; top: -60px; width: 150px; height: 150px; border: 25px solid rgba(253, 245, 247,.045); border-radius: 50%; pointer-events: none; }
.detail-cta > div { position: relative; z-index: 1; }
.detail-cta .eyebrow { color: #d1aba6; }
.detail-cta h3 { font-family: var(--font-serif); font-size: 21px; font-weight: 800; margin: 4px 0 6px; letter-spacing: .02em; }
.detail-cta p { margin: 0; color: rgba(253, 245, 247,.66); font-size: 12px; line-height: 1.75; }
.detail-cta .btn { flex-shrink: 0; font-size: 12px; padding: 11px 15px; position: relative; z-index: 1; }
.load-error { max-width: 530px; margin: 50px auto; padding: 42px 25px; text-align: center; border-radius: 21px; }
.err-seal { display: inline-flex; width: 46px; height: 46px; align-items: center; justify-content: center; border: 2px solid rgba(188, 94, 111,.6); color: var(--vermilion); font-family: var(--font-serif); font-size: 22px; border-radius: 10px; margin-bottom: 12px; transform: rotate(-5deg); }
.load-error h3 { font-family: var(--font-serif); font-size: 22px; margin: 0 0 8px; }
.load-error p { color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.load-error > div { display: flex; justify-content: center; gap: 8px; margin-top: 17px; }
.detail-loading { background: rgba(253, 245, 247,.8); border-radius: 20px; padding: 35px; }
@media (max-width: 950px) {
  .overview-row { grid-template-columns: 1fr; }
  .quick-info { padding: 17px 5px; }
  .info-grid { grid-template-columns: 1fr; }
  .detail-hero { align-items: flex-start; }
  .hero-actions { flex-direction: column; }
}
@media (max-width: 700px) {
  .detail-top { padding: 18px 0 23px; }
  .back-btn { margin-bottom: 15px; }
  .detail-hero { flex-direction: column; gap: 17px; }
  .hero-actions { flex-direction: row; width: 100%; }
  .hero-actions button { flex: 1; justify-content: center; padding: 0 8px; font-size: 12px; }
  .hero-main h1 { margin-bottom: 8px; }
  .detail-body { padding-top: 17px; }
  .forecast-card { padding: 18px 15px 15px; border-radius: 17px; }
  .section-head h2 { font-size: 20px; }
  .forecast-head { flex-direction: column; gap: 12px; }
  .date-switch { width: 100%; }
  .date-input { flex: 1; width: auto !important; }
  .date-switch > button { width: 33px; height: 33px; }
  .forecast-insights { grid-template-columns: 1fr 1fr; }
  .hour-picks { grid-column: 1 / -1; padding-left: 0; }
  .hour-picks > div { gap: 5px; }
  .hour-picks button { padding: 4px 7px; }
  .rt-number strong { font-size: 46px; }
  .realtime-card { padding: 18px 18px 14px; }
  .quick-info { grid-template-columns: 1fr; gap: 12px; padding: 15px 17px; }
  .qi-item { flex-direction: row; align-items: center; flex-wrap: wrap; gap: 0 9px; padding: 0 0 11px; border-right: 0; border-bottom: 1px solid var(--line-soft); }
  .qi-item:last-child { border-bottom: 0; padding-bottom: 0; }
  .qi-icon { margin-bottom: 0; }
  .qi-item small { margin-bottom: 0; flex: 1; }
  .qi-item strong { font-size: 19px; }
  .qi-item strong.smaller { font-size: 12px; }
  .qi-item p { flex-basis: 100%; margin-top: 3px; padding-left: 36px; }
  .detail-cta { flex-direction: column; align-items: flex-start; padding: 21px 19px; gap: 15px; }
  .detail-cta .btn { width: 100%; justify-content: center; }
  .nearby-row { align-items: flex-start; }
  .nearby-row > span { font-size: 12px; }
  .detail-page { padding-bottom: 55px; }
}
</style>
