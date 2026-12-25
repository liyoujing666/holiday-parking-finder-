<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, ChatDotRound, Check, Clock, Filter, Lightning, Location, Refresh, Search, Star, StarFilled, Timer, TrendCharts, Van, Wallet } from '@element-plus/icons-vue'
import { getDestinations, getParkingPlan, getRecommendations } from '@/api'
import { useAuthStore } from '@/stores/auth'
import { useFavoritesStore } from '@/stores/favorites'
import { addDays, distanceText, hourLabel, money, pad2, parseDate, percent, priceText, shortDate, todayStr, weekdayOf } from '@/utils/format'
import PageIntro from '@/components/PageIntro.vue'

const MAX_WALK = 10000
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const favorites = useFavoritesStore()

const now = new Date()
const today = todayStr()
const nowHour = now.getHours()
const destinations = ref([])
const destLoading = ref(true)
const loading = ref(false)
const result = ref(null)
const plan = ref(null)
const errorMessage = ref('')
const favoriteBusy = ref(null)
const showAdvanced = ref(false)

const defaultHour = Math.max(8, nowHour)
const form = reactive({
  destinationId: null,
  date: today,
  hour: defaultHour,
  durationHours: 3,
  preference: 'BALANCED',
  maxWalkMeters: 1500,
  requireCharging: false,
  requireAccessible: false,
  minFreeSpaces: 0,
  limit: 5,
})

const hourOptions = Array.from({ length: 24 }, (_, i) => i)
const durationOptions = [1, 2, 3, 4, 5, 6, 8, 10, 12, 24]
const walkMarks = { 300: '300m', 1000: '1km', 3000: '3km', 5000: '5km', 10000: '10km' }
const prefOptions = [
  { value: 'BALANCED', label: '均衡推荐', hint: '面面俱到', desc: '距离 45% · 空位 30% · 价格 25%' },
  { value: 'DISTANCE', label: '少走路优先', hint: '把脚步留给风景', desc: '距离 60% · 空位 20% · 价格 20%' },
  { value: 'AVAILABILITY', label: '空位充足优先', hint: '更从容，不扑空', desc: '空位 55% · 距离 25% · 价格 20%' },
  { value: 'PRICE', label: '价格实惠优先', hint: '把预算花在别处', desc: '价格 55% · 距离 25% · 空位 20%' },
]
const activePref = computed(() => prefOptions.find((p) => p.value === form.preference) || prefOptions[0])
const sortedDestinations = computed(() => [...destinations.value].sort((a, b) => a.district.localeCompare(b.district, 'zh')))
const activeFilterCount = computed(() => [form.requireCharging, form.requireAccessible, form.minFreeSpaces > 0].filter(Boolean).length)
const isToday = computed(() => form.date === today)
const currentDateLabel = computed(() => form.date === today ? '今天' : form.date === addDays(today, 1) ? '明天' : `${parseDate(form.date).getMonth() + 1}月${parseDate(form.date).getDate()}日`)

function disabledDate(date) { return date.getTime() < parseDate(addDays(today, -1)).getTime() }
function disabledHour(hour) { return isToday.value && hour < nowHour }
function toggleAdvancedFilters() {
  if (form.requireCharging) form.requireCharging = false
  if (form.requireAccessible) form.requireAccessible = false
  if (form.minFreeSpaces > 0) form.minFreeSpaces = 0
}
function pickInitialDestination() {
  const wanted = route.query.destination ? String(route.query.destination) : ''
  if (wanted && destinations.value.some((d) => String(d.id) === wanted)) return Number(wanted)
  const q = route.query.q ? String(route.query.q).trim().toLowerCase() : ''
  if (q) {
    const matched = destinations.value.find((d) => [d.name, ...(d.aliases || []).split(/[,，、\s]+/)].some((k) => k && (q.includes(k.toLowerCase()) || k.toLowerCase().includes(q))))
    if (matched) return matched.id
  }
  return (destinations.value.find((d) => d.name === '拙政园') || destinations.value[0])?.id || null
}
function applyQuery() {
  if (route.query.q) {
    form.destinationId = pickInitialDestination()
    if (form.destinationId) {
      const d = destinations.value.find((x) => x.id === form.destinationId)
      if (d) form.date = form.date
    }
  } else {
    form.destinationId = pickInitialDestination()
  }
  if (route.query.date && !Number.isNaN(Date.parse(String(route.query.date)))) form.date = String(route.query.date)
  if (route.query.hour !== undefined && route.query.hour !== '' && !Number.isNaN(Number(route.query.hour))) {
    form.hour = Math.max(0, Math.min(23, Number(route.query.hour)))
  }
  if (route.query.duration && !Number.isNaN(Number(route.query.duration))) form.durationHours = Math.max(1, Math.min(24, Number(route.query.duration)))
  if (route.query.preference && prefOptions.some((p) => p.value === route.query.preference)) form.preference = String(route.query.preference)
  if (route.query.maxWalk && !Number.isNaN(Number(route.query.maxWalk))) form.maxWalkMeters = Math.max(300, Math.min(MAX_WALK, Number(route.query.maxWalk)))
  if (form.date === today && form.hour < nowHour) form.hour = Math.max(nowHour, 0)
}
function payload() {
  return {
    destinationId: form.destinationId,
    date: form.date,
    hour: form.hour,
    durationHours: form.durationHours,
    preference: form.preference,
    maxWalkMeters: form.maxWalkMeters,
    requireCharging: form.requireCharging,
    requireAccessible: form.requireAccessible,
    minFreeSpaces: form.minFreeSpaces,
    limit: form.limit,
  }
}
async function search() {
  if (!form.destinationId) { ElMessage.warning('请先选择目的地'); return }
  if (form.date === today && form.hour < nowHour) {
    form.hour = nowHour
    ElMessage.info('已为你调整为当前时段，不能查询今天已经过去的时间')
  }
  loading.value = true
  errorMessage.value = ''
  try {
    const [recommendation, assurance] = await Promise.all([
      getRecommendations(payload()),
      getParkingPlan(payload()).catch(() => null),
    ])
    result.value = recommendation
    plan.value = assurance
  } catch (error) {
    errorMessage.value = error.message || '推荐服务暂时不可用，请稍后再试'
    result.value = null
    plan.value = null
    ElMessage.error(errorMessage.value)
  } finally {
    loading.value = false
  }
}
function resetForm() {
  form.date = today
  form.hour = defaultHour
  form.durationHours = 3
  form.preference = 'BALANCED'
  form.maxWalkMeters = 1500
  form.requireCharging = false
  form.requireAccessible = false
  form.minFreeSpaces = 0
  form.limit = 5
  search()
}
function relaxWalk() { form.maxWalkMeters = Math.min(MAX_WALK, form.maxWalkMeters < 3000 ? 3000 : MAX_WALK); search() }
function relaxFilters() { toggleAdvancedFilters(); search() }
function relaxFree() { form.minFreeSpaces = 0; search() }
function isFavorite(lotId) { return auth.isLoggedIn && favorites.has(lotId) }
async function toggleFavorite(lot) {
  if (!auth.isLoggedIn) {
    ElMessage.info('登录后即可收藏心仪停车场')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (favoriteBusy.value) return
  favoriteBusy.value = lot.id
  try {
    const favored = await favorites.toggle(lot.id)
    ElMessage.success(favored ? '已加入我的收藏' : '已取消收藏')
  } catch (error) { ElMessage.error(error.message || '收藏操作失败') } finally { favoriteBusy.value = null }
}
function askAssistant() {
  const dest = destinations.value.find((d) => d.id === form.destinationId)
  const when = `${currentDateLabel}${hourLabel(form.hour)}去${dest?.name || '目的地'}停车，停留${form.durationHours}小时，${activePref.value.label}，步行不超过${form.maxWalkMeters}米${form.requireCharging ? '，需要充电桩' : ''}${form.requireAccessible ? '，需要无障碍车位' : ''}`
  router.push({ name: 'assistant', query: { q: when } })
}
function scoreWidth(score) { return `${Math.max(0, Math.min(100, Number(score) || 0))}%` }
function weightLabel(weight) { return `${Math.round(Number(weight) * 100)}%` }

watch(() => form.date, (date) => {
  if (date === today && form.hour < nowHour) {
    form.hour = Math.max(nowHour, 0)
    ElMessage.info('已切换为当前时段，今天不能选择已经过去的时间')
  }
})
watch(() => form.destinationId, () => { if (result.value && result.value.destination?.id !== form.destinationId) errorMessage.value = '' })

onMounted(async () => {
  if (auth.isLoggedIn) favorites.fetch()
  try {
    destinations.value = await getDestinations() || []
    applyQuery()
    await search()
  } catch (error) {
    errorMessage.value = error.message || '目的地加载失败，请稍后重试'
  } finally { destLoading.value = false }
})
</script>

<template>
  <div class="finder-page">
    <PageIntro title="智慧找位" description="选好目的地、日期与偏好，比较预计余位、步行距离和停车费用。">
      <template #extra><button class="btn btn-ghost intro-ai" type="button" @click="askAssistant"><el-icon><ChatDotRound /></el-icon>说不清需求？交给出行助手</button></template>
    </PageIntro>

    <section class="container finder-body">
      <aside class="finder-aside">
        <form class="finder-form paper-card" @submit.prevent="search">
            <div class="form-title"><div><span class="step-no">01</span><h2>设置出行条件</h2></div><button type="button" class="reset-link" @click="resetForm"><el-icon><Refresh /></el-icon>重置条件</button></div>

          <div class="form-group">
            <label class="form-label" for="destination-select"><el-icon><Location /></el-icon>目的地</label>
            <el-select id="destination-select" v-model="form.destinationId" filterable placeholder="搜索园林、商圈或车站" :loading="destLoading" size="large" aria-label="选择目的地">
              <el-option v-for="d in sortedDestinations" :key="d.id" :label="d.name" :value="d.id">
                <div class="dest-option"><span>{{ d.name }}</span><small>{{ d.district }} · {{ d.category }}</small></div>
              </el-option>
            </el-select>
          </div>

          <div class="form-row">
            <div class="form-group">
              <label class="form-label"><el-icon><Clock /></el-icon>出行日期</label>
              <el-date-picker v-model="form.date" type="date" value-format="YYYY-MM-DD" format="YYYY-MM-DD" placeholder="选择日期" :clearable="false" :disabled-date="disabledDate" aria-label="出行日期" />
            </div>
            <div class="form-group">
              <label class="form-label"><el-icon><Timer /></el-icon>到达时间</label>
              <el-select v-model="form.hour" aria-label="到达时间"><el-option v-for="h in hourOptions" :key="h" :label="`${pad2(h)}:00`" :value="h" :disabled="disabledHour(h)" /></el-select>
            </div>
          </div>
          <div class="form-row duration-row">
            <div class="form-group">
              <label class="form-label"><el-icon><Clock /></el-icon>预计停留</label>
              <el-select v-model="form.durationHours" aria-label="预计停留时长"><el-option v-for="d in durationOptions" :key="d" :label="`${d} 小时`" :value="d" /></el-select>
            </div>
            <div class="form-hint-card"><span>节假日</span><strong>{{ result?.dayTypeLabel || '智能识别' }}</strong><small v-if="result?.holidayName">{{ result.holidayName }}</small><small v-else>{{ shortDate(form.date) }} {{ weekdayOf(form.date) }}</small></div>
          </div>

          <div class="form-divider"></div>
            <div class="pref-head"><span class="step-no">02</span><div><h3>选择推荐偏好</h3><small>不同偏好会调整距离、余位和价格的权重</small></div></div>
          <div class="pref-grid">
            <button v-for="p in prefOptions" :key="p.value" type="button" class="pref-option" :class="{ active: form.preference === p.value }" :aria-pressed="form.preference === p.value" @click="form.preference = p.value">
              <span class="pref-radio"><i></i></span>
              <span class="pref-copy"><strong>{{ p.label }}</strong><small>{{ p.hint }}</small><em>{{ p.desc }}</em></span>
            </button>
          </div>

          <div class="walk-block">
            <div class="walk-head"><label><el-icon><Van /></el-icon>可接受的最大步行距离</label><strong>{{ distanceText(form.maxWalkMeters) }}以内</strong></div>
            <el-slider v-model="form.maxWalkMeters" :min="300" :max="MAX_WALK" :step="100" :marks="walkMarks" :show-tooltip="false" aria-label="最大步行距离" />
            <div class="walk-scale"><span>只停目的地旁</span><span>愿意多走几步</span></div>
          </div>

          <button type="button" class="advanced-toggle" :class="{ open: showAdvanced }" :aria-expanded="showAdvanced" @click="showAdvanced = !showAdvanced"><el-icon><Filter /></el-icon><span>更多筛选</span><small v-if="activeFilterCount">已选 {{ activeFilterCount }} 项</small><el-icon class="chevron"><ArrowRight /></el-icon></button>
          <div v-if="showAdvanced" class="advanced-box">
            <div class="adv-switch"><div><strong><el-icon><Lightning /></el-icon>需要充电桩</strong><small>仅推荐配备充电设施的停车场</small></div><el-switch v-model="form.requireCharging" aria-label="需要充电桩" /></div>
            <div class="adv-switch"><div><strong>需要无障碍车位</strong><small>优先照顾同行老人或行动不便者</small></div><el-switch v-model="form.requireAccessible" aria-label="需要无障碍车位" /></div>
            <div class="adv-number"><label for="min-free">到达时至少保留空位</label><el-input-number id="min-free" v-model="form.minFreeSpaces" :min="0" :max="5000" :step="1" controls-position="right" /><span>个</span></div>
            <div class="adv-number"><label for="res-limit">最多展示结果</label><el-input-number id="res-limit" v-model="form.limit" :min="1" :max="10" :step="1" controls-position="right" /><span>个</span></div>
          </div>

            <button class="btn btn-primary btn-block search-btn" type="submit" :disabled="loading"><span v-if="loading" class="btn-spinner"></span><el-icon v-else><Search /></el-icon>{{ loading ? '正在计算推荐…' : '查找推荐停车场' }}</button>
          <p class="form-note"><el-icon><TrendCharts /></el-icon>余位为预测值，实际以现场为准</p>
        </form>
      </aside>

      <main class="finder-results">
        <template v-if="loading && !result">
          <div class="result-skeleton paper-card"><el-skeleton :rows="3" animated /></div>
          <div v-for="i in 3" :key="i" class="rec-skeleton paper-card"><el-skeleton :rows="6" animated /></div>
        </template>
        <div v-else-if="errorMessage && !result" class="state-box paper-card error-state"><div class="state-mark">!</div><h3>这次没有找到答案</h3><p>{{ errorMessage }}</p><button class="btn btn-primary" type="button" @click="search">再试一次</button></div>
        <template v-else-if="result">
          <div class="result-banner paper-card" :class="{ refreshing: loading }">
            <div class="banner-seal">荐</div>
            <div class="banner-main">
              <div class="banner-loc"><el-icon><Location /></el-icon>{{ result.destination?.district }} · {{ result.destination?.category }}</div>
              <h1>去{{ result.destination?.name }}的<span>停车推荐</span></h1>
              <div class="banner-chips">
                <span><el-icon><Clock /></el-icon>{{ shortDate(result.date) }} {{ result.weekdayLabel }} · {{ result.dayTypeLabel }}</span>
                <span v-if="result.holidayName" class="chip-holiday">{{ result.holidayName }}</span>
                <span><el-icon><Timer /></el-icon>{{ result.hourLabel }} 到达 · 停留 {{ result.durationHours }} 小时</span>
                <span><el-icon><Van /></el-icon>{{ result.maxWalkMeters }}m 以内</span>
              </div>
            </div>
            <div class="banner-summary"><small>{{ result.evaluatedCount }} 座开放车场中</small><strong>{{ result.evaluatedCount - result.candidateCount ?? '—' }}<span> 座未匹配</span></strong><p>{{ result.summary }}</p></div>
          </div>

          <div class="result-toolbar">
            <div class="toolbar-left"><strong>{{ activePref.label }}</strong><span>{{ activePref.desc }}</span></div>
            <button type="button" class="assistant-link" @click="askAssistant"><el-icon><ChatDotRound /></el-icon>让助手帮我调整需求<el-icon><ArrowRight /></el-icon></button>
          </div>

          <section v-if="plan && !loading" class="assurance-panel" aria-label="停车保障方案">
            <div class="assurance-head">
              <div>
                <span class="assurance-label">双保险方案</span>
                <h2>{{ plan.headline }}</h2>
              </div>
              <div class="assurance-level" :class="{ single: !plan.backup }">
                <strong>{{ plan.protectionLabel }}</strong>
                <span v-if="plan.primary">首选预测下限 {{ plan.bufferSpaces }} 个空位</span>
              </div>
            </div>
            <p class="assurance-summary">{{ plan.summary }}</p>
            <div v-if="plan.primary" class="assurance-route">
              <RouterLink :to="`/lots/${plan.primary.lot.id}`" class="route-stop primary-stop">
                <span>首选</span>
                <div><strong>{{ plan.primary.lot.name }}</strong><p>预计 {{ plan.primary.forecast.predictedFreeSpaces }} 个空位 · 约 {{ plan.primary.distanceMeters }} 米 / {{ plan.primary.walkingMinutes }} 分钟</p></div>
                <em>{{ priceText(plan.primary.estimatedPrice) }}</em>
              </RouterLink>
              <template v-if="plan.backup">
                <div class="route-link" aria-hidden="true"><el-icon><ArrowRight /></el-icon><span>首选紧张时切换</span></div>
                <RouterLink :to="`/lots/${plan.backup.lot.id}`" class="route-stop backup-stop">
                  <span>备选</span>
                  <div><strong>{{ plan.backup.lot.name }}</strong><p>预计 {{ plan.backup.forecast.predictedFreeSpaces }} 个空位 · 约 {{ plan.backup.distanceMeters }} 米 / {{ plan.backup.walkingMinutes }} 分钟</p></div>
                  <em>{{ priceText(plan.backup.estimatedPrice) }}</em>
                </RouterLink>
              </template>
              <div v-else class="route-empty">当前条件下没有第二个符合条件的车场，建议放宽筛选或错峰出行。</div>
            </div>
            <div v-if="plan.alternatives?.length" class="assurance-alternatives">
              <strong>同车场错峰建议</strong>
              <div class="alt-list">
                <div v-for="alt in plan.alternatives" :key="alt.hour" class="alt-item">
                  <span>{{ alt.hourLabel }} · {{ alt.direction }}</span>
                  <b>预计 {{ alt.primaryFreeSpaces }} 个空位</b>
                  <em>比所选时段 +{{ alt.gainSpaces }} 个</em>
                </div>
              </div>
            </div>
            <ul v-if="plan.actions?.length" class="assurance-actions">
              <li v-for="action in plan.actions" :key="action">{{ action }}</li>
            </ul>
          </section>

          <div v-if="loading" class="inline-loading"><span class="spinner"></span>正在重新匹配更适合你的车位…</div>
          <div v-else-if="!result.recommendations?.length" class="state-box paper-card empty-result">
            <div class="state-mark">空</div>
            <h3>条件刚好有点苛刻，试着放宽一点</h3>
            <p>{{ result.summary }}</p>
            <div class="relax-actions">
              <button v-if="result.maxWalkMeters < MAX_WALK" class="btn btn-primary" type="button" @click="relaxWalk">步行距离放宽到 {{ result.maxWalkMeters < 3000 ? '3km' : '10km' }}</button>
              <button v-if="result.requireCharging || result.requireAccessible" class="btn btn-ghost" type="button" @click="relaxFilters">取消设施筛选</button>
              <button v-if="result.minFreeSpaces > 0" class="btn btn-ghost" type="button" @click="relaxFree">不限制最少空位</button>
            </div>
          </div>
          <template v-else>
            <div class="result-count"><span>为你找到 <strong>{{ result.recommendations.length }}</strong> 个有理由的选择</span><small>按匹配度从高到低排序</small></div>
            <div class="rec-list">
              <article v-for="(item, index) in result.recommendations" :key="item.lot.id" class="rec-card paper-card" :class="{ first: index === 0 }">
                <div class="rec-head">
                  <div class="rec-rank"><span>{{ pad2(index + 1) }}</span><i v-if="index === 0">首选</i></div>
                  <div class="rec-title">
                    <div class="rec-district"><el-icon><Location /></el-icon>{{ item.lot.district }}<span v-if="item.lot.operator"> · {{ item.lot.operator }}</span></div>
                    <h2><RouterLink :to="`/lots/${item.lot.id}`">{{ item.lot.name }}</RouterLink></h2>
                    <p>{{ item.lot.address }}</p>
                  </div>
                  <div class="rec-action">
                    <button type="button" class="mini-fav" :class="{ active: isFavorite(item.lot.id) }" :disabled="favoriteBusy === item.lot.id" :aria-label="isFavorite(item.lot.id) ? '取消收藏' : '收藏停车场'" @click="toggleFavorite(item.lot)"><el-icon :size="19"><StarFilled v-if="isFavorite(item.lot.id)" /><Star v-else /></el-icon></button>
                    <div class="match-score"><div><strong>{{ Number(item.matchScore).toFixed(1) }}</strong><small>匹配度</small></div></div>
                  </div>
                </div>

                <div class="rec-metrics">
                  <div class="rec-metric forecast-metric">
                    <div class="rm-label"><span class="rm-icon green"><el-icon><TrendCharts /></el-icon></span>预计到达时余位</div>
                    <div class="rm-value"><strong>{{ item.forecast.predictedFreeSpaces }}</strong><em>个</em></div>
                    <div class="rm-note">可能区间 {{ item.forecast.freeRangeLow }}–{{ item.forecast.freeRangeHigh }} · 当前 <b>{{ item.lot.freeSpaces }}</b></div>
                  </div>
                  <div class="rec-metric">
                    <div class="rm-label"><span class="rm-icon gold"><el-icon><Van /></el-icon></span>距{{ result.destination?.name }}与步行</div>
                    <div class="rm-value"><strong>{{ item.distanceMeters }}</strong><em>米 · 约 {{ item.walkingMinutes }} 分钟</em></div>
                    <div class="rm-note">步行距离与时间为地图估算</div>
                  </div>
                  <div class="rec-metric">
                    <div class="rm-label"><span class="rm-icon red"><el-icon><Wallet /></el-icon></span>预计停车花费</div>
                    <div class="rm-value"><strong>{{ priceText(item.estimatedPrice) }}</strong><em v-if="item.dailyCapApplied">已触发封顶</em><em v-else>{{ result.durationHours }} 小时</em></div>
                    <div class="rm-note">参考价 {{ priceText(item.lot.pricePerHour) }}/时 · {{ Number(item.lot.dailyCap) > 0 ? `封顶 ${priceText(item.lot.dailyCap)}` : '无日封顶' }}</div>
                  </div>
                </div>

                <div class="rec-body">
                  <div class="reasons">
                    <h3><span class="reason-mark">由</span>为什么推荐它</h3>
                    <ul>
                      <li v-for="reason in item.reasons" :key="reason"><span class="reason-check"><el-icon><Check /></el-icon></span><span>{{ reason }}</span></li>
                    </ul>
                    <div class="lot-traits">
                      <span v-if="item.lot.hasCharging" class="tag jade"><el-icon><Lightning /></el-icon>充电桩</span>
                      <span v-if="item.lot.hasAccessible" class="tag">无障碍车位</span>
                      <span v-if="item.lot.hasGuard" class="tag">现场值守</span>
                      <span v-if="item.forecast.confidence >= 0.8" class="tag gold">预测置信度 {{ percent(item.forecast.confidence, 0) }}</span>
                    </div>
                  </div>
                  <div class="scores">
                    <div class="scores-title"><span>匹配度拆解</span><small>满分 100</small></div>
                    <div class="score-row"><div class="score-label"><span>距离得分</span><small>权重 {{ weightLabel(result.distanceWeight) }}</small></div><div class="score-track"><i class="jade" :style="{ width: scoreWidth(item.distanceScore) }"></i></div><strong>{{ Number(item.distanceScore).toFixed(1) }}</strong></div>
                    <div class="score-row"><div class="score-label"><span>余位得分</span><small>权重 {{ weightLabel(result.availabilityWeight) }}</small></div><div class="score-track"><i class="gold" :style="{ width: scoreWidth(item.availabilityScore) }"></i></div><strong>{{ Number(item.availabilityScore).toFixed(1) }}</strong></div>
                    <div class="score-row"><div class="score-label"><span>价格得分</span><small>权重 {{ weightLabel(result.priceWeight) }}</small></div><div class="score-track"><i class="red" :style="{ width: scoreWidth(item.priceScore) }"></i></div><strong>{{ Number(item.priceScore).toFixed(1) }}</strong></div>
                    <p class="score-explain">综合得分由以上三项加权求和，不只看空位多少。</p>
                  </div>
                </div>

                <div class="rec-foot">
                  <span class="rec-hours"><el-icon><Clock /></el-icon>开放时段 {{ item.lot.openHours }}</span>
                  <div class="rec-buttons">
                    <RouterLink :to="{ path: `/lots/${item.lot.id}`, query: { date: result.date, hour: result.hour, from: 'finder' } }" class="btn btn-ghost btn-sm">查看 24 小时走势</RouterLink>
                    <RouterLink :to="`/lots/${item.lot.id}`" class="btn btn-primary btn-sm">查看车场详情<el-icon><ArrowRight /></el-icon></RouterLink>
                  </div>
                </div>
              </article>
            </div>
            <p class="result-disclaimer">推荐结果基于平台实时余位、历史节假日规律与地图直线距离估算生成，仅供出行决策参考；停车费用以车场现场公示为准。</p>
          </template>
        </template>
      </main>
    </section>
  </div>
</template>

<style scoped>
.finder-page { padding-bottom: 85px; background: linear-gradient(180deg, #fbeff1 0 300px, transparent 300px); }
.intro-ai { font-size: 12.5px; padding: 10px 15px; }
.finder-body { display: grid; grid-template-columns: 355px minmax(0, 1fr); gap: 27px; align-items: start; padding-top: 37px; }
.finder-aside { min-width: 0; }
.finder-form { padding: 23px 22px 20px; border-radius: 20px; position: sticky; top: 92px; }
.form-title { display: flex; justify-content: space-between; align-items: center; margin-bottom: 19px; }
.form-title > div { display: flex; align-items: center; gap: 9px; }
.form-title h2 { margin: 0; font-family: var(--font-serif); color: var(--ink); font-size: 18px; font-weight: 800; }
.step-no { font-family: Georgia, serif; font-style: italic; font-size: 21px; color: var(--vermilion); opacity: 0.9; }
.reset-link { display: inline-flex; align-items: center; gap: 3px; background: transparent; border: 0; cursor: pointer; color: var(--ink-3); font-size: 12px; padding: 4px 0; }
.reset-link:hover { color: var(--vermilion); }
.form-group { display: flex; flex-direction: column; gap: 7px; margin-bottom: 14px; min-width: 0; flex: 1; }
.form-label { display: inline-flex; align-items: center; gap: 5px; color: var(--ink-2); font-size: 12px; font-weight: 600; }
.form-label .el-icon { color: var(--gold); font-size: 13px; }
.form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 11px; }
.finder-form :deep(.el-select), .finder-form :deep(.el-date-editor) { width: 100%; }
.finder-form :deep(.el-input__wrapper), .finder-form :deep(.el-select__wrapper) { background: #fcf3f5; box-shadow: 0 0 0 1px rgba(209, 190, 188, 0.56) inset; border-radius: 9px; min-height: 38px; }
.finder-form :deep(.el-input__wrapper.is-focus), .finder-form :deep(.el-select__wrapper.is-focused) { box-shadow: 0 0 0 1px var(--jade) inset !important; background: #fdf5f7; }
.dest-option { display: flex; align-items: center; justify-content: space-between; gap: 15px; }
.dest-option small { color: var(--ink-3); font-size: 12px; }
.form-hint-card { flex: 1; margin-top: 21px; min-height: 38px; display: flex; align-items: center; gap: 6px; padding: 0 10px; border-radius: 9px; background: rgba(178, 63, 99, 0.065); border: 1px dashed rgba(178, 63, 99,.22); overflow: hidden; }
.form-hint-card span { font-size: 12px; color: var(--ink-3); white-space: nowrap; }
.form-hint-card strong { font-size: 12px; color: var(--jade); white-space: nowrap; }
.form-hint-card small { font-size: 12px; color: var(--gold); margin-left: auto; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.form-divider { height: 1px; border-top: 1px dashed var(--line); margin: 5px 0 16px; }
.pref-head { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; }
.pref-head h3 { margin: 0 0 2px; font-family: var(--font-serif); font-size: 16px; font-weight: 800; color: var(--ink); }
.pref-head small { font-size: 12px; color: var(--ink-3); }
.pref-grid { display: flex; flex-direction: column; gap: 7px; margin-bottom: 20px; }
.pref-option { display: flex; align-items: flex-start; gap: 9px; text-align: left; width: 100%; padding: 10px 11px; background: rgba(252, 243, 245, 0.6); border: 1px solid rgba(214, 198, 196, 0.56); border-radius: 10px; cursor: pointer; color: var(--ink); transition: all 0.2s; }
.pref-option:hover { border-color: rgba(178, 63, 99, 0.48); background: rgba(253, 245, 247, 0.9); }
.pref-option.active { border-color: var(--jade); background: rgba(178, 63, 99, 0.055); box-shadow: 0 0 0 1px rgba(178, 63, 99, 0.2); }
.pref-radio { width: 15px; height: 15px; border-radius: 50%; border: 1.5px solid #c6b8bc; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; margin-top: 2px; transition: all 0.2s; }
.pref-radio i { width: 7px; height: 7px; border-radius: 50%; background: transparent; }
.pref-option.active .pref-radio { border-color: var(--jade); }
.pref-option.active .pref-radio i { background: var(--jade); }
.pref-copy { display: grid; grid-template-columns: auto 1fr; column-gap: 7px; row-gap: 3px; align-items: baseline; flex: 1; }
.pref-copy strong { font-size: 12.5px; font-weight: 600; color: var(--ink); }
.pref-copy small { color: var(--ink-3); font-size: 12px; }
.pref-copy em { grid-column: 1 / -1; font-style: normal; font-family: Georgia, 'Times New Roman', serif; font-size: 12px; color: var(--ink-4); letter-spacing: 0.01em; }
.pref-option.active .pref-copy em { color: rgba(139, 48, 77, 0.7); }
.walk-block { margin-bottom: 13px; }
.walk-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 4px; }
.walk-head label { display: inline-flex; align-items: center; gap: 4px; font-size: 12px; color: var(--ink-2); }
.walk-head label .el-icon { color: var(--gold); }
.walk-head strong { color: var(--jade); font-size: 12.5px; font-family: var(--font-serif); }
.walk-block :deep(.el-slider) { padding: 0 6px; margin: 10px 0 3px; }
.walk-block :deep(.el-slider__runway) { height: 4px; background: #edd0d5; }
.walk-block :deep(.el-slider__bar) { height: 4px; background: linear-gradient(90deg, #c66f8b, var(--jade)); }
.walk-block :deep(.el-slider__button) { width: 15px; height: 15px; border: 2px solid var(--jade); background: #fdf5f7; }
.walk-block :deep(.el-slider__stop) { width: 2px; height: 5px; border-radius: 1px; background: #c7b3b0; top: -4px; }
.walk-block :deep(.el-slider__marks-text) { font-size: 12px; color: var(--ink-4); margin-top: 13px; white-space: nowrap; font-family: Georgia, serif; }
.walk-scale { display: flex; justify-content: space-between; color: var(--ink-4); font-size: 12px; margin-top: 21px; padding: 0 1px; }
.advanced-toggle { display: flex; align-items: center; gap: 5px; width: 100%; padding: 10px 0 9px; background: transparent; border: 0; border-top: 1px dashed var(--line); color: var(--ink-3); font-size: 12px; cursor: pointer; }
.advanced-toggle small { background: var(--vermilion-soft); color: var(--vermilion); padding: 1px 6px; border-radius: 10px; font-size: 12px; margin-left: 3px; }
.advanced-toggle .chevron { margin-left: auto; font-size: 12px; transition: transform 0.2s; }
.advanced-toggle.open .chevron { transform: rotate(90deg); }
.advanced-box { padding: 12px 12px 9px; background: rgba(250, 238, 240, 0.85); border-radius: 11px; margin-bottom: 12px; animation: fadeIn .2s; }
.adv-switch { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 6px 0 9px; border-bottom: 1px solid rgba(226, 213, 211,.6); margin-bottom: 8px; }
.adv-switch div { display: flex; flex-direction: column; gap: 2px; }
.adv-switch strong { display: flex; align-items: center; gap: 4px; color: var(--ink); font-size: 12px; font-weight: 600; }
.adv-switch strong .el-icon { color: var(--gold); }
.adv-switch small { color: var(--ink-3); font-size: 12px; }
.adv-number { display: flex; align-items: center; gap: 5px; margin: 8px 0; }
.adv-number label { font-size: 12px; color: var(--ink-2); flex: 1; }
.adv-number span { font-size: 12px; color: var(--ink-3); }
.adv-number :deep(.el-input-number) { width: 97px; }
.search-btn { margin-top: 5px; padding: 12px 10px; font-size: 13.5px; }
.search-btn:disabled { opacity: 0.8; cursor: wait; }
.btn-spinner { width: 14px; height: 14px; border: 1.5px solid rgba(255, 255, 255,.35); border-top-color: #fff; border-radius: 50%; animation: spin .7s linear infinite; }
.form-note { display: flex; justify-content: center; align-items: center; gap: 4px; color: var(--ink-4); font-size: 12px; margin: 11px 0 0; }
.finder-results { min-width: 0; }
.result-skeleton { margin-bottom: 17px; padding: 26px; }
.rec-skeleton { margin-bottom: 15px; padding: 28px; }
.error-state { min-height: 290px; }
.state-mark { width: 48px; height: 48px; display: inline-flex; align-items: center; justify-content: center; border-radius: 50%; background: var(--vermilion-soft); color: var(--vermilion); font-family: var(--font-serif); font-size: 23px; font-weight: 700; border: 1px solid rgba(188, 94, 111,.19); }
.state-box h3 { margin: 13px 0 7px; font-family: var(--font-serif); font-size: 22px; }
.state-box p { max-width: 480px; line-height: 1.75; font-size: 12.5px; }
.result-banner { position: relative; display: flex; gap: 17px; align-items: center; padding: 25px 26px; border-radius: 19px; background: linear-gradient(105deg, #fdf5f7 0%, #fbebee 100%); overflow: hidden; margin-bottom: 16px; }
.result-banner.refreshing { opacity: 0.64; }
.result-banner::after { content: ""; width: 130px; height: 130px; border-radius: 50%; border: 21px solid rgba(173, 128, 121, 0.065); position: absolute; right: -43px; top: -48px; }
.banner-seal { flex-shrink: 0; width: 46px; height: 46px; border-radius: 9px; background: var(--vermilion); color: #fdf5f7; font-family: var(--font-serif); font-size: 25px; font-weight: 800; display: flex; align-items: center; justify-content: center; box-shadow: 0 7px 13px -6px rgba(168, 56, 77, 0.58); transform: rotate(-4deg); }
.banner-main { min-width: 0; flex: 1; }
.banner-loc { display: flex; align-items: center; gap: 4px; font-size: 12px; font-weight: 600; color: var(--jade); letter-spacing: 0.03em; margin-bottom: 4px; }
.banner-main h1 { margin: 0 0 10px; font-family: var(--font-serif); font-size: 23px; font-weight: 800; color: var(--ink); letter-spacing: 0.01em; }
.banner-main h1 span { color: var(--jade); }
.banner-chips { display: flex; flex-wrap: wrap; gap: 6px 7px; }
.banner-chips > span { display: inline-flex; align-items: center; gap: 4px; padding: 4px 8px; background: rgba(253, 245, 247, 0.85); border: 1px solid rgba(208, 192, 190,.68); border-radius: 6px; color: var(--ink-2); font-size: 12px; white-space: nowrap; }
.banner-chips > span.chip-holiday { background: var(--gold-soft); border-color: rgba(173, 128, 121,.32); color: #8c534a; }
.banner-summary { position: relative; z-index: 1; flex-shrink: 0; border-left: 1px solid var(--line); padding-left: 20px; max-width: 185px; }
.banner-summary > small { display: block; color: var(--ink-3); font-size: 12px; margin-bottom: 3px; }
.banner-summary > strong { display: block; font-family: Georgia, serif; font-size: 34px; line-height: 1.15; color: var(--vermilion); }
.banner-summary > strong span { font-family: var(--font-sans); font-size: 12px; font-weight: 400; color: var(--ink-3); }
.banner-summary p { margin: 5px 0 0; color: var(--ink-3); font-size: 12px; line-height: 1.55; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.result-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 3px 3px 14px; }
.toolbar-left { display: flex; align-items: baseline; flex-wrap: wrap; gap: 5px 9px; }
.toolbar-left strong { font-family: var(--font-serif); color: var(--ink); font-size: 13px; }
.toolbar-left span { color: var(--ink-3); font-size: 12px; }
.assistant-link { display: inline-flex; align-items: center; gap: 4px; border: 0; background: transparent; color: var(--jade); font-size: 12px; cursor: pointer; padding: 4px 0; white-space: nowrap; }
.assistant-link:hover { color: var(--jade-deep); }
.assistant-link .el-icon:first-child { font-size: 14px; }
.inline-loading { display: flex; align-items: center; justify-content: center; gap: 8px; padding: 22px; color: var(--ink-3); font-size: 12px; }
.spinner { width: 15px; height: 15px; border: 2px solid rgba(178, 63, 99,.2); border-top-color: var(--jade); border-radius: 50%; animation: spin .8s linear infinite; display: inline-block; }
.result-count { display: flex; align-items: baseline; justify-content: space-between; padding: 0 3px 9px; color: var(--ink-3); font-size: 12px; }
.result-count strong { font-family: Georgia, serif; color: var(--jade); font-size: 15px; font-weight: 700; }
.result-count small { font-size: 12px; color: var(--ink-4); }
.rec-card { border-radius: 18px; padding: 21px 23px 15px; margin-bottom: 15px; overflow: hidden; position: relative; transition: box-shadow .25s, border-color .25s; }
.rec-card:hover { box-shadow: var(--shadow-md); }
.rec-card.first { border-color: rgba(178, 63, 99, 0.36); }
.rec-card.first::before { content: ""; position: absolute; left: 0; top: 24px; bottom: 24px; width: 3px; border-radius: 0 3px 3px 0; background: var(--jade); }
.rec-head { display: flex; align-items: flex-start; gap: 11px; margin-bottom: 16px; }
.rec-rank { display: flex; flex-direction: column; align-items: center; gap: 2px; width: 31px; flex-shrink: 0; padding-top: 1px; }
.rec-rank span { font-family: Georgia, serif; font-size: 22px; line-height: 1.1; font-style: italic; color: var(--gold); }
.rec-rank i { font-style: normal; font-size: 12px; padding: 2px 5px; border-radius: 3px; background: var(--vermilion); color: #fdf5f7; letter-spacing: 0.05em; white-space: nowrap; }
.rec-title { min-width: 0; flex: 1; }
.rec-district { display: flex; align-items: center; gap: 3px; font-size: 12px; color: var(--jade); margin-bottom: 3px; }
.rec-title h2 { margin: 0 0 4px; font-family: var(--font-serif); font-size: 19px; font-weight: 800; line-height: 1.35; }
.rec-title h2 a:hover { color: var(--jade); }
.rec-title p { margin: 0; font-size: 12px; color: var(--ink-3); }
.rec-action { display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.mini-fav { width: 31px; height: 31px; display: inline-flex; align-items: center; justify-content: center; border: 1px solid var(--line); border-radius: 50%; background: rgba(253, 246, 247,.8); color: var(--ink-4); cursor: pointer; transition: all .2s; }
.mini-fav:hover { color: var(--gold); border-color: var(--gold-light); }
.mini-fav.active { color: var(--vermilion); border-color: #eccad0; background: var(--vermilion-soft); }
.mini-fav:disabled { opacity: .6; }
.match-score { display: flex; align-items: center; }
.match-score > div { display: flex; flex-direction: column; align-items: flex-end; padding-right: 11px; border-right: 1px solid var(--line); }
.match-score strong { font-family: Georgia, 'Times New Roman', serif; font-size: 27px; font-weight: 700; line-height: 1; color: var(--jade); letter-spacing: -0.02em; }
.match-score small { font-size: 12px; color: var(--ink-3); margin-top: 3px; }
.rec-metrics { display: grid; grid-template-columns: 1.14fr 1fr 0.95fr; gap: 0; background: linear-gradient(100deg, rgba(178, 63, 99,.045), rgba(250, 236, 239,.6)); border: 1px solid rgba(236, 206, 211,.73); border-radius: 12px; padding: 12px 0; margin-bottom: 16px; }
.rec-metric { padding: 0 13px; border-right: 1px solid rgba(216, 203, 201,.62); min-width: 0; }
.rec-metric:last-child { border-right: 0; }
.rm-label { display: flex; align-items: center; gap: 5px; font-size: 12px; color: var(--ink-3); margin-bottom: 5px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.rm-icon { width: 18px; height: 18px; display: inline-flex; align-items: center; justify-content: center; border-radius: 5px; flex-shrink: 0; font-size: 12px; }
.rm-icon.green { background: rgba(178, 63, 99,.12); color: var(--jade); }
.rm-icon.gold { background: rgba(173, 128, 121,.14); color: #9d645b; }
.rm-icon.red { background: rgba(188, 94, 111,.11); color: var(--vermilion); }
.rm-value { display: flex; align-items: baseline; gap: 5px; margin-bottom: 3px; }
.rm-value strong { font-family: Georgia, 'Times New Roman', serif; font-size: 25px; line-height: 1.1; color: var(--ink); font-weight: 700; letter-spacing: -0.01em; }
.forecast-metric .rm-value strong { color: var(--jade); }
.rm-value em { font-style: normal; font-size: 12px; color: var(--ink-2); }
.rm-note { font-size: 12px; color: var(--ink-3); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.rm-note b { color: var(--ink-2); font-weight: 600; }
.rec-body { display: grid; grid-template-columns: minmax(0, 1.15fr) minmax(0, 0.85fr); gap: 20px; padding-bottom: 13px; }
.reasons { min-width: 0; }
.reasons h3 { display: flex; align-items: center; gap: 6px; margin: 0 0 8px; color: var(--ink); font-family: var(--font-serif); font-size: 13px; font-weight: 700; }
.reason-mark { display: inline-flex; align-items: center; justify-content: center; width: 17px; height: 17px; border-radius: 4px; background: var(--vermilion); color: #fdf5f7; font-size: 12px; font-weight: 400; }
.reasons ul { list-style: none; padding: 0; margin: 0 0 10px; }
.reasons li { display: flex; align-items: flex-start; gap: 6px; color: var(--ink-2); font-size: 12px; line-height: 1.72; padding: 1px 0; }
.reason-check { width: 14px; height: 14px; display: inline-flex; align-items: center; justify-content: center; flex-shrink: 0; margin-top: 4px; border-radius: 50%; background: rgba(178, 63, 99,.11); color: var(--jade); font-size: 12px; }
.lot-traits { display: flex; flex-wrap: wrap; gap: 5px; }
.lot-traits .tag { font-size: 12px; padding: 2px 7px; gap: 2px; }
.scores { border-left: 1px solid var(--line-soft); padding-left: 19px; min-width: 0; }
.scores-title { display: flex; align-items: center; justify-content: space-between; margin-bottom: 9px; }
.scores-title span { font-family: var(--font-serif); font-size: 12.5px; font-weight: 700; color: var(--ink); }
.scores-title small { font-size: 12px; color: var(--ink-4); }
.score-row { display: grid; grid-template-columns: 91px minmax(36px, 1fr) 33px; gap: 7px; align-items: center; margin: 8px 0; }
.score-label { display: flex; align-items: baseline; gap: 4px; white-space: nowrap; }
.score-label span { font-size: 12px; color: var(--ink-2); }
.score-label small { font-size: 12px; color: var(--ink-4); }
.score-track { height: 4px; background: #f0d6db; border-radius: 4px; overflow: hidden; }
.score-track i { display: block; height: 100%; border-radius: 4px; transition: width .6s; }
.score-track i.jade { background: linear-gradient(90deg, #d291a6, var(--jade)); }
.score-track i.gold { background: linear-gradient(90deg, #ca9e97, var(--gold)); }
.score-track i.red { background: linear-gradient(90deg, #cc808e, var(--vermilion)); }
.score-row > strong { text-align: right; color: var(--ink); font-family: Georgia, serif; font-size: 12px; font-weight: 600; }
.score-explain { margin: 9px 0 0; color: var(--ink-4); font-size: 12px; line-height: 1.65; }
.rec-foot { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding-top: 12px; border-top: 1px solid var(--line-soft); }
.rec-hours { display: flex; align-items: center; gap: 4px; color: var(--ink-3); font-size: 12px; white-space: nowrap; }
.rec-buttons { display: flex; align-items: center; gap: 6px; }
.rec-buttons .btn { padding: 7px 10px; font-size: 12px; white-space: nowrap; }
.result-disclaimer { margin: 16px 2px 0; color: var(--ink-4); font-size: 12px; line-height: 1.7; }
.empty-result { min-height: 310px; }
.relax-actions { display: flex; flex-wrap: wrap; justify-content: center; gap: 8px; margin-top: 17px; }
.relax-actions .btn { font-size: 12px; padding: 9px 15px; }
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes fadeIn { from { opacity: 0; transform: translateY(-4px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 1080px) {
  .finder-body { grid-template-columns: 326px minmax(0, 1fr); gap: 19px; }
  .rec-body { grid-template-columns: 1fr; gap: 12px; }
  .scores { border-left: 0; border-top: 1px dashed var(--line); padding-left: 0; padding-top: 11px; }
  .score-row { grid-template-columns: 98px minmax(50px, 1fr) 36px; }
  .result-banner { flex-wrap: wrap; }
  .banner-summary { flex-basis: 100%; border-left: 0; border-top: 1px dashed var(--line); padding-left: 0; padding-top: 10px; max-width: none; display: flex; align-items: baseline; flex-wrap: wrap; gap: 4px 10px; }
  .banner-summary > small { margin-bottom: 0; }
  .banner-summary > strong { font-size: 20px; }
  .banner-summary p { margin: 0; flex-basis: 100%; -webkit-line-clamp: 1; }
}
@media (max-width: 840px) {
  .finder-body { grid-template-columns: 1fr; padding-top: 25px; gap: 25px; }
  .finder-form { position: static; }
  .pref-grid { display: grid; grid-template-columns: 1fr 1fr; }
  .rec-metrics { grid-template-columns: 1fr 1fr 1fr; }
  .finder-page { padding-bottom: 55px; }
}
@media (max-width: 570px) {
  .finder-body { padding-top: 19px; gap: 19px; }
  .finder-form { padding: 19px 16px 18px; }
  .pref-grid { display: flex; }
  .result-banner { padding: 19px 17px; gap: 11px; align-items: flex-start; }
  .banner-seal { width: 35px; height: 35px; font-size: 20px; border-radius: 7px; }
  .banner-main h1 { font-size: 19px; }
  .banner-chips > span { font-size: 12px; white-space: normal; }
  .result-toolbar { flex-direction: column; align-items: flex-start; gap: 5px; }
  .rec-card { padding: 18px 15px 13px; }
  .rec-head { gap: 7px; flex-wrap: wrap; }
  .rec-action { margin-left: auto; }
  .rec-title { flex-basis: calc(100% - 44px); }
  .rec-metrics { grid-template-columns: 1fr; padding: 2px 0; }
  .rec-metric { padding: 11px 12px; border-right: 0; border-bottom: 1px solid rgba(216, 203, 201,.54); }
  .rec-metric:last-child { border-bottom: 0; }
  .rm-note { white-space: normal; line-height: 1.5; }
  .rec-foot { flex-direction: column; align-items: flex-start; gap: 10px; }
  .rec-buttons { width: 100%; }
  .rec-buttons .btn { flex: 1; justify-content: center; padding: 8px 4px; }
  .result-count { flex-direction: column; gap: 3px; }
}

/* 双保险方案：首选 + 备选 + 同车场错峰建议 */
.assurance-panel {
  margin: 14px 0 18px;
  padding: 20px 22px;
  border: 1px solid #e2bfcc;
  border-left: 4px solid var(--jade);
  border-radius: 14px;
  background: linear-gradient(135deg, #fff7f9 0%, #f9e8ee 100%);
}
.assurance-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 18px; }
.assurance-label {
  display: inline-flex;
  align-items: center;
  margin-bottom: 5px;
  padding: 2px 8px;
  border-radius: 5px;
  background: var(--jade);
  color: #fff;
  font-size: 12.5px;
  font-weight: 600;
  letter-spacing: 0.04em;
}
.assurance-head h2 { margin: 0; font-size: 21px; font-weight: 700; letter-spacing: 0; line-height: 1.4; }
.assurance-level {
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 170px;
  padding: 9px 13px;
  border: 1px solid #ddb6c4;
  border-radius: 10px;
  background: rgba(255, 250, 251, 0.78);
  text-align: right;
}
.assurance-level strong { color: var(--jade-deep); font-size: 17px; font-weight: 700; }
.assurance-level span { color: var(--ink-3); font-size: 12.5px; }
.assurance-level.single strong { color: #a26b32; }
.assurance-summary { max-width: none; margin: 8px 0 14px; color: var(--ink-2); font-size: 14px; line-height: 1.75; }
.assurance-route { display: grid; grid-template-columns: minmax(0, 1fr) 126px minmax(0, 1fr); align-items: center; gap: 10px; }
.route-stop {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 12px 13px;
  border: 1px solid #ddc7ce;
  border-radius: 10px;
  background: var(--surface);
  transition: border-color 0.18s, box-shadow 0.18s;
}
.route-stop:hover { border-color: var(--jade); box-shadow: var(--shadow-sm); }
.route-stop > span:first-child { flex-shrink: 0; padding: 2px 7px; border-radius: 5px; background: var(--jade-soft); color: var(--jade-deep); font-size: 12.5px; font-weight: 700; }
.route-stop > div { min-width: 0; }
.route-stop strong { display: block; font-size: 15px; font-weight: 700; line-height: 1.4; }
.route-stop p { margin: 2px 0 0; color: var(--ink-3); font-size: 12.5px; line-height: 1.55; }
.route-stop em { flex-shrink: 0; margin-left: auto; color: var(--jade-deep); font-size: 15px; font-style: normal; font-weight: 700; }
.backup-stop { background: #fffdfd; }
.backup-stop > span:first-child { background: #f1ecec; color: var(--ink-2); }
.route-link { display: flex; flex-direction: column; align-items: center; gap: 2px; color: var(--jade-deep); font-size: 12.5px; text-align: center; line-height: 1.4; }
.route-link .el-icon { font-size: 21px; }
.route-empty { grid-column: 3; padding: 12px; border: 1px dashed var(--line); border-radius: 10px; color: var(--ink-3); font-size: 13px; }
.assurance-alternatives { margin-top: 15px; padding-top: 12px; border-top: 1px dashed #dfc1cc; }
.assurance-alternatives > strong { font-size: 14px; font-weight: 700; }
.alt-list { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 8px; }
.alt-item { display: flex; align-items: baseline; gap: 8px; padding: 7px 11px; border: 1px solid #e4ccd4; border-radius: 8px; background: rgba(255, 250, 251, 0.72); }
.alt-item span { color: var(--ink-2); font-size: 13px; }
.alt-item b { color: var(--ink); font-size: 13px; font-weight: 700; }
.alt-item em { color: var(--jade-deep); font-size: 12.5px; font-style: normal; }
.assurance-actions { margin: 12px 0 0; padding-left: 19px; color: var(--ink-3); font-size: 13.5px; line-height: 1.8; }
.assurance-actions li::marker { color: var(--jade); }
@media (max-width: 920px) {
  .assurance-head { flex-direction: column; gap: 9px; }
  .assurance-level { min-width: 0; text-align: left; }
  .assurance-route { grid-template-columns: 1fr; }
  .route-link { flex-direction: row; justify-content: center; gap: 6px; padding: 3px 0; }
  .route-empty { grid-column: auto; }
}
</style>
