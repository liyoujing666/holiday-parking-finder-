<script setup>
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ArrowRight, Clock, Lightning, Location, Search, Wallet } from '@element-plus/icons-vue'
import { getLots } from '@/api'
import { crowdLabel, priceText } from '@/utils/format'
import PageIntro from '@/components/PageIntro.vue'
import MapChart from '@/components/MapChart.vue'

const lots = ref([])
const loading = ref(true)
const loadError = ref('')
const selectedId = ref(null)
const listRef = ref(null)
const filters = reactive({ keyword: '', district: '全部', facilities: [], crowd: 'all' })

const districtOrder = ['姑苏区', '工业园区', '虎丘区', '吴中区', '相城区', '吴江区', '常熟市', '昆山市', '张家港市', '太仓市']
const crowdFilters = [
  { value: 'all', label: '不限' },
  { value: 'ample', label: '余位充足' },
  { value: 'medium', label: '余位适中' },
  { value: 'tight', label: '余位紧张' },
]

const districts = computed(() => {
  const counts = new Map()
  lots.value.forEach((l) => counts.set(l.district, (counts.get(l.district) || 0) + 1))
  return [{ name: '全部', count: lots.value.length }, ...Array.from(counts, ([name, count]) => ({ name, count })).sort((a, b) => {
    const ai = districtOrder.indexOf(a.name); const bi = districtOrder.indexOf(b.name)
    return (ai === -1 ? 99 : ai) - (bi === -1 ? 99 : bi)
  })]
})
const filteredLots = computed(() => {
  const kw = filters.keyword.trim().toLowerCase()
  return [...lots.value].filter((lot) => {
    if (filters.district !== '全部' && lot.district !== filters.district) return false
    if (filters.facilities.includes('charging') && !lot.hasCharging) return false
    if (filters.facilities.includes('accessible') && !lot.hasAccessible) return false
    if (filters.crowd !== 'all' && crowdLabel(lot.freeSpaces, lot.totalSpaces).key !== filters.crowd) return false
    if (kw && ![lot.name, lot.address, lot.district, lot.operator || ''].some((text) => text.toLowerCase().includes(kw))) return false
    return true
  }).sort((a, b) => {
    if (a.district !== b.district) {
      const ai = districtOrder.indexOf(a.district); const bi = districtOrder.indexOf(b.district)
      return (ai === -1 ? 99 : ai) - (bi === -1 ? 99 : bi)
    }
    return b.freeSpaces - a.freeSpaces
  })
})
const selectedLot = computed(() => filteredLots.value.find((l) => l.id === selectedId.value) || null)
const selectedCrowd = computed(() => selectedLot.value ? crowdLabel(selectedLot.value.freeSpaces, selectedLot.value.totalSpaces) : null)
const selectedPercent = computed(() => selectedLot.value?.totalSpaces ? Math.max(0, Math.min(100, Math.round(selectedLot.value.freeSpaces / selectedLot.value.totalSpaces * 100))) : 0)
const availableCount = computed(() => lots.value.filter((l) => l.status === 'OPEN').length)
const hasFilter = computed(() => filters.keyword.trim() || filters.district !== '全部' || filters.facilities.length || filters.crowd !== 'all')

function chooseOnMap(lot) {
  selectedId.value = lot.id
  nextTick(() => {
    const target = listRef.value?.querySelector(`[data-lot-id="${lot.id}"]`)
    target?.scrollIntoView({ behavior: 'smooth', block: 'nearest' })
  })
}
function chooseFromList(lot) { selectedId.value = lot.id }
function clearFilters() {
  filters.keyword = ''
  filters.district = '全部'
  filters.facilities = []
  filters.crowd = 'all'
}
function pickDistrict(name) { filters.district = filters.district === name ? '全部' : name }
watch(filteredLots, (list) => {
  if (!list.some((l) => l.id === selectedId.value)) selectedId.value = list[0]?.id || null
})
onMounted(async () => {
  try {
    lots.value = await getLots() || []
    const best = [...lots.value].sort((a, b) => (b.freeSpaces / Math.max(1, b.totalSpaces)) - (a.freeSpaces / Math.max(1, a.totalSpaces)))[0]
    selectedId.value = best?.id || null
  } catch (error) { loadError.value = error.message || '地图数据加载失败' } finally { loading.value = false }
})
</script>

<template>
  <div class="map-page">
    <PageIntro tone="paper" title="苏州停车地图" description="查看全市开放车场的分布与当前余位，可按区县、设施和余位状态筛选；点击地图标记查看车场信息。">
      <template #extra><div class="intro-stat"><strong>{{ loading ? '—' : availableCount }}</strong><span>座车场开放中</span></div></template>
    </PageIntro>

    <section class="container map-body">
      <div class="map-filters paper-card">
        <div class="map-search"><el-icon><Search /></el-icon><input v-model="filters.keyword" type="text" placeholder="搜索停车场名称、地址或运营方…" aria-label="搜索停车场" /><button v-if="filters.keyword" type="button" aria-label="清除搜索" @click="filters.keyword = ''">×</button></div>
        <div class="district-tabs" role="group" aria-label="按区县筛选"><button v-for="d in districts" :key="d.name" type="button" :class="{ active: filters.district === d.name }" @click="pickDistrict(d.name)">{{ d.name }}<small>{{ d.count }}</small></button></div>
        <div class="filter-line">
          <div class="filter-group"><span class="fg-label">设施</span><el-checkbox-group v-model="filters.facilities"><el-checkbox value="charging" label="charging"><span class="cb-label"><el-icon><Lightning /></el-icon>含充电桩</span></el-checkbox><el-checkbox value="accessible" label="accessible">含无障碍车位</el-checkbox></el-checkbox-group></div>
          <div class="filter-group crowd-group"><span class="fg-label">余位</span><button v-for="c in crowdFilters" :key="c.value" type="button" class="crowd-chip" :class="[{ active: filters.crowd === c.value }, `c-${c.value}`]" @click="filters.crowd = c.value"><i v-if="c.value !== 'all'"></i>{{ c.label }}</button></div>
          <button v-if="hasFilter" type="button" class="clear-filter" @click="clearFilters">清空筛选</button>
        </div>
      </div>

      <div v-if="loadError" class="state-box paper-card"><h3>地图暂时无法显示</h3><p>{{ loadError }}</p></div>
      <div v-else-if="loading" class="map-loading paper-card"><div class="map-loading-art"><span></span><span></span><span></span></div><p>正在展开姑苏停车地图…</p></div>
      <div v-else class="map-stage paper-card">
        <div class="map-canvas-wrap">
          <template v-if="filteredLots.length">
            <MapChart :lots="filteredLots" :selected-id="selectedId" height="626px" @select-lot="chooseOnMap" />
            <div class="map-hint"><span class="hint-dot"></span>点击圆点查看 · 滚轮缩放 · 拖拽漫游</div>
          </template>
          <div v-else class="map-empty"><div class="empty-mark">寻</div><h3>这片区域暂时没有符合条件的车场</h3><p>试着清空关键词，或放宽设施与余位筛选。</p><button class="btn btn-primary btn-sm" type="button" @click="clearFilters">看看全城车场</button></div>
        </div>

        <aside class="map-side">
          <div class="side-head"><div><span class="eyebrow">DIRECTORY · 车场名录</span><h3>{{ filters.district === '全部' ? '全城' : filters.district }}车场 <small>{{ filteredLots.length }} 座</small></h3></div></div>

          <transition name="panel" mode="out-in">
            <div v-if="selectedLot" :key="selectedLot.id" class="selected-card">
              <div class="selected-top"><div class="selected-loc"><el-icon><Location /></el-icon>{{ selectedLot.district }}<span v-if="selectedLot.operator"> · {{ selectedLot.operator }}</span></div><span class="crowd-badge" :class="selectedCrowd.key"><i></i>{{ selectedCrowd.label }}</span></div>
              <h2>{{ selectedLot.name }}</h2>
              <p class="selected-address">{{ selectedLot.address }}</p>
              <div class="selected-main">
                <div class="selected-free"><strong>{{ selectedLot.freeSpaces }}</strong><span>/ {{ selectedLot.totalSpaces }} 个空位</span></div>
                <div class="selected-track"><i :class="selectedCrowd.key" :style="{ width: `${selectedPercent}%` }"></i></div>
              </div>
              <div class="selected-meta">
                <div><el-icon><Wallet /></el-icon><span><small>参考价格</small><strong>{{ priceText(selectedLot.pricePerHour) }}/时</strong></span></div>
                <div><el-icon><Clock /></el-icon><span><small>开放时段</small><strong>{{ selectedLot.openHours }}</strong></span></div>
              </div>
              <div class="selected-tags"><span v-if="selectedLot.hasCharging" class="tag jade"><el-icon><Lightning /></el-icon>充电桩</span><span v-if="selectedLot.hasAccessible" class="tag">无障碍车位</span><span v-if="selectedLot.hasGuard" class="tag">现场值守</span><span v-if="selectedLot.hasRestroom" class="tag">卫生间</span></div>
              <RouterLink :to="`/lots/${selectedLot.id}`" class="btn btn-primary btn-block selected-link">查看详情与 24h 余位走势<el-icon><ArrowRight /></el-icon></RouterLink>
            </div>
            <div v-else class="selected-placeholder">从地图或名录中选择一座停车场</div>
          </transition>

          <div class="side-list-title"><span>名录列表</span><small>按区县与余位排列</small></div>
          <div ref="listRef" class="lot-directory">
            <button v-for="lot in filteredLots" :key="lot.id" :data-lot-id="lot.id" type="button" class="directory-row" :class="{ active: lot.id === selectedId }" @click="chooseFromList(lot)">
              <span class="dir-dot" :class="crowdLabel(lot.freeSpaces, lot.totalSpaces).key"></span>
              <span class="dir-main"><strong>{{ lot.name }}</strong><small>{{ lot.district }} · {{ priceText(lot.pricePerHour) }}/时</small></span>
              <span class="dir-free"><strong>{{ lot.freeSpaces }}</strong><small>余位</small></span>
            </button>
            <div v-if="!filteredLots.length" class="directory-empty">暂无车场</div>
          </div>
        </aside>
      </div>
      <p class="map-disclaimer">地图为示意底图，区县边界用于辅助判断方位；停车场的圆点位置按经纬度落点，非精确导航轨迹。步行距离为估算值，实际请以导航为准。</p>
    </section>
  </div>
</template>

<style scoped>
.map-page { padding-bottom: 80px; background: linear-gradient(180deg, #fbeff1 0, #f6e2e6 390px, #f9ecee 620px); }
.intro-stat { display: flex; flex-direction: column; align-items: flex-end; padding: 3px 3px 3px 25px; border-left: 1px solid rgba(255, 255, 255,.2); }
.intro-stat strong { font-family: Georgia, serif; font-size: 37px; line-height: 1.1; color: #f6c9d1; font-weight: 700; }
.intro-stat span { color: rgba(253, 245, 247,.69); font-size: 12px; margin-top: 2px; letter-spacing: .03em; }
.map-body { padding-top: 34px; }
.map-filters { padding: 17px 21px 13px; border-radius: 18px; margin-bottom: 16px; }
.map-search { display: flex; align-items: center; gap: 8px; height: 39px; padding: 0 13px; background: #fcf3f5; border: 1px solid rgba(209, 190, 188,.58); border-radius: 10px; margin-bottom: 13px; transition: border .2s, box-shadow .2s; }
.map-search:focus-within { border-color: var(--jade); box-shadow: 0 0 0 2px rgba(178, 63, 99,.07); background: #fdf5f7; }
.map-search > .el-icon { color: var(--ink-3); font-size: 15px; }
.map-search input { flex: 1; min-width: 0; border: 0; background: transparent; outline: 0; height: 100%; font-size: 12.5px; color: var(--ink); }
.map-search input::placeholder { color: #ac9da1; }
.map-search button { border: 0; background: #f0d6db; color: var(--ink-3); width: 20px; height: 20px; border-radius: 50%; cursor: pointer; line-height: 1; padding: 0; }
.district-tabs { display: flex; flex-wrap: wrap; gap: 5px; margin-bottom: 13px; }
.district-tabs button { display: inline-flex; align-items: center; gap: 5px; border: 1px solid transparent; background: transparent; border-radius: 20px; padding: 5px 10px; color: var(--ink-2); font-size: 12px; cursor: pointer; transition: all .2s; white-space: nowrap; }
.district-tabs button:hover { background: rgba(178, 63, 99,.06); color: var(--jade); }
.district-tabs button small { font-family: Georgia, serif; font-size: 12px; color: var(--ink-4); }
.district-tabs button.active { background: var(--jade); color: #fdf5f7; box-shadow: 0 4px 9px -5px rgba(139, 48, 77,.65); }
.district-tabs button.active small { color: rgba(253, 245, 247,.72); }
.filter-line { display: flex; flex-wrap: wrap; align-items: center; gap: 10px 26px; padding-top: 11px; border-top: 1px dashed var(--line); }
.filter-group { display: flex; align-items: center; flex-wrap: wrap; gap: 8px 12px; }
.fg-label { color: var(--ink-3); font-size: 12px; letter-spacing: .05em; }
.filter-group :deep(.el-checkbox-group) { display: flex; flex-wrap: wrap; gap: 1px 14px; }
.filter-group :deep(.el-checkbox) { height: 25px; margin-right: 0; }
.filter-group :deep(.el-checkbox__label) { font-size: 12px; color: var(--ink-2); padding-left: 6px; }
.cb-label { display: inline-flex; align-items: center; gap: 2px; }
.cb-label .el-icon { color: var(--gold); }
.crowd-group { gap: 4px; }
.crowd-chip { display: inline-flex; align-items: center; gap: 4px; border: 1px solid transparent; background: transparent; color: var(--ink-2); font-size: 12px; border-radius: 20px; padding: 4px 8px; cursor: pointer; white-space: nowrap; transition: all .2s; }
.crowd-chip i { width: 5px; height: 5px; border-radius: 50%; background: currentColor; display: inline-block; }
.crowd-chip.c-ample { color: #c15074; } .crowd-chip.c-medium { color: #a56b63; } .crowd-chip.c-tight { color: var(--vermilion); }
.crowd-chip.c-all { color: var(--ink-2); }
.crowd-chip:hover, .crowd-chip.active { background: #f7e3e7; border-color: rgba(203, 182, 179,.58); }
.clear-filter { margin-left: auto; border: 0; background: transparent; color: var(--vermilion); font-size: 12px; cursor: pointer; padding: 4px 2px; }
.map-stage { display: grid; grid-template-columns: minmax(0, 1fr) 330px; gap: 0; border-radius: 22px; padding: 0; overflow: hidden; background: linear-gradient(145deg, #fdf6f7, #f8e5e8); }
.map-canvas-wrap { min-width: 0; position: relative; padding: 5px 0 10px 2px; }
.map-hint { position: absolute; left: 21px; bottom: 18px; display: inline-flex; align-items: center; gap: 6px; padding: 6px 10px; border-radius: 20px; background: rgba(253, 245, 247,.84); border: 1px solid rgba(218, 201, 198,.6); color: var(--ink-3); font-size: 12px; backdrop-filter: blur(5px); pointer-events: none; }
.hint-dot { display: inline-block; width: 5px; height: 5px; background: var(--vermilion); border-radius: 50%; }
.map-side { border-left: 1px solid var(--line-soft); background: rgba(253, 245, 247,.25); padding: 22px 18px 12px; min-width: 0; display: flex; flex-direction: column; max-height: 657px; }
.side-head { padding: 0 4px 10px; }
.side-head h3 { margin: 4px 0 0; font-family: var(--font-serif); font-size: 21px; font-weight: 800; color: var(--ink); }
.side-head h3 small { font-family: var(--font-sans); font-size: 12px; font-weight: 400; color: var(--ink-3); margin-left: 4px; }
.selected-card { padding: 14px 15px 13px; border-radius: 14px; background: #fdf5f7; border: 1px solid rgba(209, 193, 190,.62); box-shadow: 0 11px 24px -20px rgba(51, 42, 44,.4); }
.selected-top { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 6px; }
.selected-loc { display: flex; align-items: center; gap: 2px; color: var(--jade); font-size: 12px; font-weight: 600; min-width: 0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.crowd-badge { display: inline-flex; align-items: center; gap: 4px; padding: 2px 6px; border-radius: 10px; font-size: 12px; white-space: nowrap; background: #f6e8eb; color: var(--ink-3); flex-shrink: 0; }
.crowd-badge i { display: inline-block; width: 5px; height: 5px; border-radius: 50%; background: currentColor; }
.crowd-badge.ample { background: rgba(178, 63, 99,.09); color: #b94067; }
.crowd-badge.medium { background: rgba(173, 128, 121,.12); color: #9a635b; }
.crowd-badge.tight { background: var(--vermilion-soft); color: var(--vermilion); }
.selected-card h2 { margin: 0 0 3px; font-family: var(--font-serif); font-size: 18px; font-weight: 800; color: var(--ink); line-height: 1.45; }
.selected-address { margin: 0; color: var(--ink-3); font-size: 12px; line-height: 1.5; }
.selected-main { margin: 13px 0 12px; }
.selected-free { display: flex; align-items: baseline; gap: 5px; margin-bottom: 6px; }
.selected-free strong { font-family: Georgia, serif; font-size: 30px; line-height: 1.05; color: var(--jade); font-weight: 700; }
.selected-free span { color: var(--ink-3); font-size: 12px; }
.selected-track { height: 4px; border-radius: 4px; background: #f2dade; overflow: hidden; }
.selected-track i { display: block; height: 100%; border-radius: 4px; }
.selected-track i.ample { background: linear-gradient(90deg,#dbabba,var(--jade)); }
.selected-track i.medium { background: linear-gradient(90deg,#cea39d,var(--gold)); }
.selected-track i.tight { background: linear-gradient(90deg,#d58e9b,var(--vermilion)); }
.selected-meta { display: grid; grid-template-columns: 1fr 1.25fr; gap: 7px; margin-bottom: 10px; }
.selected-meta > div { display: flex; align-items: flex-start; gap: 5px; background: #fcf2f4; border-radius: 7px; padding: 6px 6px; min-width: 0; }
.selected-meta .el-icon { color: var(--gold); margin-top: 2px; font-size: 12px; flex-shrink: 0; }
.selected-meta span { display: flex; flex-direction: column; gap: 1px; min-width: 0; }
.selected-meta small { font-size: 12px; color: var(--ink-3); }
.selected-meta strong { font-size: 12px; font-weight: 600; color: var(--ink); white-space: nowrap; }
.selected-tags { display: flex; flex-wrap: wrap; gap: 4px; margin-bottom: 11px; }
.selected-tags .tag { padding: 2px 6px; font-size: 12px; gap: 2px; }
.selected-link { padding: 9px 8px; font-size: 12px; }
.selected-placeholder { display: flex; align-items: center; justify-content: center; text-align: center; min-height: 130px; border: 1px dashed var(--line); border-radius: 13px; color: var(--ink-3); font-size: 12px; padding: 18px; }
.side-list-title { display: flex; justify-content: space-between; align-items: center; padding: 15px 4px 8px; }
.side-list-title span { font-family: var(--font-serif); font-size: 12.5px; color: var(--ink); font-weight: 700; }
.side-list-title small { font-size: 12px; color: var(--ink-4); }
.lot-directory { overflow-y: auto; flex: 1; min-height: 120px; padding-right: 3px; display: flex; flex-direction: column; gap: 3px; scrollbar-width: thin; scrollbar-color: #d8c6c4 transparent; }
.directory-row { display: flex; align-items: center; gap: 8px; width: 100%; border: 1px solid transparent; border-radius: 9px; background: transparent; text-align: left; padding: 8px 8px; cursor: pointer; color: var(--ink); transition: all .17s; flex-shrink: 0; }
.directory-row:hover { background: rgba(253, 245, 247,.78); }
.directory-row.active { background: #fdf5f7; border-color: rgba(178, 63, 99,.25); box-shadow: 0 4px 10px -8px rgba(51, 42, 44,.35); }
.dir-dot { width: 6px; height: 6px; border-radius: 50%; flex-shrink: 0; background: var(--gold); }
.dir-dot.ample { background: var(--jade); } .dir-dot.medium { background: var(--gold); } .dir-dot.tight { background: var(--vermilion); }
.dir-main { flex: 1; display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.dir-main strong { font-size: 12px; font-weight: 600; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.dir-main small { color: var(--ink-3); font-size: 12px; }
.dir-free { display: flex; align-items: baseline; gap: 2px; flex-shrink: 0; }
.dir-free strong { font-family: Georgia, serif; color: var(--jade); font-size: 16px; }
.dir-free small { font-size: 12px; color: var(--ink-3); }
.directory-empty { padding: 25px 10px; text-align: center; color: var(--ink-3); font-size: 12px; }
.panel-enter-active, .panel-leave-active { transition: opacity .2s, transform .2s; }
.panel-enter-from { opacity: 0; transform: translateY(5px); }
.panel-leave-to { opacity: 0; transform: translateY(-5px); }
.map-loading { display: flex; flex-direction: column; align-items: center; justify-content: center; height: 440px; border-radius: 22px; background: #fdf6f7; color: var(--ink-3); font-size: 12px; gap: 15px; }
.map-loading-art { position: relative; display: flex; gap: 9px; }
.map-loading-art span { width: 10px; height: 10px; border-radius: 50%; background: var(--jade); animation: load-dots 1.4s infinite ease-in-out; }
.map-loading-art span:nth-child(2) { background: var(--gold); animation-delay: .18s; }
.map-loading-art span:nth-child(3) { background: var(--vermilion); animation-delay: .36s; }
@keyframes load-dots { 0%, 80%, 100% { transform: scale(.65); opacity: .35; } 40% { transform: scale(1); opacity: 1; } }
.map-empty { min-height: 600px; display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; padding: 30px; }
.empty-mark { width: 57px; height: 57px; border-radius: 50%; border: 1px dashed var(--gold); display: flex; align-items: center; justify-content: center; font-family: var(--font-serif); font-size: 24px; color: var(--gold); margin-bottom: 15px; }
.map-empty h3 { margin: 0 0 7px; font-family: var(--font-serif); font-size: 20px; color: var(--ink); }
.map-empty p { margin: 0 0 16px; font-size: 12px; color: var(--ink-3); }
.map-disclaimer { margin: 15px 4px 0; color: var(--ink-4); font-size: 12px; line-height: 1.75; }
@media (max-width: 1000px) {
  .map-stage { grid-template-columns: minmax(0, 1fr) 285px; }
  .map-side { padding-left: 14px; padding-right: 13px; }
  .selected-meta { grid-template-columns: 1fr; gap: 4px; }
  .selected-meta > div { padding: 4px 6px; }
}
@media (max-width: 800px) {
  .map-stage { grid-template-columns: 1fr; }
  .map-side { border-left: 0; border-top: 1px solid var(--line-soft); max-height: none; padding: 20px 19px 16px; }
  .lot-directory { max-height: 280px; }
  .map-canvas-wrap :deep(.map-chart) { height: 500px !important; }
  .intro-stat { padding-left: 14px; }
  .intro-stat strong { font-size: 30px; }
  .intro-stat span { font-size: 12px; }
}
@media (max-width: 540px) {
  .map-body { padding-top: 22px; }
  .map-filters { padding: 13px 12px 11px; }
  .district-tabs { flex-wrap: nowrap; overflow-x: auto; padding-bottom: 4px; margin-bottom: 8px; scrollbar-width: none; }
  .district-tabs::-webkit-scrollbar { display: none; }
  .filter-line { gap: 9px 15px; }
  .crowd-group { width: 100%; }
  .clear-filter { margin-left: auto; }
  .map-canvas-wrap :deep(.map-chart) { height: 420px !important; }
  .map-hint { left: 13px; bottom: 11px; font-size: 12px; padding: 4px 7px; }
  .map-side { padding: 17px 12px 12px; }
}
</style>
