<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Clock, Lightning, Location, Star, StarFilled, Wallet } from '@element-plus/icons-vue'
import { crowdLabel, percent, priceText } from '@/utils/format'
import { useAuthStore } from '@/stores/auth'
import { useFavoritesStore } from '@/stores/favorites'

const props = defineProps({
  lot: { type: Object, required: true },
  rank: { type: Number, default: 0 },
  showFavorite: { type: Boolean, default: true },
})
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const favorites = useFavoritesStore()
const busy = ref(false)

const crowd = computed(() => crowdLabel(props.lot.freeSpaces, props.lot.totalSpaces))
const isFavorite = computed(() => auth.isLoggedIn && favorites.has(props.lot.id))
const freePercent = computed(() => {
  if (!props.lot.totalSpaces) return 0
  return Math.max(0, Math.min(100, Math.round((props.lot.freeSpaces / props.lot.totalSpaces) * 100)))
})

async function toggleFavorite() {
  if (!auth.isLoggedIn) {
    ElMessage.info('登录后即可收藏常去的停车场')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (busy.value) return
  busy.value = true
  try {
    const nowFavorite = await favorites.toggle(props.lot.id)
    ElMessage.success(nowFavorite ? '已加入我的收藏' : '已取消收藏')
  } catch (error) {
    ElMessage.error(error.message || '收藏操作失败')
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <article class="lot-card paper-card">
    <div v-if="rank" class="lot-rank"><span>推荐</span><strong>{{ String(rank).padStart(2, '0') }}</strong></div>
    <div class="lot-head">
      <div class="lot-heading">
        <div class="lot-loc"><el-icon><Location /></el-icon>{{ lot.district }}<span v-if="lot.status !== 'OPEN'" class="closed-note">· 当前{{ lot.status === 'CLOSED' ? '暂停开放' : '维护中' }}</span></div>
        <h3><RouterLink :to="`/lots/${lot.id}`">{{ lot.name }}</RouterLink></h3>
        <p class="lot-address">{{ lot.address }}</p>
      </div>
      <button v-if="showFavorite" class="fav-btn" :class="{ active: isFavorite }" type="button" :disabled="busy" :aria-label="isFavorite ? '取消收藏' : '收藏停车场'" :title="isFavorite ? '取消收藏' : '收藏'" @click="toggleFavorite">
        <el-icon :size="19"><StarFilled v-if="isFavorite" /><Star v-else /></el-icon>
      </button>
    </div>

    <div class="lot-tags">
      <span v-if="lot.hasCharging" class="tag jade"><el-icon><Lightning /></el-icon>充电桩</span>
      <span v-if="lot.hasAccessible" class="tag">无障碍车位</span>
      <span v-if="lot.hasGuard" class="tag">现场值守</span>
      <span class="tag gold">{{ lot.district }} · {{ lot.operator || '公共停车' }}</span>
    </div>

    <div class="lot-metrics">
      <div class="metric-free">
        <div class="metric-label">当前余位 <span class="crowd-dot" :class="crowd.key"></span>{{ crowd.label }}</div>
        <div class="free-number"><strong>{{ lot.freeSpaces }}</strong><span>/ {{ lot.totalSpaces }} 个</span></div>
        <div class="free-track"><span :class="crowd.key" :style="{ width: `${freePercent}%` }"></span></div>
      </div>
      <div class="metric-price">
        <div class="metric-label"><el-icon><Wallet /></el-icon>参考价格</div>
        <div class="price-number"><strong>{{ priceText(lot.pricePerHour) }}</strong><span>/ 小时</span></div>
        <small>{{ Number(lot.dailyCap) > 0 ? `当日封顶 ${priceText(lot.dailyCap)}` : '不设当日封顶' }}</small>
      </div>
    </div>

    <div class="lot-foot">
      <span class="hours"><el-icon><Clock /></el-icon>开放时段 {{ lot.openHours }}</span>
      <RouterLink :to="`/lots/${lot.id}`" class="detail-link">查看详情 <el-icon><ArrowRight /></el-icon></RouterLink>
    </div>
  </article>
</template>

<style scoped>
.lot-card { position: relative; display: flex; flex-direction: column; padding: 24px 24px 18px; overflow: hidden; transition: transform 0.3s, box-shadow 0.3s, border-color 0.3s; }
.lot-card:hover { transform: translateY(-4px); border-color: #e5cad3; box-shadow: var(--shadow-md); }
.lot-card::before { content: ""; position: absolute; top: 0; left: 24px; width: 44px; height: 3px; background: var(--vermilion); border-radius: 0 0 3px 3px; opacity: 0.82; }
.lot-rank { position: absolute; top: 0; right: 0; display: flex; align-items: center; gap: 6px; padding: 7px 14px 7px 18px; border-radius: 0 22px 0 16px; color: #fdf5f7; background: var(--jade); }
.lot-rank span { font-size: 12px; opacity: 0.78; letter-spacing: 0.08em; }
.lot-rank strong { font-family: Georgia, serif; font-size: 15px; letter-spacing: 0.04em; }
.lot-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 14px; margin-bottom: 13px; }
.lot-heading { min-width: 0; }
.lot-loc { display: flex; align-items: center; gap: 4px; margin-bottom: 7px; color: var(--jade); font-size: 12px; font-weight: 600; letter-spacing: 0.04em; }
.closed-note { color: var(--vermilion); }
.lot-heading h3 { margin: 0 0 6px; font-size: 20px; line-height: 1.4; letter-spacing: 0.01em; }
.lot-heading h3 a { transition: color 0.2s; }
.lot-heading h3 a:hover { color: var(--jade); }
.lot-address { margin: 0; color: var(--ink-3); font-size: 12.5px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 300px; }
.fav-btn { flex-shrink: 0; width: 38px; height: 38px; display: inline-flex; align-items: center; justify-content: center; border: 1px solid var(--line); border-radius: 50%; background: var(--surface-muted); color: var(--ink-4); cursor: pointer; transition: all 0.2s; }
.fav-btn:hover { color: var(--gold); border-color: var(--gold-light); background: var(--gold-soft); }
.fav-btn.active { color: var(--vermilion); border-color: #eccad0; background: var(--vermilion-soft); }
.fav-btn:disabled { opacity: 0.6; cursor: wait; }
.lot-tags { display: flex; flex-wrap: wrap; gap: 7px; margin-bottom: 20px; padding-right: 8px; }
.lot-tags .el-icon { font-size: 12px; }
.lot-metrics { display: grid; grid-template-columns: 1.15fr 0.85fr; gap: 18px; padding: 16px 0 15px; border-top: 1px dashed var(--line); margin-top: auto; }
.metric-label { display: flex; align-items: center; gap: 5px; margin-bottom: 6px; color: var(--ink-3); font-size: 12px; }
.crowd-dot { width: 6px; height: 6px; border-radius: 50%; background: currentColor; margin-left: 4px; }
.crowd-dot.ample { color: var(--jade); background: var(--jade); }
.crowd-dot.medium { color: var(--gold); background: var(--gold); }
.crowd-dot.tight { color: var(--vermilion); background: var(--vermilion); }
.free-number { display: flex; align-items: baseline; gap: 5px; margin-bottom: 7px; line-height: 1; }
.free-number strong { font-family: Georgia, 'Times New Roman', serif; font-size: 33px; font-weight: 700; color: var(--jade-deep); letter-spacing: -0.02em; }
.free-number span { color: var(--ink-3); font-size: 12px; }
.free-track { height: 4px; background: var(--paper-deep); border-radius: 4px; overflow: hidden; }
.free-track span { display: block; height: 100%; border-radius: inherit; transition: width 0.5s; }
.free-track span.ample { background: linear-gradient(90deg, #d395a9, var(--jade)); }
.free-track span.medium { background: linear-gradient(90deg, #cba099, var(--gold)); }
.free-track span.tight { background: linear-gradient(90deg, #d48b98, var(--vermilion)); }
.metric-price { padding-left: 18px; border-left: 1px solid var(--line-soft); }
.price-number { display: flex; align-items: baseline; gap: 4px; line-height: 1; margin-bottom: 8px; }
.price-number strong { font-family: Georgia, 'Times New Roman', serif; font-size: 25px; color: var(--ink); }
.price-number span { color: var(--ink-3); font-size: 12px; }
.metric-price small { color: var(--ink-3); font-size: 12px; }
.lot-foot { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding-top: 13px; border-top: 1px solid var(--line-soft); }
.hours { display: inline-flex; align-items: center; gap: 5px; color: var(--ink-3); font-size: 12px; white-space: nowrap; }
.detail-link { display: inline-flex; align-items: center; gap: 3px; color: var(--jade); font-weight: 700; font-size: 12.5px; white-space: nowrap; transition: gap 0.2s; }
.detail-link:hover { gap: 7px; color: var(--jade-deep); }
.lot-rank ~ .lot-head { padding-top: 22px; }
@media (max-width: 400px) {
  .lot-card { padding: 22px 18px 16px; }
  .lot-metrics { gap: 12px; }
  .metric-price { padding-left: 12px; }
  .free-number strong { font-size: 29px; }
}
</style>
