<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Search, ArrowRight, Calendar, Clock, Location, ChatDotRound } from '@element-plus/icons-vue'
import ForecastChart from '@/components/ForecastChart.vue'
import { getCalendar, getDestinations, getLotDetail, getLots, getNextHoliday } from '@/api'
import { addDays, longDate, money, pad2, parseDate, priceText, shortDate, todayStr, weekdayOf } from '@/utils/format'

const router = useRouter()
const lots = ref([])
const destinations = ref([])
const nextHoliday = ref(null)
const topDetail = ref(null)
const selectedForecastId = ref(null)
const detailLoading = ref(false)
const loading = ref(true)
const loadError = ref('')
const now = new Date()
const today = todayStr()
const currentHour = now.getHours()
const hours = Array.from({ length: 24 }, (_, h) => h)

const search = reactive({
  destination: '',
  date: today,
  hour: Math.min(23, Math.max(8, currentHour + 1)),
})

const summary = computed(() => {
  const totalSpaces = lots.value.reduce((sum, lot) => sum + Number(lot.totalSpaces || 0), 0)
  const freeSpaces = lots.value.reduce((sum, lot) => sum + Number(lot.freeSpaces || 0), 0)
  const districts = new Set(lots.value.map((lot) => lot.district).filter(Boolean))
  return { totalSpaces, freeSpaces, districts: districts.size, rate: totalSpaces ? Math.round((freeSpaces / totalSpaces) * 100) : 0 }
})

const rankedLots = computed(() => [...lots.value]
  .filter((lot) => lot.status === 'OPEN' && lot.totalSpaces > 0)
  .sort((a, b) => b.freeSpaces / b.totalSpaces - a.freeSpaces / a.totalSpaces || b.freeSpaces - a.freeSpaces))

const forecastOptions = computed(() => rankedLots.value.slice(0, 8))
const recommendedLots = computed(() => rankedLots.value.slice(0, 5))
const forecast = computed(() => topDetail.value?.hourlyForecasts || [])
const selectedHour = computed(() => (search.date === today ? Number(search.hour) : -1))
const forecastBrief = computed(() => {
  const open = forecast.value.filter((item) => item.open !== false)
  if (!open.length) return null
  const peak = open.reduce((best, item) => (item.predictedFreeSpaces > best.predictedFreeSpaces ? item : best), open[0])
  const low = open.reduce((best, item) => (item.predictedFreeSpaces < best.predictedFreeSpaces ? item : best), open[0])
  return { peak, low }
})

const currentHoliday = computed(() => {
  if (!nextHoliday.value) return null
  const info = nextHoliday.value
  return { ...info, start: info.date || info.startDate, end: info.endDate || info.date || info.startDate, count: info.dayCount || info.days || 1 }
})

function sameRestDays(day, info) {
  if (info.holidayName) return day.holidayName === info.holidayName && day.dayType === 'HOLIDAY'
  return day.dayType === 'WEEKEND'
}

async function loadNextHoliday() {
  const info = await getNextHoliday()
  if (!info) return
  const base = { ...info, date: info.date || info.startDate, holidayName: info.holidayName || info.name || '' }
  let end = base.date
  if (base.restDay) {
    const known = new Map()
    for (let step = 1; step <= 10; step += 1) {
      const date = addDays(base.date, step)
      const d = parseDate(date)
      const key = `${d.getFullYear()}-${d.getMonth() + 1}`
      if (!known.has(key)) known.set(key, await getCalendar(d.getFullYear(), d.getMonth() + 1).catch(() => null))
      const day = (known.get(key)?.days || []).find((item) => item.date === date)
      if (day && sameRestDays(day, base)) end = date
      else break
    }
  }
  const count = end ? Math.round((parseDate(end) - parseDate(base.date)) / 86400000) + 1 : 1
  nextHoliday.value = { ...base, endDate: end, dayCount: Math.max(1, count) }
}

async function loadDetail(id) {
  if (!id) { topDetail.value = null; return }
  detailLoading.value = true
  try {
    topDetail.value = await getLotDetail(id, today)
  } catch {
    topDetail.value = null
  } finally {
    detailLoading.value = false
  }
}

watch(selectedForecastId, (id, old) => { if (id && id !== old) loadDetail(id) })

async function loadAll() {
  loading.value = true
  loadError.value = ''
  const [lotsResult, destResult, holidayResult] = await Promise.allSettled([getLots(), getDestinations(), getNextHoliday()])
  if (lotsResult.status === 'fulfilled') lots.value = lotsResult.value || []
  else loadError.value = '车场数据暂时无法加载，请稍后刷新页面。'
  if (destResult.status === 'fulfilled') destinations.value = destResult.value || []
  if (holidayResult.status === 'fulfilled' && holidayResult.value) {
    nextHoliday.value = holidayResult.value
    await loadNextHoliday().catch(() => {})
  }
  selectedForecastId.value = forecastOptions.value[0]?.id ?? null
  if (selectedForecastId.value) await loadDetail(selectedForecastId.value)
  loading.value = false
}

function quickSearch() {
  const destination = String(search.destination || '').trim()
  if (!destination) { ElMessage.warning('请先选择或输入目的地'); return }
  if (search.date < today) { ElMessage.warning('出行日期不能早于今天'); return }
  if (search.date === today && search.hour < currentHour) { ElMessage.warning('到达时间不能早于当前时间'); return }
  router.push({ path: '/finder', query: { destination, date: search.date, hour: search.hour, auto: '1' } })
}

function quickPlan({ q = '', preference = 'BALANCED' } = {}) {
  const query = { auto: '1' }
  if (q) query.q = q
  if (preference) query.preference = preference
  router.push({ path: '/assistant', query })
}

onMounted(loadAll)
</script>

<template>
  <div class="home-page">
    <section class="home-search-band">
      <div class="container">
        <div class="home-heading">
          <div>
            <h1>苏州节假日停车查询</h1>
            <p>{{ longDate(today) }} {{ weekdayOf(today) }} · 查询实时余位、预测走势，比较适合本次出行的停车场</p>
          </div>
          <span class="live-badge"><i></i>数据来自本系统 MySQL</span>
        </div>

        <form class="home-search" @submit.prevent="quickSearch">
          <div class="search-field search-destination">
            <label for="home-destination">目的地</label>
            <el-select id="home-destination" v-model="search.destination" filterable allow-create default-first-option placeholder="输入园林、商圈或停车场名称" aria-label="目的地">
              <el-option v-for="dest in destinations" :key="dest.id" :label="dest.name" :value="dest.name" />
            </el-select>
          </div>
          <div class="search-field">
            <label>出行日期</label>
            <el-date-picker v-model="search.date" type="date" value-format="YYYY-MM-DD" format="YYYY-MM-DD" :clearable="false" :disabled-date="(d) => d < new Date(today + 'T00:00:00')" aria-label="出行日期" />
          </div>
          <div class="search-field search-hour">
            <label>到达时间</label>
            <el-select v-model="search.hour" aria-label="到达时间">
              <el-option v-for="h in hours" :key="h" :label="pad2(h) + ':00'" :value="h" :disabled="search.date === today && h < currentHour" />
            </el-select>
          </div>
          <button class="btn btn-primary search-submit" type="submit"><el-icon><Search /></el-icon>查找车位</button>
        </form>

        <div class="summary-bar" aria-label="当前停车供给概览">
          <div><span>正常开放车场</span><strong>{{ lots.length }}</strong><em>个</em></div>
          <div><span>覆盖区县</span><strong>{{ summary.districts }}</strong><em>个</em></div>
          <div><span>泊位总数</span><strong>{{ summary.totalSpaces.toLocaleString() }}</strong><em>个</em></div>
          <div><span>当前空余</span><strong>{{ summary.freeSpaces.toLocaleString() }}</strong><em>个 · 空闲率 {{ summary.rate }}%</em></div>
        </div>
      </div>
    </section>

    <div class="container home-body">
      <div v-if="loadError" class="home-error"><strong>数据加载失败</strong><span>{{ loadError }}</span><button class="btn btn-ghost btn-sm" type="button" @click="loadAll">重新加载</button></div>
      <div v-else-if="loading" class="home-loading"><span class="spinner"></span>正在读取停车数据…</div>
      <template v-else>
        <div class="home-main-grid">
          <section class="home-panel forecast-panel">
            <header class="panel-header">
              <div>
                <h2>停车余位预测</h2>
                <p v-if="topDetail">{{ topDetail.lot.name }} · {{ shortDate(today) }} 24 小时预计余位与可能区间</p>
                <p v-else>选择车场查看预测</p>
              </div>
              <el-select v-if="forecastOptions.length" v-model="selectedForecastId" class="forecast-select" aria-label="选择预测车场">
                <el-option v-for="lot in forecastOptions" :key="lot.id" :label="lot.name" :value="lot.id" />
              </el-select>
            </header>
            <div v-if="detailLoading" class="forecast-loading"><span class="spinner"></span>正在生成预测…</div>
            <template v-else-if="topDetail && forecast.length">
              <ForecastChart :forecasts="forecast" :total="topDetail.lot.totalSpaces" :highlight-hour="selectedHour" />
              <div v-if="forecastBrief" class="forecast-summary">
                <div><span>当前空余</span><strong>{{ topDetail.lot.freeSpaces }}<small> / {{ topDetail.lot.totalSpaces }} 个</small></strong></div>
                <div><span>预计余位最低</span><strong>{{ forecastBrief.low.predictedFreeSpaces }}<small> 个 · {{ pad2(forecastBrief.low.hour) }}:00</small></strong></div>
                <div><span>预计余位最高</span><strong>{{ forecastBrief.peak.predictedFreeSpaces }}<small> 个 · {{ pad2(forecastBrief.peak.hour) }}:00</small></strong></div>
                <RouterLink :to="{ path: `/lots/${topDetail.lot.id}`, query: { hour: selectedHour >= 0 ? selectedHour : undefined } }" class="text-link">查看车场详情与完整预测 <el-icon><ArrowRight /></el-icon></RouterLink>
              </div>
            </template>
            <div v-else class="home-empty">暂无可展示的预测数据，请稍后重试。</div>
          </section>

          <aside class="home-side">
            <section v-if="currentHoliday" class="home-panel holiday-panel">
              <div class="side-heading"><el-icon><Calendar /></el-icon><h2>下一个休息日</h2></div>
              <div class="holiday-name">{{ currentHoliday.holidayName || '周末' }}<span>{{ currentHoliday.daysUntil }} 天后</span></div>
              <p v-if="currentHoliday.start" class="holiday-date">{{ currentHoliday.start === currentHoliday.end ? shortDate(currentHoliday.start) : `${shortDate(currentHoliday.start)} 至 ${shortDate(currentHoliday.end)}` }}<b v-if="currentHoliday.dayCount > 1"> · 共 {{ currentHoliday.dayCount }} 天</b></p>
              <p class="holiday-note">节假日与调休安排来自系统日历配置，预测会按日期类型调整。</p>
              <RouterLink to="/calendar" class="text-link">查看节假日日历 <el-icon><ArrowRight /></el-icon></RouterLink>
            </section>

            <section class="home-panel assistant-panel">
              <div class="side-heading"><el-icon><ChatDotRound /></el-icon><h2>出行助手</h2></div>
              <p>输入一句出行需求，助手会复述日期、时间和偏好，给出推荐与理由。</p>
              <button type="button" class="assistant-go" @click="quickPlan({ q: '明天上午十点去拙政园，想少走路，预算每小时不超过八元' })">去拙政园，想少走路 <el-icon><ArrowRight /></el-icon></button>
              <div class="assistant-links"><button type="button" @click="quickPlan({ q: '周六下午两点去观前街，想找有充电桩的停车场' })">找带充电桩的车位</button><button type="button" @click="quickPlan({ q: '带老人去苏州博物馆，找步行不超过三百米的停车场' })">步行近一些</button></div>
            </section>
          </aside>
        </div>

        <section class="home-lots">
          <header class="section-header">
            <div><h2>余位相对充裕的停车场</h2><p>按当前空余比例由高到低排列，价格与开放时间来自车场档案。</p></div>
            <RouterLink to="/map" class="text-link">在地图上查看全部 <el-icon><ArrowRight /></el-icon></RouterLink>
          </header>
          <div class="home-lot-list">
            <RouterLink v-for="lot in recommendedLots" :key="lot.id" :to="`/lots/${lot.id}`" class="home-lot-row">
              <div class="lot-main">
                <div class="lot-title-line"><h3>{{ lot.name }}</h3><span v-if="lot.hasCharging" class="feature-tag">充电</span><span v-if="lot.hasAccessible" class="feature-tag">无障碍</span></div>
                <p><el-icon><Location /></el-icon>{{ lot.district }} · {{ lot.address }}</p>
              </div>
              <div class="lot-open"><el-icon><Clock /></el-icon><span>{{ lot.openHours }}</span></div>
              <div class="lot-free"><strong>{{ lot.freeSpaces }}</strong><span>/ {{ lot.totalSpaces }} 个空余</span><div class="free-track"><i :style="{ width: Math.min(100, Math.round(lot.freeSpaces / lot.totalSpaces * 100)) + '%' }"></i></div></div>
              <div class="lot-price"><strong>{{ priceText(lot.pricePerHour) }}</strong><span>/小时 · 日封顶 {{ money(lot.dailyCap) }}</span></div>
            </RouterLink>
          </div>
          <div class="home-more"><RouterLink to="/finder" class="btn btn-primary">按出行需求找车位 <el-icon><ArrowRight /></el-icon></RouterLink><RouterLink to="/map" class="btn btn-ghost">查看全市停车地图</RouterLink></div>
        </section>
      </template>
    </div>
  </div>
</template>

<style scoped>
.home-page { background: var(--paper); }
.home-search-band { background: var(--surface); border-bottom: 1px solid var(--line); padding: 26px 0 0; }
.home-heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 18px; }
.home-heading h1 { margin-bottom: 5px; font-size: 28px; letter-spacing: -0.01em; }
.home-heading p { margin: 0; color: var(--ink-3); font-size: 14px; }
.live-badge { display: inline-flex; align-items: center; gap: 7px; flex-shrink: 0; margin-top: 5px; padding: 5px 10px; border: 1px solid var(--line); border-radius: 8px; background: var(--surface-muted); color: var(--ink-3); font-size: 12.5px; }
.live-badge i { width: 7px; height: 7px; border-radius: 50%; background: #2c8b66; }
.home-search { display: grid; grid-template-columns: minmax(260px, 1.6fr) minmax(180px, 0.8fr) minmax(150px, 0.55fr) auto; align-items: end; gap: 14px; padding: 16px 18px; background: var(--paper); border: 1px solid var(--line); border-radius: 14px; }
.search-field { min-width: 0; }
.search-field label { display: block; margin-bottom: 6px; color: var(--ink-2); font-size: 13px; font-weight: 600; }
.search-field :deep(.el-select), .search-field :deep(.el-date-editor) { width: 100%; }
.search-field :deep(.el-input__wrapper), .search-field :deep(.el-select__wrapper) { min-height: 40px; background: var(--surface) !important; }
.search-submit { height: 40px; min-width: 124px; padding: 0 20px; }
.summary-bar { display: grid; grid-template-columns: repeat(4, 1fr); margin-top: 16px; border-top: 1px solid var(--line-soft); }
.summary-bar > div { display: flex; align-items: baseline; gap: 8px; padding: 14px 18px 16px 0; }
.summary-bar > div + div { padding-left: 24px; border-left: 1px solid var(--line-soft); }
.summary-bar span { color: var(--ink-3); font-size: 13px; }
.summary-bar strong { color: var(--ink); font-family: Georgia, 'Times New Roman', serif; font-size: 25px; font-weight: 600; letter-spacing: -0.02em; }
.summary-bar em { color: var(--ink-3); font-size: 12.5px; font-style: normal; }
.home-body { padding-top: 24px; padding-bottom: 44px; }
.home-error, .home-loading { display: flex; align-items: center; justify-content: center; gap: 10px; min-height: 180px; color: var(--ink-3); }
.home-error { flex-wrap: wrap; }
.home-error strong { color: var(--danger, #b24d56); }
.home-main-grid { display: grid; grid-template-columns: minmax(0, 1.8fr) minmax(290px, 0.72fr); gap: 18px; align-items: stretch; }
.home-panel { background: var(--surface); border: 1px solid var(--line); border-radius: 14px; padding: 20px 22px; }
.panel-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; margin-bottom: 4px; }
.panel-header h2, .side-heading h2, .section-header h2 { margin: 0; font-size: 19px; font-weight: 700; }
.panel-header p { margin: 4px 0 0; color: var(--ink-3); font-size: 13px; }
.forecast-select { width: 220px; flex-shrink: 0; }
.forecast-panel :deep(.forecast-chart) { height: 285px; }
.forecast-loading { display: flex; align-items: center; justify-content: center; gap: 10px; height: 330px; color: var(--ink-3); }
.forecast-summary { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)) auto; align-items: center; gap: 14px; padding-top: 12px; border-top: 1px solid var(--line-soft); }
.forecast-summary > div { display: flex; flex-direction: column; gap: 2px; }
.forecast-summary span { color: var(--ink-3); font-size: 12.5px; }
.forecast-summary strong { font-size: 19px; font-weight: 700; line-height: 1.3; }
.forecast-summary small { color: var(--ink-3); font-size: 12.5px; font-weight: 400; }
.text-link { display: inline-flex; align-items: center; gap: 4px; flex-shrink: 0; color: var(--jade-deep); font-size: 13.5px; font-weight: 600; }
.text-link:hover { color: var(--jade-dark); }
.home-empty { display: grid; place-items: center; min-height: 250px; color: var(--ink-3); font-size: 14px; }
.home-side { display: flex; flex-direction: column; gap: 18px; }
.holiday-panel { flex: 1; background: #fff6f8; }
.side-heading { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; color: var(--jade); }
.side-heading .el-icon { font-size: 18px; }
.side-heading h2 { color: var(--ink); }
.holiday-name { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; font-size: 25px; font-weight: 700; }
.holiday-name span { color: var(--jade); font-size: 14px; font-weight: 600; }
.holiday-date { margin: 3px 0 8px; color: var(--ink-2); font-size: 14px; }
.holiday-date b { font-weight: 600; }
.holiday-note, .assistant-panel > p { margin: 0 0 12px; color: var(--ink-3); font-size: 13px; line-height: 1.75; }
.assistant-panel { background: var(--surface); }
.assistant-go { display: flex; align-items: center; justify-content: space-between; width: 100%; padding: 11px 12px; margin-bottom: 9px; border: 1px solid var(--line); border-radius: 9px; background: var(--surface-muted); color: var(--ink-2); font-size: 13.5px; text-align: left; cursor: pointer; }
.assistant-go:hover { border-color: var(--jade); color: var(--jade-deep); }
.assistant-links { display: flex; flex-wrap: wrap; gap: 8px; }
.assistant-links button { padding: 5px 9px; border: 1px solid var(--line); border-radius: 7px; background: transparent; color: var(--ink-3); font-size: 12.5px; cursor: pointer; }
.assistant-links button:hover { border-color: var(--jade); color: var(--jade-deep); }
.home-lots { margin-top: 30px; }
.section-header { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; margin-bottom: 12px; }
.section-header p { margin: 5px 0 0; color: var(--ink-3); font-size: 13.5px; }
.home-lot-list { background: var(--surface); border: 1px solid var(--line); border-radius: 14px; overflow: hidden; }
.home-lot-row { display: grid; grid-template-columns: minmax(300px, 1.8fr) minmax(120px, 0.65fr) minmax(160px, 0.72fr) minmax(140px, 0.68fr); align-items: center; gap: 18px; padding: 15px 20px; transition: background 0.15s; }
.home-lot-row + .home-lot-row { border-top: 1px solid var(--line-soft); }
.home-lot-row:hover { background: var(--surface-muted); }
.lot-title-line { display: flex; align-items: center; flex-wrap: wrap; gap: 7px; margin-bottom: 3px; }
.lot-title-line h3 { margin: 0; font-size: 16px; font-weight: 700; }
.feature-tag { padding: 1px 6px; border-radius: 4px; background: var(--jade-soft); color: var(--jade-deep); font-size: 12px; }
.lot-main p { display: flex; align-items: center; gap: 4px; margin: 0; color: var(--ink-3); font-size: 13px; }
.lot-main p .el-icon { flex-shrink: 0; }
.lot-open { display: flex; align-items: center; gap: 5px; color: var(--ink-3); font-size: 13px; }
.lot-free { display: grid; grid-template-columns: auto 1fr; column-gap: 5px; align-items: baseline; }
.lot-free strong { font-size: 22px; line-height: 1.2; color: var(--ink); font-family: Georgia, 'Times New Roman', serif; }
.lot-free > span { color: var(--ink-3); font-size: 12.5px; }
.free-track { grid-column: 1 / -1; height: 4px; margin-top: 5px; border-radius: 2px; background: var(--jade-soft); overflow: hidden; }
.free-track i { display: block; height: 100%; border-radius: inherit; background: var(--jade); }
.lot-price { display: flex; flex-direction: column; gap: 1px; }
.lot-price strong { font-size: 18px; line-height: 1.25; }
.lot-price span { color: var(--ink-3); font-size: 12.5px; }
.home-more { display: flex; justify-content: center; gap: 10px; margin-top: 16px; }
@media (max-width: 1020px) {
  .home-search { grid-template-columns: 1fr 1fr 0.6fr auto; }
  .home-main-grid { grid-template-columns: 1fr; }
  .home-side { display: grid; grid-template-columns: 1fr 1fr; }
  .home-lot-row { grid-template-columns: minmax(250px, 1.6fr) 1fr 1fr; }
  .lot-open { display: none; }
}
@media (max-width: 760px) {
  .home-heading { flex-direction: column; gap: 8px; }
  .home-search { grid-template-columns: 1fr 1fr; }
  .search-destination { grid-column: 1 / -1; }
  .search-submit { height: 40px; }
  .summary-bar { grid-template-columns: 1fr 1fr; }
  .summary-bar > div:nth-child(3) { border-left: 0; padding-left: 0; }
  .summary-bar > div { border-top: 1px solid var(--line-soft); }
  .home-side { grid-template-columns: 1fr; }
  .forecast-summary { grid-template-columns: 1fr 1fr; }
  .home-lot-row { grid-template-columns: 1fr 1fr; gap: 8px 12px; }
  .lot-main { grid-column: 1 / -1; }
  .lot-price { text-align: right; }
  .panel-header { flex-direction: column; }
  .forecast-select { width: 100%; }
  .section-header { align-items: flex-start; flex-direction: column; gap: 8px; }
  .home-more { flex-wrap: wrap; }
}
</style>
