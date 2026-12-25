<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft, ArrowRight, Calendar, Clock, Location, Search, Timer } from '@element-plus/icons-vue'
import { getCalendar, getNextHoliday } from '@/api'
import { addDays, longDate, parseDate, shortDate, todayStr } from '@/utils/format'
import PageIntro from '@/components/PageIntro.vue'

const router = useRouter()
const today = todayStr()
const initial = parseDate(today)
const viewYear = ref(initial.getFullYear())
const viewMonth = ref(initial.getMonth() + 1)
const calendar = ref(null)
const loading = ref(true)
const loadError = ref('')
const selectedDate = ref(today)
const nextInfo = ref(null)
const upcomingMonths = ref([])
const sidebarLoading = ref(true)
let requestSeq = 0

const weekLabels = ['一', '二', '三', '四', '五', '六', '日']
const legends = [
  { key: 'HOLIDAY', label: '法定节假日', cls: 'red' },
  { key: 'WEEKEND', label: '周末休息日', cls: 'green' },
  { key: 'ADJUSTED_WORKDAY', label: '调休上班日', cls: 'gold' },
  { key: 'WORKDAY', label: '常规工作日', cls: 'ink' },
]
const dayTypeMeta = {
  HOLIDAY: { label: '法定节假日', mark: '休', cls: 'holiday', icon: '节' },
  WEEKEND: { label: '周末休息日', mark: '休', cls: 'weekend', icon: '憩' },
  ADJUSTED_WORKDAY: { label: '调休上班日', mark: '班', cls: 'adjusted', icon: '勤' },
  WORKDAY: { label: '常规工作日', mark: '', cls: 'workday', icon: '常' },
}

const leadingBlanks = computed(() => {
  if (!calendar.value) return 0
  const first = parseDate(`${calendar.value.year}-${String(calendar.value.month).padStart(2, '0')}-01`)
  return (first.getDay() + 6) % 7
})
const weekdayHeaders = computed(() => calendar.value ? calendar.value.days.slice(0, 7).map((d) => d.weekdayLabel.replace('周', '')) : weekLabels)
const selectedDay = computed(() => calendar.value?.days.find((d) => d.date === selectedDate.value) || null)
const selectedMeta = computed(() => selectedDay.value ? (dayTypeMeta[selectedDay.value.dayType] || dayTypeMeta.WORKDAY) : null)
const isCurrentMonth = computed(() => calendar.value?.year === initial.getFullYear() && calendar.value?.month === initial.getMonth() + 1)
const monthHolidayDays = computed(() => calendar.value?.days.filter((d) => d.dayType === 'HOLIDAY') || [])
const monthHolidayNames = computed(() => [...new Set(monthHolidayDays.value.map((d) => d.holidayName).filter(Boolean))])
const selectedAdvice = computed(() => {
  if (!selectedDay.value) return ''
  if (selectedDay.value.holiday) return `${selectedDay.value.holidayName || '假期'}期间景区与商圈车流集中，建议提前确定停车备选，并预留更多步行与排队时间。`
  if (selectedDay.value.dayType === 'WEEKEND') return '周末古城园林、山塘街与商圈周边上午十点后逐渐繁忙，可优先查看余位充裕或步行稍远一点的车场。'
  if (selectedDay.value.dayType === 'ADJUSTED_WORKDAY') return '这一天是调休上班日，通勤车流与假日出行可能叠加，请以实际路况与车场公示为准。'
  return '普通工作日整体车位相对宽裕，全国法定节假日不在此日；若计划出游，仍建议出发前查看实时余位。'
})
const holidayRanges = computed(() => {
  const days = upcomingMonths.value.flatMap((m) => m.days || []).sort((a, b) => a.date.localeCompare(b.date))
  const groups = []
  for (const day of days) {
    if (!day.holiday || !day.holidayName) continue
    const last = groups[groups.length - 1]
    if (last && last.holidayName === day.holidayName && last.endDate === addDays(day.date, -1)) {
      last.endDate = day.date
      last.dayCount += 1
    } else {
      groups.push({ holidayName: day.holidayName, startDate: day.date, endDate: day.date, dayCount: 1, description: day.description })
    }
  }
  const firstOfMonth = `${viewYear.value}-${String(viewMonth.value).padStart(2, '0')}-01`
  return groups.filter((g) => g.endDate >= firstOfMonth).slice(0, 5)
})
const nextRestLabel = computed(() => {
  if (!nextInfo.value) return ''
  if (nextInfo.value.holiday) return nextInfo.value.holidayName
  return '周末小憩'
})

function setMonth(year, month) {
  const d = new Date(year, month - 1, 1)
  viewYear.value = d.getFullYear()
  viewMonth.value = d.getMonth() + 1
}
function stepMonth(step) {
  setMonth(viewYear.value, viewMonth.value + step)
}
async function loadMonth() {
  const seq = ++requestSeq
  loading.value = true
  loadError.value = ''
  try {
    const data = await getCalendar(viewYear.value, viewMonth.value)
    if (seq !== requestSeq) return
    calendar.value = data
    if (!data.days.some((d) => d.date === selectedDate.value)) {
      selectedDate.value = data.days.find((d) => d.date === today)?.date || data.days[0]?.date || ''
    }
  } catch (error) {
    if (seq !== requestSeq) return
    loadError.value = error.message || '日历加载失败，请稍后重试'
  } finally { if (seq === requestSeq) loading.value = false }
}
function goToday() {
  setMonth(initial.getFullYear(), initial.getMonth() + 1)
  selectedDate.value = today
  loadMonth()
}
function openRange(range) {
  const d = parseDate(range.startDate)
  selectedDate.value = range.startDate
  setMonth(d.getFullYear(), d.getMonth() + 1)
  loadMonth()
}
function planDay(day = selectedDay.value) {
  if (!day) return
  router.push({ name: 'finder', query: { date: day.date } })
}
function cellClass(day) {
  return [
    `cell-${day.dayType.toLowerCase()}`,
    { selected: day.date === selectedDate.value, today: day.date === today, 'in-month-holiday': day.holiday },
  ]
}

onMounted(async () => {
  loadMonth()
  getNextHoliday().then((data) => { nextInfo.value = data || null }).catch(() => {})
  sidebarLoading.value = true
  try {
    const jobs = []
    for (let i = 0; i < 16; i += 1) {
      const d = new Date(viewYear.value, viewMonth.value - 1 + i, 1)
      jobs.push(getCalendar(d.getFullYear(), d.getMonth() + 1).catch(() => null))
    }
    upcomingMonths.value = (await Promise.all(jobs)).filter(Boolean)
  } finally { sidebarLoading.value = false }
})
</script>

<template>
  <div class="calendar-page">
    <PageIntro title="苏州节假日日历" description="查询法定节假日、调休上班日与周末安排，点选日期查看类型；余位预测和出行推荐会按日期类型调整。">
      <template #extra><button v-if="nextInfo" type="button" class="intro-next" @click="openRange({ startDate: nextInfo.date })"><span class="intro-next-ico"><Calendar /></span><span><small>下一个法定节假日</small><strong>{{ nextRestLabel }} <em>还有 {{ nextInfo.daysUntil }} 天</em></strong></span></button></template>
    </PageIntro>

    <section class="container calendar-body">
      <div class="calendar-main">
        <div class="calendar-card paper-card">
          <div class="cal-toolbar">
            <div class="cal-title">
              <span class="cal-seal">历</span>
            <div><h2>{{ calendar?.monthLabel || `${viewYear}年${viewMonth}月` }}</h2><small v-if="monthHolidayNames.length">本月节日 · {{ monthHolidayNames.join('、') }}</small></div>
            </div>
            <div class="cal-nav">
              <button v-if="!isCurrentMonth" type="button" class="today-btn" @click="goToday">回到本月</button>
              <button type="button" class="nav-arrow" aria-label="上一个月" @click="stepMonth(-1)"><el-icon><ArrowLeft /></el-icon></button>
              <button type="button" class="nav-arrow" aria-label="下一个月" @click="stepMonth(1)"><el-icon><ArrowRight /></el-icon></button>
            </div>
          </div>

          <div v-if="loadError" class="cal-error"><p>{{ loadError }}</p><button type="button" class="btn btn-primary btn-sm" @click="loadMonth">重新加载</button></div>
          <div v-else class="cal-grid-wrap" :class="{ loading }">
            <div class="cal-week-row">
              <span v-for="(w, idx) in weekdayHeaders" :key="w" :class="{ weekend: idx >= 5 }">{{ w }}</span>
            </div>
            <div class="cal-grid">
              <span v-for="n in leadingBlanks" :key="`blank-${n}`" class="cal-blank"></span>
              <button v-for="day in calendar?.days || []" :key="day.date" type="button" class="cal-cell" :class="cellClass(day)" :aria-pressed="day.date === selectedDate" :aria-label="`${day.date} ${day.weekdayLabel} ${day.dayTypeLabel}${day.holidayName ? ' ' + day.holidayName : ''}`" @click="selectedDate = day.date">
                <span class="cell-top"><small v-if="day.date === today" class="today-label">今</small><em v-if="dayTypeMeta[day.dayType]?.mark" class="rest-mark" :class="dayTypeMeta[day.dayType].mark === '班' ? 'mark-work' : day.holiday ? 'mark-holiday' : 'mark-weekend'">{{ dayTypeMeta[day.dayType].mark }}</em></span>
                <strong class="cell-day">{{ day.dayOfMonth }}</strong>
                <span class="cell-sub">{{ day.holiday ? day.holidayName : day.dayType === 'ADJUSTED_WORKDAY' ? '调休上班' : day.dayType === 'WEEKEND' ? '周末' : ' ' }}</span>
                <i v-if="day.date === selectedDate" class="selected-dot"></i>
              </button>
              <div v-if="loading && !calendar" class="cal-skeleton"><el-skeleton :rows="8" animated /></div>
            </div>
          </div>

          <div class="cal-legend">
            <span v-for="l in legends" :key="l.key" class="legend-item"><i :class="l.cls"></i>{{ l.label }}</span>
            <small>日历依据平台已登记的法定节假日与调休安排生成</small>
          </div>
        </div>

        <div class="calendar-note">
          <span class="note-seal">笺</span>
            <p><strong>出行提示：</strong>节假日与周末的余位波动更明显。确定目的地和到达时间后，可使用「智慧找位」比较推荐，或让「出行助手」按偏好筛选。</p>
        </div>
      </div>

      <aside class="calendar-side">
        <div class="detail-card paper-card" :class="selectedMeta ? `detail-${selectedMeta.cls}` : ''">
          <template v-if="selectedDay">
            <div class="detail-head"><span class="eyebrow">SELECTED DAY · 选中日期</span><span class="detail-type"><i></i>{{ selectedDay.dayTypeLabel }}</span></div>
            <div class="detail-date">
              <div class="detail-big"><strong>{{ selectedDay.dayOfMonth }}</strong><span>{{ selectedDay.holidayName || selectedMeta?.label }}</span><small>{{ selectedDay.date }} · {{ selectedDay.weekdayLabel }}</small></div>
              <div class="detail-glyph">{{ selectedDay.holiday ? '假' : selectedMeta?.icon }}</div>
            </div>
            <div class="detail-divider"></div>
            <p class="detail-desc">{{ selectedDay.description || selectedDay.dayTypeLabel }}</p>
            <div class="detail-advice"><span class="advice-label">出行小笺</span><p>{{ selectedAdvice }}</p></div>
            <button type="button" class="btn btn-primary btn-block" @click="planDay()"><el-icon><Search /></el-icon>按这一天找车位</button>
          </template>
          <div v-else class="detail-empty">选择日历中的某一天，查看假期属性与出行建议</div>
        </div>

        <div class="upcoming-card paper-card">
          <div class="side-title"><span class="eyebrow">HOLIDAYS AHEAD · 假期展望</span><h3>接下来的法定节假日</h3></div>
          <div v-if="sidebarLoading" class="upcoming-loading"><el-skeleton :rows="4" animated /></div>
          <div v-else-if="holidayRanges.length" class="upcoming-list">
            <button v-for="(range, index) in holidayRanges" :key="range.holidayName + range.startDate" type="button" class="upcoming-row" @click="openRange(range)">
              <span class="up-index">{{ String(index + 1).padStart(2, '0') }}</span>
              <span class="up-main"><strong>{{ range.holidayName }}</strong><small>{{ shortDate(range.startDate) }}<template v-if="range.endDate !== range.startDate"> – {{ shortDate(range.endDate) }}</template></small></span>
              <span class="up-days"><strong>{{ range.dayCount }}</strong><small>天</small></span>
              <el-icon><ArrowRight /></el-icon>
            </button>
          </div>
          <div v-else class="upcoming-empty"><span>未</span><p>未来暂无法定节假日登记，常规周末仍可在日历中查看。</p></div>
          <p class="upcoming-foot">仅展示平台已登记的法定节假日；具体放假安排请以国务院办公厅公告为准。</p>
        </div>
      </aside>
    </section>
  </div>
</template>

<style scoped>
.calendar-page { padding-bottom: 86px; background: linear-gradient(180deg, #fbeff1 0, #f7e4e7 310px, #f9ecee 620px); }
.intro-next { display: flex; align-items: center; gap: 10px; border: 1px solid rgba(255, 255, 255,.25); background: rgba(255, 255, 255,.085); color: #fdf5f7; border-radius: 13px; padding: 10px 15px 10px 10px; cursor: pointer; backdrop-filter: blur(5px); transition: all .2s; text-align: left; }
.intro-next:hover { background: rgba(255, 255, 255,.16); }
.intro-next-ico { width: 34px; height: 34px; border-radius: 9px; background: rgba(246, 201, 209,.15); color: #f6c9d1; display: inline-flex; align-items: center; justify-content: center; font-size: 17px; }
.intro-next > span:last-child { display: flex; flex-direction: column; gap: 2px; }
.intro-next small { color: rgba(253, 245, 247,.62); font-size: 12px; letter-spacing: .03em; }
.intro-next strong { font-family: var(--font-serif); font-size: 14px; font-weight: 700; letter-spacing: .03em; white-space: nowrap; }
.intro-next em { font-style: normal; color: #f6c9d1; font-size: 12px; margin-left: 5px; font-family: var(--font-sans); font-weight: 400; }
.calendar-body { display: grid; grid-template-columns: minmax(0, 1.55fr) minmax(300px, .72fr); gap: 23px; align-items: start; padding-top: 34px; }
.calendar-main { min-width: 0; }
.calendar-card { border-radius: 22px; padding: 24px 26px 16px; overflow: hidden; position: relative; }
.calendar-card::before { content: ""; position: absolute; width: 240px; height: 240px; right: -110px; top: -130px; border-radius: 50%; border: 28px solid rgba(173, 128, 121,.05); pointer-events: none; }
.cal-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 15px; position: relative; z-index: 1; margin-bottom: 20px; }
.cal-title { display: flex; align-items: center; gap: 11px; }
.cal-seal { width: 39px; height: 39px; background: var(--vermilion); color: #fdf5f7; display: inline-flex; align-items: center; justify-content: center; border-radius: 9px; font-family: var(--font-serif); font-size: 22px; font-weight: 800; box-shadow: 0 8px 14px -9px rgba(168, 56, 77,.7); transform: rotate(-3deg); }
.cal-title h2 { margin: 0 0 2px; font-family: var(--font-serif); font-size: 26px; line-height: 1.3; font-weight: 800; color: var(--ink); letter-spacing: .02em; }
.cal-title small { font-size: 12px; color: var(--ink-3); letter-spacing: .02em; }
.cal-nav { display: flex; align-items: center; gap: 6px; }
.today-btn { border: 1px solid var(--line); background: rgba(253, 245, 247,.65); color: var(--ink-2); padding: 6px 11px; font-size: 12px; border-radius: 7px; cursor: pointer; margin-right: 3px; transition: all .2s; }
.today-btn:hover { border-color: var(--jade); color: var(--jade); }
.nav-arrow { width: 31px; height: 31px; display: inline-flex; align-items: center; justify-content: center; border-radius: 8px; border: 1px solid var(--line); background: rgba(253, 245, 247,.74); color: var(--ink-2); cursor: pointer; transition: all .2s; font-size: 13px; }
.nav-arrow:hover { background: var(--jade); border-color: var(--jade); color: #fdf5f7; }
.cal-grid-wrap { position: relative; transition: opacity .2s; }
.cal-grid-wrap.loading { opacity: .55; }
.cal-week-row { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); border-top: 1px solid var(--line-soft); border-bottom: 1px solid var(--line-soft); margin-bottom: 5px; }
.cal-week-row span { padding: 11px 0 10px; text-align: center; color: var(--ink-3); font-family: var(--font-serif); font-size: 12px; font-weight: 700; letter-spacing: .08em; }
.cal-week-row span.weekend { color: var(--vermilion); }
.cal-grid { position: relative; display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 4px; }
.cal-blank { min-height: 86px; }
.cal-cell { min-height: 86px; position: relative; display: flex; flex-direction: column; align-items: center; padding: 8px 3px 5px; border: 1px solid transparent; border-radius: 11px; background: transparent; cursor: pointer; transition: all .19s; color: var(--ink); font-family: inherit; overflow: hidden; }
.cal-cell:hover { background: rgba(243, 220, 224,.62); }
.cal-cell .cell-top { position: absolute; top: 6px; left: 7px; right: 6px; display: flex; align-items: center; justify-content: space-between; min-height: 15px; pointer-events: none; }
.today-label { font-size: 12px; color: var(--jade); font-weight: 600; border: 1px solid rgba(178, 63, 99,.32); border-radius: 4px; padding: 0 3px; line-height: 1.35; }
.rest-mark { font-style: normal; font-size: 12px; line-height: 1.3; width: 15px; height: 15px; display: inline-flex; align-items: center; justify-content: center; border-radius: 4px; font-weight: 600; }
.mark-weekend { color: #c25c7c; background: rgba(178, 63, 99,.09); }
.mark-holiday { color: #fdf5f7; background: var(--vermilion); border-radius: 50% 50% 50% 3px; }
.mark-work { color: #915950; background: rgba(173, 128, 121,.2); }
.cell-day { font-family: Georgia, 'Times New Roman', serif; font-size: 27px; font-weight: 700; line-height: 1.25; margin-top: 4px; letter-spacing: -.02em; }
.cell-sub { margin-top: 4px; font-size: 12px; max-width: 100%; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: var(--ink-3); min-height: 14px; line-height: 1.35; }
.cell-weekend .cell-day { color: #c1597a; }
.cell-weekend .cell-sub { color: #cc859b; }
.cell-holiday { background: rgba(188, 94, 111,.062); }
.cell-holiday .cell-day { color: var(--vermilion); }
.cell-holiday .cell-sub { color: #ad4759; font-weight: 600; }
.cell-adjusted_workday .cell-day { color: #875c56; }
.cell-adjusted_workday .cell-sub { color: #9e726b; }
.cell-workday .cell-day { color: #91485f; }
.cal-cell.selected { background: #fdf5f7; border-color: var(--jade); box-shadow: 0 7px 16px -11px rgba(178, 63, 99,.55); transform: translateY(-1px); }
.cal-cell.cell-holiday.selected { border-color: var(--vermilion); box-shadow: 0 7px 16px -11px rgba(188, 94, 111,.55); background: #fdf5f7; }
.selected-dot { position: absolute; bottom: 4px; width: 4px; height: 4px; border-radius: 50%; background: var(--jade); }
.cell-holiday .selected-dot { background: var(--vermilion); }
.cal-skeleton { grid-column: 1 / -1; padding: 30px; }
.cal-legend { display: flex; flex-wrap: wrap; align-items: center; gap: 7px 17px; margin-top: 13px; padding-top: 13px; border-top: 1px dashed var(--line); }
.legend-item { display: inline-flex; align-items: center; gap: 5px; color: var(--ink-3); font-size: 12px; white-space: nowrap; }
.legend-item i { display: inline-block; width: 16px; height: 11px; border-radius: 3px; }
.legend-item i.red { background: rgba(188, 94, 111,.2); border: 1px solid rgba(188, 94, 111,.4); }
.legend-item i.green { background: rgba(178, 63, 99,.14); border: 1px solid rgba(178, 63, 99,.3); }
.legend-item i.gold { background: rgba(173, 128, 121,.22); border: 1px solid rgba(173, 128, 121,.42); }
.legend-item i.ink { background: transparent; border: 1px solid rgba(131, 64, 85,.25); }
.cal-legend small { margin-left: auto; color: var(--ink-4); font-size: 12px; }
.cal-error { padding: 50px 20px; text-align: center; color: var(--ink-3); }
.cal-error p { margin-bottom: 14px; }
.calendar-note { display: flex; align-items: flex-start; gap: 11px; padding: 17px 22px 0; }
.note-seal { width: 24px; height: 24px; flex-shrink: 0; background: rgba(173, 128, 121,.17); border: 1px solid rgba(173, 128, 121,.38); color: #905b53; display: inline-flex; align-items: center; justify-content: center; border-radius: 6px; font-family: var(--font-serif); font-size: 12px; }
.calendar-note p { margin: 0; color: var(--ink-3); font-size: 12px; line-height: 1.8; }
.calendar-note strong { color: var(--ink-2); font-family: var(--font-serif); margin-right: 5px; }
.calendar-side { display: flex; flex-direction: column; gap: 16px; min-width: 0; }
.detail-card { border-radius: 20px; padding: 21px 21px 20px; overflow: hidden; position: relative; background: linear-gradient(135deg, #fdf5f7, #fae8eb); border-color: rgba(212, 193, 190,.68); }
.detail-card::after { content: ""; width: 100px; height: 100px; position: absolute; right: -40px; top: -42px; border-radius: 50%; border: 16px solid rgba(173, 128, 121,.06); pointer-events: none; }
.detail-head { display: flex; align-items: center; justify-content: space-between; gap: 9px; margin-bottom: 15px; position: relative; z-index: 1; }
.detail-head .eyebrow { font-size: 12px; }
.detail-type { display: inline-flex; align-items: center; gap: 4px; padding: 3px 7px; border-radius: 10px; background: rgba(178, 63, 99,.08); color: var(--jade); font-size: 12px; white-space: nowrap; }
.detail-type i { width: 4px; height: 4px; border-radius: 50%; background: currentColor; }
.detail-weekend .detail-type { color: #c05577; }
.detail-holiday .detail-type { background: var(--vermilion-soft); color: var(--vermilion); }
.detail-adjusted .detail-type { background: rgba(173, 128, 121,.14); color: #935c53; }
.detail-date { display: flex; align-items: center; justify-content: space-between; position: relative; z-index: 1; }
.detail-big { display: grid; grid-template-columns: auto 1fr; align-items: baseline; column-gap: 10px; row-gap: 3px; }
.detail-big strong { grid-row: 1 / 3; font-family: Georgia, 'Times New Roman', serif; font-size: 71px; line-height: .95; color: var(--jade); font-weight: 700; letter-spacing: -.055em; }
.detail-holiday .detail-big strong { color: var(--vermilion); }
.detail-adjusted .detail-big strong { color: #9a625a; }
.detail-big span { font-family: var(--font-serif); font-size: 17px; font-weight: 800; color: var(--ink); align-self: end; white-space: nowrap; max-width: 125px; overflow: hidden; text-overflow: ellipsis; }
.detail-big small { color: var(--ink-3); font-size: 12px; white-space: nowrap; }
.detail-glyph { width: 42px; height: 42px; flex-shrink: 0; border: 1px solid rgba(178, 63, 99,.23); border-radius: 50%; color: rgba(178, 63, 99,.36); display: flex; align-items: center; justify-content: center; font-family: var(--font-serif); font-size: 18px; font-weight: 700; transform: rotate(-8deg); margin-right: 2px; }
.detail-holiday .detail-glyph { border-color: rgba(188, 94, 111,.34); color: rgba(188, 94, 111,.52); }
.detail-divider { height: 1px; border-top: 1px dashed rgba(198, 179, 176,.85); margin: 17px 0 13px; }
.detail-desc { position: relative; z-index: 1; margin: 0 0 13px; color: var(--ink-2); font-family: var(--font-serif); font-size: 14px; font-weight: 700; line-height: 1.55; }
.detail-advice { padding: 11px 12px 11px; border-radius: 10px; background: rgba(253, 245, 247,.68); border: 1px solid rgba(225, 212, 210,.7); margin-bottom: 16px; }
.advice-label { display: inline-block; font-size: 12px; color: var(--gold); font-weight: 600; letter-spacing: .1em; margin-bottom: 4px; }
.detail-advice p { margin: 0; color: var(--ink-2); font-size: 12px; line-height: 1.83; }
.detail-card .btn { font-size: 12.5px; padding: 11px; position: relative; z-index: 1; }
.detail-empty { padding: 38px 10px; text-align: center; color: var(--ink-3); font-size: 12px; }
.upcoming-card { border-radius: 20px; padding: 21px 20px 16px; background: rgba(253, 245, 247,.72); }
.side-title h3 { margin: 5px 0 12px; font-family: var(--font-serif); font-size: 19px; font-weight: 800; color: var(--ink); }
.upcoming-loading { padding: 2px 0; }
.upcoming-row { display: flex; align-items: center; gap: 9px; width: 100%; padding: 11px 3px; background: transparent; border: 0; border-bottom: 1px dashed var(--line); cursor: pointer; text-align: left; color: var(--ink); transition: background .2s; }
.upcoming-row:hover { background: rgba(178, 63, 99,.035); }
.up-index { font-family: Georgia, serif; font-style: italic; font-size: 13px; color: var(--gold); width: 20px; flex-shrink: 0; }
.up-main { flex: 1; display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.up-main strong { font-family: var(--font-serif); font-size: 13px; font-weight: 700; }
.up-main small { font-size: 12px; color: var(--ink-3); white-space: nowrap; }
.up-days { display: flex; align-items: baseline; gap: 2px; margin-right: 3px; }
.up-days strong { font-family: Georgia, serif; font-size: 21px; color: var(--jade); font-weight: 700; line-height: 1; }
.up-days small { font-size: 12px; color: var(--ink-3); }
.upcoming-row > .el-icon { color: var(--ink-4); font-size: 12px; }
.upcoming-foot { margin: 12px 0 0; color: var(--ink-4); font-size: 12px; line-height: 1.7; }
.upcoming-empty { display: flex; align-items: center; gap: 10px; padding: 8px 0 15px; }
.upcoming-empty span { width: 30px; height: 30px; display: flex; align-items: center; justify-content: center; flex-shrink: 0; border: 1px dashed var(--gold); color: var(--gold); border-radius: 50%; font-family: var(--font-serif); font-size: 12px; }
.upcoming-empty p { margin: 0; color: var(--ink-3); font-size: 12px; line-height: 1.75; }
@media (max-width: 980px) {
  .calendar-body { grid-template-columns: minmax(0, 1.45fr) minmax(265px, .72fr); gap: 17px; }
  .calendar-card { padding: 21px 18px 14px; }
  .cal-cell, .cal-blank { min-height: 76px; }
  .detail-card, .upcoming-card { padding-left: 16px; padding-right: 16px; }
  .detail-big strong { font-size: 58px; }
  .detail-big span { font-size: 15px; max-width: 100px; }
  .detail-glyph { width: 32px; height: 32px; font-size: 15px; }
}
@media (max-width: 790px) {
  .calendar-body { grid-template-columns: 1fr; }
  .calendar-side { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; align-items: stretch; }
  .detail-card { height: 100%; }
  .intro-next { display: none; }
}
@media (max-width: 590px) {
  .calendar-page { padding-bottom: 58px; }
  .calendar-body { padding-top: 22px; gap: 15px; }
  .calendar-card { padding: 18px 11px 12px; border-radius: 18px; }
  .cal-title h2 { font-size: 22px; }
  .cal-title small { font-size: 12px; }
  .cal-seal { width: 34px; height: 34px; font-size: 19px; }
  .cal-toolbar { padding: 0 5px; margin-bottom: 15px; }
  .today-btn { padding: 5px 8px; font-size: 12px; margin-right: 0; }
  .nav-arrow { width: 28px; height: 28px; }
  .cal-grid { gap: 1px; }
  .cal-cell, .cal-blank { min-height: 65px; border-radius: 8px; padding-top: 5px; }
  .cell-day { font-size: 23px; margin-top: 7px; }
  .cell-sub { font-size: 12px; margin-top: 2px; }
  .rest-mark { width: 13px; height: 13px; font-size: 12px; }
  .cal-cell .cell-top { top: 5px; left: 4px; right: 4px; }
  .today-label { font-size: 12px; padding: 0 2px; }
  .cal-week-row span { font-size: 12px; padding: 9px 0; }
  .cal-legend { gap: 6px 12px; padding-left: 5px; padding-right: 5px; }
  .legend-item { font-size: 12px; }
  .cal-legend small { flex-basis: 100%; margin-left: 0; line-height: 1.6; }
  .calendar-note { padding-top: 12px; }
  .calendar-side { grid-template-columns: 1fr; }
  .detail-card, .upcoming-card { padding: 20px 19px; }
  .detail-big strong { font-size: 64px; }
  .detail-big span { max-width: 180px; font-size: 17px; }
  .detail-glyph { width: 38px; height: 38px; font-size: 17px; }
}
</style>
