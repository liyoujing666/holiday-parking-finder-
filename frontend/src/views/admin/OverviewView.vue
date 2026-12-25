<script setup>
import { computed, onMounted, ref } from 'vue'
import { ArrowRight, Bell, Calendar, Coin, DataAnalysis, Location, OfficeBuilding, Refresh, Tickets, UserFilled, Van } from '@element-plus/icons-vue'
import { getAdminOverview } from '@/api'
import { LOT_STATUS, REPORT_STATUS, percent, shortDate, shortDateTime } from '@/utils/format'

const loading = ref(true)
const error = ref('')
const data = ref(null)

const kpis = computed(() => {
  const d = data.value || {}
  return [
    { label: '停车场总数', value: d.lotCount ?? 0, unit: '座', icon: OfficeBuilding, tone: 'jade', note: `正常开放 ${d.openLotCount ?? 0} 座` },
    { label: '泊位总供给', value: d.totalSpaces ?? 0, unit: '个', icon: Van, tone: 'gold', note: `覆盖 ${d.destinationCount ?? 0} 个热门目的地` },
    { label: '实时空余泊位', value: d.totalFreeSpaces ?? 0, unit: '个', icon: Location, tone: 'jade', note: `全平台余位率 ${percent(d.totalSpaces ? d.totalFreeSpaces / d.totalSpaces : 0)}` },
    { label: '注册车主', value: d.userCount ?? 0, unit: '位', icon: UserFilled, tone: 'ink', note: `累计收藏 ${d.favoriteCount ?? 0} 次` },
    { label: '待审核上报', value: d.pendingReportCount ?? 0, unit: '条', icon: Bell, tone: 'vermilion', note: d.pendingReportCount ? '等待管理员核实处理' : '当前没有积压的上报', accent: true },
    { label: '累计采纳上报', value: d.approvedReportCount ?? 0, unit: '条', icon: Tickets, tone: 'gold', note: '采纳后已同步更新车场余位' },
  ]
})
const freeRatio = computed(() => { const d = data.value; return d?.totalSpaces ? Math.min(100, Math.round(d.totalFreeSpaces / d.totalSpaces * 100)) : 0 })
const openRatio = computed(() => { const d = data.value; return d?.lotCount ? Math.min(100, Math.round(d.openLotCount / d.lotCount * 100)) : 0 })

async function load() {
  loading.value = true
  error.value = ''
  try { data.value = await getAdminOverview() } catch (err) { error.value = err.message || '总览数据加载失败' } finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <div class="overview-page">
    <div class="admin-page-head">
      <div><span class="kicker">DAILY BRIEFING · 今日运营简报</span><h1>运营总览</h1><p>从泊位供给到车主分享，一页看清姑苏停的实时脉搏。</p></div>
      <div class="admin-head-actions"><button type="button" class="btn btn-ghost btn-sm" :disabled="loading" @click="load"><el-icon><Refresh /></el-icon>刷新数据</button><RouterLink to="/admin/reports?status=PENDING" class="btn btn-primary btn-sm"><el-icon><Tickets /></el-icon>处理待审上报<ArrowRight /></RouterLink></div>
    </div>

    <div v-if="error" class="admin-card admin-error"><strong>暂时无法读取运营数据</strong><span>{{ error }}</span><button type="button" class="btn btn-outline btn-sm" @click="load">重新加载</button></div>
    <template v-else>
      <div v-if="loading && !data" class="admin-card admin-loading"><el-skeleton :rows="7" animated /></div>
      <template v-else-if="data">
        <section class="kpi-grid" aria-label="核心运营指标">
          <article v-for="k in kpis" :key="k.label" class="kpi-card admin-card" :class="[k.tone, { accent: k.accent }]">
            <div class="kpi-top"><span class="kpi-icon"><el-icon><component :is="k.icon" /></el-icon></span><small>{{ k.label }}</small><i v-if="k.accent && k.value" class="pulse-dot"></i></div>
            <div class="kpi-value"><strong>{{ Number(k.value).toLocaleString('zh-CN') }}</strong><span>{{ k.unit }}</span></div>
            <p>{{ k.note }}</p>
          </article>
        </section>

        <section class="pulse-grid">
          <div class="admin-card pulse-card">
            <div class="pulse-head"><div><small>泊位实时供需</small><h2>全平台空余率</h2></div><strong>{{ freeRatio }}<em>%</em></strong></div>
            <div class="bar-track"><i :style="{ width: freeRatio + '%' }"></i></div>
            <div class="bar-legend"><span><i class="jade-dot"></i>空余 {{ data.totalFreeSpaces }} 个</span><span>在占 / 已用 {{ Math.max(0, data.totalSpaces - data.totalFreeSpaces) }} 个</span><span>总泊位 {{ data.totalSpaces }} 个</span></div>
          </div>
          <div class="admin-card pulse-card">
            <div class="pulse-head"><div><small>停车场运营健康度</small><h2>正常开放比例</h2></div><strong>{{ openRatio }}<em>%</em></strong></div>
            <div class="bar-track gold"><i :style="{ width: openRatio + '%' }"></i></div>
            <div class="bar-legend"><span><i class="gold-dot"></i>正常开放 {{ data.openLotCount }} 座</span><span>其他状态 {{ Math.max(0, data.lotCount - data.openLotCount) }} 座</span><span>共 {{ data.lotCount }} 座</span></div>
          </div>
          <div class="admin-card pulse-card engagement">
            <div class="pulse-head"><div><small>车主参与度</small><h2>共建可信余位</h2></div><span class="eng-icon"><el-icon><DataAnalysis /></el-icon></span></div>
            <div class="eng-grid"><div><strong>{{ data.userCount }}</strong><small>注册车主</small></div><div><strong>{{ data.approvedReportCount }}</strong><small>已采纳上报</small></div><div><strong>{{ data.favoriteCount }}</strong><small>收藏关系</small></div></div>
          </div>
        </section>

        <section class="dash-grid">
          <div class="admin-card pending-card">
            <div class="admin-card-head"><h2><el-icon><Bell /></el-icon>待我审核的上报<span v-if="data.pendingReportCount" class="admin-pill-count">{{ data.pendingReportCount }}</span></h2><RouterLink to="/admin/reports?status=PENDING" class="admin-action-link">查看全部待审<el-icon><ArrowRight /></el-icon></RouterLink></div>
            <div v-if="data.pendingReports?.length" class="pending-list">
              <div v-for="rep in data.pendingReports" :key="rep.id" class="pending-row">
                <div class="rep-seal">报</div>
                <div class="rep-main">
                  <div class="rep-title"><h3>{{ rep.lotName }}</h3><span class="admin-status" :class="(rep.lotStatus || '').toLowerCase()">{{ LOT_STATUS[rep.lotStatus]?.label || rep.lotStatus || '未知状态' }}</span></div>
                  <p class="rep-meta">{{ rep.nickname || rep.username || '热心车主' }} · {{ shortDateTime(rep.createdAt) }} 提交 <span v-if="rep.remark">· “{{ rep.remark }}”</span></p>
                  <div class="rep-numbers"><span>车主上报 <strong>{{ rep.reportedFree }}</strong> 个空位</span><i></i><span>系统当前 <strong>{{ rep.currentFreeSpaces }}</strong> 个</span><i></i><span>总泊位 {{ rep.totalSpaces }} 个</span></div>
                </div>
                <RouterLink :to="{ path: '/admin/reports', query: { status: 'PENDING', focus: rep.id } }" class="btn btn-outline-red btn-sm">去审核 <el-icon><ArrowRight /></el-icon></RouterLink>
              </div>
            </div>
            <div v-else class="empty-pending"><span class="done-ring"><el-icon><OfficeBuilding /></el-icon></span><div><h3>上报都处理完了，清清爽爽。</h3><p>新的车主分享会出现在这里，记得常回来看看。</p></div></div>
          </div>

          <aside class="admin-card holiday-card">
            <div class="admin-card-head"><h2><el-icon><Calendar /></el-icon>即将到来的假期</h2><RouterLink to="/admin/holidays" class="admin-action-link">日历配置<el-icon><ArrowRight /></el-icon></RouterLink></div>
            <div v-if="data.upcomingHolidays?.length" class="holiday-list">
              <div v-for="h in data.upcomingHolidays" :key="h.startDate + h.holidayName" class="holiday-item">
                <div class="h-date"><strong>{{ shortDate(h.startDate) }}</strong><small>至 {{ shortDate(h.endDate) }}</small></div>
                <div class="h-info"><h3>{{ h.holidayName }}</h3><p>共 {{ h.dayCount }} 天 · 节假日客流预测已生效</p></div>
                <span class="h-days">{{ h.dayCount }}<small>天</small></span>
              </div>
            </div>
            <div v-else class="admin-empty"><span>历</span><strong>暂无即将到来的假期</strong>可在节假日配置中维护未来日期。</div>
            <div class="calendar-note"><el-icon><Coin /></el-icon><p>节假日客流与周末 / 工作日分别建模，配置的假期会直接参与余位预测与推荐排序。</p></div>
          </aside>
        </section>

        <section class="quick-links">
          <RouterLink to="/admin/lots"><span class="q-icon"><el-icon><OfficeBuilding /></el-icon></span><div><strong>停车场与余位</strong><small>新增车场、调整运营状态和实时泊位</small></div><el-icon><ArrowRight /></el-icon></RouterLink>
          <RouterLink to="/admin/reports"><span class="q-icon"><el-icon><Tickets /></el-icon></span><div><strong>余位上报审核</strong><small>核实车主分享，通过后自动同步车场余位</small></div><el-icon><ArrowRight /></el-icon></RouterLink>
          <RouterLink to="/admin/holidays"><span class="q-icon"><el-icon><Calendar /></el-icon></span><div><strong>节假日日历</strong><small>维护法定假期、调休上班日与周末规则</small></div><el-icon><ArrowRight /></el-icon></RouterLink>
        </section>
      </template>
    </template>
  </div>
</template>

<style scoped>
.btn-outline-red { color: var(--vermilion-deep); border-color: #e9c6cc; background: #fdf5f7; }
.btn-outline-red:hover { color: #fdf5f7; background: var(--vermilion); border-color: var(--vermilion); }
.kpi-grid { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 13px; margin-bottom: 15px; }
.kpi-card { position: relative; padding: 15px 15px 14px; overflow: hidden; border-radius: 15px; }
.kpi-card::after { content: ""; position: absolute; right: -18px; bottom: -30px; width: 75px; height: 75px; border: 15px solid rgba(178, 63, 99,.035); border-radius: 50%; pointer-events: none; }
.kpi-top { display: flex; align-items: center; gap: 6px; margin-bottom: 13px; }
.kpi-icon { display: inline-flex; align-items: center; justify-content: center; width: 28px; height: 28px; border-radius: 8px; font-size: 15px; color: #b23f63; background: #f9f1f3; }
.kpi-card.gold .kpi-icon { color: #9b635b; background: #f8e2e6; }
.kpi-card.ink .kpi-icon { color: #b05874; background: #f6eff1; }
.kpi-card.vermilion .kpi-icon { color: #b55667; background: #faeef0; }
.kpi-top small { color: #84777a; font-size: 12px; font-weight: 500; white-space: nowrap; }
.kpi-card.accent { background: linear-gradient(145deg, #fdf5f7, #fdf1f3); border-color: #e7d2cf; }
.pulse-dot { width: 6px; height: 6px; border-radius: 50%; background: var(--vermilion); margin-left: auto; box-shadow: 0 0 0 3px rgba(188, 94, 111,.12); animation: soft-pulse 2.2s ease-in-out infinite; }
@keyframes soft-pulse { 50% { box-shadow: 0 0 0 6px rgba(188, 94, 111,.03); } }
.kpi-value { display: flex; align-items: baseline; gap: 5px; margin-bottom: 5px; }
.kpi-value strong { font-family: Georgia, 'Times New Roman', serif; font-size: clamp(25px, 2.15vw, 33px); line-height: 1.15; font-weight: 700; letter-spacing: -.025em; color: #80354d; }
.kpi-card.accent .kpi-value strong { color: var(--vermilion-deep); }
.kpi-value span { color: #dfc1cb; font-size: 12px; }
.kpi-card p { margin: 0; color: #dfc1cb; font-size: 12px; line-height: 1.65; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.pulse-grid { display: grid; grid-template-columns: 1fr 1fr .92fr; gap: 15px; margin-bottom: 15px; }
.pulse-card { padding: 16px 19px 14px; border-radius: 15px; }
.pulse-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 12px; }
.pulse-head small { display: block; color: #9f7f7a; font-size: 12px; letter-spacing: .07em; margin-bottom: 2px; }
.pulse-head h2 { margin: 0; font-size: 15px; font-weight: 700; }
.pulse-head strong { font-family: Georgia, serif; font-size: 28px; line-height: 1; color: var(--jade); letter-spacing: -.02em; }
.pulse-head strong em { font-style: normal; font-size: 12px; margin-left: 1px; color: #e6cfd6; }
.bar-track { height: 7px; border-radius: 7px; overflow: hidden; background: #f5e3e6; margin-bottom: 9px; }
.bar-track i { display: block; height: 100%; border-radius: 7px; background: linear-gradient(90deg, #cb7b94, #ab3d60); transition: width .6s ease; }
.bar-track.gold i { background: linear-gradient(90deg, #c5968f, #a87169); }
.bar-legend { display: flex; flex-wrap: wrap; gap: 4px 12px; color: #93888b; font-size: 12px; }
.bar-legend span { display: inline-flex; align-items: center; gap: 4px; white-space: nowrap; }
.bar-legend i { width: 5px; height: 5px; border-radius: 50%; display: inline-block; }
.jade-dot { background: #c25a7b; }.gold-dot { background: #b17f77; }
.engagement .pulse-head { margin-bottom: 10px; }
.eng-icon { display: inline-flex; align-items: center; justify-content: center; width: 32px; height: 32px; border-radius: 9px; background: #f7e4e7; color: #a97f78; font-size: 17px; }
.eng-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 0; padding-top: 3px; }
.eng-grid div { border-right: 1px solid #f1dade; display: flex; flex-direction: column; gap: 2px; padding-left: 11px; }
.eng-grid div:first-child { padding-left: 0; }
.eng-grid div:last-child { border: 0; }
.eng-grid strong { font-family: Georgia, serif; font-size: 22px; line-height: 1.25; color: #96415c; }
.eng-grid small { color: #93888b; font-size: 12px; }
.dash-grid { display: grid; grid-template-columns: minmax(0, 1.55fr) minmax(290px, .8fr); gap: 15px; margin-bottom: 15px; align-items: start; }
.pending-card, .holiday-card { border-radius: 16px; overflow: hidden; }
.pending-row { display: flex; align-items: center; gap: 12px; padding: 14px 20px; border-bottom: 1px dashed #efd2d7; }
.pending-row:last-child { border-bottom: 0; }
.rep-seal { flex-shrink: 0; width: 34px; height: 34px; border-radius: 9px; border: 1px solid #e1c8c4; background: #fae9ec; color: #9f6e67; display: inline-flex; align-items: center; justify-content: center; font-family: var(--font-serif); font-weight: 700; font-size: 15px; }
.rep-main { flex: 1; min-width: 0; }
.rep-title { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 8px; margin-bottom: 2px; }
.rep-title h3 { margin: 0; font-family: var(--font-serif); font-size: 14.5px; font-weight: 700; color: var(--ink); }
.rep-meta { margin: 0 0 5px; color: #94898c; font-size: 12px; line-height: 1.7; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.rep-numbers { display: flex; flex-wrap: wrap; align-items: center; gap: 4px 8px; font-size: 12px; color: #8e8285; }
.rep-numbers strong { font-family: Georgia, serif; font-size: 15px; color: #ac3f62; padding: 0 1px; }
.rep-numbers i { width: 2px; height: 2px; background: #c6b9bc; border-radius: 50%; }
.pending-row .btn { flex-shrink: 0; padding: 0 11px; height: 30px; font-size: 12px; gap: 2px; }
.empty-pending { display: flex; align-items: center; justify-content: center; gap: 14px; padding: 37px 20px; }
.done-ring { width: 44px; height: 44px; border-radius: 50%; background: #faf3f5; border: 1px solid #efdae0; display: inline-flex; align-items: center; justify-content: center; color: #c87690; font-size: 21px; }
.empty-pending h3 { margin: 0 0 4px; font-family: var(--font-serif); font-size: 16px; color: var(--ink); }
.empty-pending p { margin: 0; color: #978b8e; font-size: 12px; }
.holiday-item { display: flex; align-items: center; gap: 10px; padding: 13px 18px 12px; border-bottom: 1px dashed #efd2d7; }
.h-date { flex-shrink: 0; width: 67px; padding: 6px 5px; background: #f9e7ea; border: 1px solid #eec7ce; border-radius: 9px; text-align: center; }
.h-date strong { display: block; font-family: var(--font-serif); font-size: 12px; color: #81524b; white-space: nowrap; line-height: 1.5; }
.h-date small { display: block; font-size: 12px; color: #9e868c; white-space: nowrap; line-height: 1.5; }
.h-info { flex: 1; min-width: 0; }
.h-info h3 { margin: 0 0 3px; font-family: var(--font-serif); font-size: 14.5px; font-weight: 700; color: var(--ink); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.h-info p { margin: 0; color: #978b8e; font-size: 12px; line-height: 1.7; }
.h-days { flex-shrink: 0; font-family: Georgia, serif; font-size: 22px; font-weight: 700; color: var(--jade); }
.h-days small { font-family: var(--font-sans); font-weight: 400; font-size: 12px; color: #e7d0d8; margin-left: 1px; }
.calendar-note { display: flex; align-items: flex-start; gap: 7px; margin: 12px 15px 14px; padding: 10px 11px; background: #fbf1f3; border-radius: 10px; color: #95757d; }
.calendar-note .el-icon { flex-shrink: 0; margin-top: 2px; font-size: 13px; }
.calendar-note p { margin: 0; font-size: 12px; line-height: 1.8; color: #907d82; }
.quick-links { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
.quick-links > a { display: flex; align-items: center; gap: 11px; padding: 14px 15px; background: rgba(253, 245, 247,.53); border: 1px solid #ebcbd1; border-radius: 14px; transition: all .22s; }
.quick-links > a:hover { background: #fdf5f7; border-color: #c4a8a4; transform: translateY(-2px); box-shadow: 0 10px 22px -17px rgba(77, 57, 53,.35); }
.q-icon { width: 33px; height: 33px; flex-shrink: 0; border-radius: 9px; background: #f9f3f5; color: #be5e7c; display: inline-flex; align-items: center; justify-content: center; font-size: 17px; }
.quick-links > a div { flex: 1; min-width: 0; }
.quick-links strong { display: block; font-family: var(--font-serif); font-size: 13px; font-weight: 700; color: var(--ink); }
.quick-links small { display: block; color: #94898c; font-size: 12px; line-height: 1.7; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.quick-links > a > .el-icon { color: #b5a3a8; font-size: 13px; flex-shrink: 0; }
@media (max-width: 1260px) { .kpi-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); } .pulse-grid { grid-template-columns: 1fr 1fr; } .pulse-grid .engagement { grid-column: span 2; } .dash-grid { grid-template-columns: 1fr; } }
@media (max-width: 760px) { .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; } .kpi-card { padding: 13px 12px; } .pulse-grid { grid-template-columns: 1fr; gap: 10px; } .pulse-grid .engagement { grid-column: auto; } .quick-links { grid-template-columns: 1fr; gap: 10px; } .pending-row { flex-wrap: wrap; padding: 13px 14px; gap: 9px; } .pending-row .btn { margin-left: 46px; } .rep-meta { white-space: normal; } .dash-grid { gap: 12px; } }
</style>
