<script setup>
import { nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ChatDotRound, Check, Compass, Delete, Location, MagicStick, Promotion, Search, Timer, Warning } from '@element-plus/icons-vue'
import BrandMark from '@/components/BrandMark.vue'
import PageIntro from '@/components/PageIntro.vue'
import { interpretAssistant } from '@/api'
import { hourLabel, money, shortDate, weekdayOf } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const input = ref('')
const sending = ref(false)
const scrollBox = ref(null)
let messageSeq = 0

const starterIdeas = [
  { icon: '园', title: '园林漫游', text: '周六下午两点去拙政园，想找充电方便、步行不超过500米的车位，最好便宜一点。' },
  { icon: '假', title: '假日出行', text: '国庆节上午十点去平江路，一家三口玩四个小时，希望离得近、余位多。' },
  { icon: '夜', title: '夜游山塘', text: '今晚七点去山塘街，找无障碍车位，步行别超过300米。' },
  { icon: '山', title: '太湖小憩', text: '这周日上午十点去太湖西山岛，想找充电桩，停车费不要太贵。' },
]
const capabilities = [
  { label: '去哪里', icon: Location, text: '识别拙政园、平江路、山塘街、观前街等已登记目的地及其别名' },
  { label: '何时到', icon: Timer, text: '理解今天、明天、周六、国庆节、上午十点等相对或明确时间' },
  { label: '怎么选', icon: Compass, text: '听懂「近一点」「余位多」「便宜点」与步行距离、停留时长' },
  { label: '要什么', icon: MagicStick, text: '识别充电桩、无障碍车位等明确设施需求' },
]
const followUps = ['想换成周六上午十点到', '希望步行不超过 300 米', '要有充电桩，便宜一点更好']

const messages = reactive([])

function welcome() {
  messages.push({
    id: ++messageSeq, role: 'assistant', intro: true,
    text: '你好，我是苏停停，小苏的出行助手。你只需要把「什么时候、去哪里、有什么要求」像平常说话一样告诉我，我会先复述理解到的条件，再结合节假日日历与余位预测给你找车位。',
  })
}

function scrollToBottom() {
  nextTick(() => { if (scrollBox.value) scrollBox.value.scrollTop = scrollBox.value.scrollHeight })
}

function chooseIdea(text) {
  input.value = text
  if (!sending.value) send()
}

async function send(raw) {
  const text = (raw ?? input.value).trim()
  if (!text) { ElMessage.info('先告诉我想去哪里、什么时候到'); return }
  if (sending.value) return
  if (raw === undefined) input.value = ''
  const userMsg = { id: ++messageSeq, role: 'user', text }
  const replyMsg = { id: ++messageSeq, role: 'assistant', loading: true, text: '' }
  messages.push(userMsg, replyMsg)
  sending.value = true
  scrollToBottom()
  try {
    const data = await interpretAssistant(text)
    Object.assign(replyMsg, { loading: false, data, text: data.reply || '我已经收到你的需求，下面是为你整理的方案。' })
  } catch (error) {
    Object.assign(replyMsg, { loading: false, error: true, text: error.message || '我刚刚没能理解这句话，请换个说法再试一次。' })
  } finally {
    sending.value = false
    scrollToBottom()
  }
}

function clearChat() {
  if (sending.value) return
  messages.splice(0, messages.length)
  welcome()
  input.value = ''
}
function goFinder(msg) {
  const criteria = msg.data?.criteria
  if (!criteria) return
  const query = {}
  if (criteria.destination?.id) query.destination = criteria.destination.id
  if (criteria.date) query.date = criteria.date
  if (criteria.hour != null) query.hour = criteria.hour
  if (criteria.durationHours) query.duration = criteria.durationHours
  if (criteria.preference) query.preference = criteria.preference
  if (criteria.maxWalkMeters) query.maxWalk = criteria.maxWalkMeters
  router.push({ name: 'finder', query })
}
function criteriaItems(c) {
  if (!c) return []
  const items = []
  if (c.destination?.name || c.destinationKeyword) items.push({ label: '目的地', value: c.destination?.name || c.destinationKeyword })
  if (c.date) items.push({ label: '到达日期', value: `${shortDate(c.date)} ${weekdayOf(c.date)}` })
  if (c.hour != null) items.push({ label: '到达时间', value: c.hourLabel || hourLabel(c.hour) })
  if (c.durationHours) items.push({ label: '预计停留', value: `${c.durationHours} 小时` })
  if (c.preferenceLabel) items.push({ label: '推荐偏好', value: c.preferenceLabel })
  if (c.maxWalkMeters) items.push({ label: '步行上限', value: `${c.maxWalkMeters} 米` })
  if (c.requireCharging) items.push({ label: '设施', value: '需充电桩' })
  if (c.requireAccessible) items.push({ label: '设施', value: '需无障碍车位' })
  return items
}
function hourSpan(hour) {
  return `${String(hour).padStart(2, '0')}:00–${String((hour + 1) % 24).padStart(2, '0')}:00`
}

onMounted(() => {
  welcome()
  const initial = typeof route.query.q === 'string' ? route.query.q.trim() : ''
  if (initial) { input.value = initial; send() }
})
</script>

<template>
  <div class="assistant-page">
    <PageIntro title="出行助手" description="输入时间、目的地和停车偏好，系统会先复述解析到的条件，再结合节假日日历、实时余位和预测结果给出推荐与理由。">
      <template #extra><div class="intro-stamp"><span class="stamp-glyph">听</span><span><strong>先把需求听明白</strong><small>规则解析 · 条件透明 · 不编造数据</small></span></div></template>
    </PageIntro>

    <section class="container assistant-layout">
      <div class="chat-shell paper-card">
        <header class="chat-head">
          <div class="chat-person"><BrandMark :size="37" /><div><strong>苏停停</strong><small><i></i>在线 · 已熟悉苏州 26 处出行目的地</small></div></div>
          <button type="button" class="clear-btn" :disabled="sending" @click="clearChat"><el-icon><Delete /></el-icon>清空对话</button>
        </header>

        <div ref="scrollBox" class="chat-scroll" aria-live="polite">
          <div v-if="!messages.some((m) => m.role === 'user')" class="chat-welcome">
          <div class="welcome-line"><span></span><em>可以从下面的例子开始</em><span></span></div>
            <div class="idea-grid">
              <button v-for="idea in starterIdeas" :key="idea.title" type="button" class="idea-card" @click="chooseIdea(idea.text)">
                <span class="idea-glyph">{{ idea.icon }}</span>
                <span class="idea-content"><strong>{{ idea.title }}</strong><small>“{{ idea.text }}”</small></span>
                <el-icon class="idea-arrow"><Promotion /></el-icon>
              </button>
            </div>
          </div>

          <template v-for="msg in messages" :key="msg.id">
            <div v-if="msg.role === 'user'" class="msg-row msg-user">
              <div class="bubble user-bubble">{{ msg.text }}</div>
              <span class="avatar user-avatar">我</span>
            </div>
            <div v-else class="msg-row msg-assistant">
              <span class="avatar bot-avatar"><BrandMark :size="28" /></span>
              <div class="assistant-content">
                <div class="bubble bot-bubble">
                  <div v-if="msg.loading" class="typing"><span></span><span></span><span></span><em>苏停停正在梳理你的需求…</em></div>
                  <template v-else>
                    <p class="reply-text" :class="{ 'reply-error': msg.error }">{{ msg.text }}</p>

                    <template v-if="msg.data?.criteria && !msg.error">
                      <div class="understanding" :class="{ partial: !msg.data.understood }">
                        <div class="understanding-head"><el-icon><Check v-if="msg.data.understood" /><Warning v-else /></el-icon>{{ msg.data.understood ? '我理解到的条件' : '还需要补充一点信息' }}<small v-if="msg.data.criteria.interpretation">「{{ msg.data.criteria.interpretation }}」</small></div>
                        <div v-if="criteriaItems(msg.data.criteria).length" class="criteria-grid">
                          <span v-for="(item, idx) in criteriaItems(msg.data.criteria)" :key="`${item.label}-${idx}`" class="criteria-chip"><em>{{ item.label }}</em>{{ item.value }}</span>
                        </div>
                        <p v-for="(note, idx) in msg.data.criteria.assumptions || []" :key="`a-${idx}`" class="assumption-note"><span>默认假设</span>{{ note }}</p>
                        <p v-for="(need, idx) in msg.data.criteria.unsupportedNeeds || []" :key="`u-${idx}`" class="unsupported-note"><span>暂未支持</span>“{{ need }}”暂时无法作为筛选条件，我不会假装已经满足。</p>
                      </div>
                    </template>

                    <template v-if="msg.data?.recommendation?.recommendations?.length && !msg.error">
                      <div class="reply-plan">
                        <div class="plan-head"><span><i></i>{{ msg.data.recommendation.recommendations.length }} 个合适车位</span><small v-if="msg.data.recommendation.summary">{{ msg.data.recommendation.summary }}</small></div>
                        <div class="reply-rec-list">
                          <div v-for="(item, idx) in msg.data.recommendation.recommendations" :key="item.lot.id" class="reply-rec">
                            <div class="rec-rank">{{ String(idx + 1).padStart(2, '0') }}</div>
                            <div class="rec-main">
                              <div class="rec-title"><strong>{{ item.lot.name }}</strong><span class="rec-match">匹配 {{ item.matchScore }}</span></div>
                              <p class="rec-addr">{{ item.lot.district }} · {{ item.lot.address }}</p>
                              <div class="rec-stats">
                                <span><b>{{ item.forecast.predictedFreeSpaces }}</b> 预计余位</span>
                                <span>约 <b>{{ item.distanceMeters }}</b> 米 / {{ item.walkingMinutes }} 分钟</span>
                                <span>约 <b>{{ money(item.estimatedPrice) }}</b><template v-if="item.dailyCapApplied">（已封顶）</template></span>
                              </div>
                              <div class="rec-reasons"><span v-for="(r, ri) in item.reasons.slice(0, 3)" :key="ri">{{ r }}</span></div>
                            </div>
                            <RouterLink :to="{ path: `/lots/${item.lot.id}`, query: { date: msg.data.recommendation.date, hour: msg.data.recommendation.hour, from: 'assistant' } }" class="rec-go" aria-label="查看停车场详情">详情</RouterLink>
                          </div>
                        </div>
                        <button type="button" class="btn btn-outline btn-sm plan-more" @click="goFinder(msg)"><el-icon><Search /></el-icon>在智慧找位中查看与调整条件</button>
                      </div>
                    </template>

                    <template v-else-if="msg.data?.understood && !msg.error && msg.data?.recommendation">
                      <div class="no-result-tip"><span>这次没有找到同时满足条件的车场。</span><button type="button" class="btn btn-primary btn-sm" @click="goFinder(msg)"><el-icon><Search /></el-icon>去智慧找位调整条件</button></div>
                    </template>
                  </template>
                </div>
              </div>
            </div>
          </template>

          <div v-if="messages.some((m) => m.role === 'user') && !sending" class="followups">
            <span>还可以接着问</span>
            <button v-for="text in followUps" :key="text" type="button" @click="chooseIdea(text)">{{ text }}</button>
          </div>
        </div>

        <form class="chat-composer" @submit.prevent="send()">
          <el-input v-model="input" type="textarea" :autosize="{ minRows: 1, maxRows: 4 }" resize="none" maxlength="300" show-word-limit :disabled="sending" placeholder="例如：明天上午十点去拙政园，想找有充电桩、步行不超过 500 米的车位…" aria-label="和出行助手说话" @keydown.enter.exact.prevent="send()" />
          <button type="submit" class="send-btn" :disabled="sending || !input.trim()" aria-label="发送消息"><el-icon><Promotion /></el-icon><span>发送</span></button>
        </form>
        <p class="composer-hint"><span>Enter 发送 · Shift + Enter 换行</span><span>苏停停依照平台规则与数据回答，不调用生成式大模型，不虚构停车场信息。</span></p>
      </div>

      <aside class="assistant-side">
        <div class="ability-card paper-card">
          <span class="eyebrow">WHAT I CAN HEAR · 听懂你的话</span>
            <h3>助手能识别的条件</h3>
          <div class="ability-list">
            <div v-for="cap in capabilities" :key="cap.label" class="ability-item">
              <span class="ability-icon"><el-icon><component :is="cap.icon" /></el-icon></span>
              <div><strong>{{ cap.label }}</strong><p>{{ cap.text }}</p></div>
            </div>
          </div>
        </div>

        <div class="principle-card">
          <div class="principle-mark">诚</div>
          <div><strong>听不懂，会直接告诉你</strong><p>苏停停采用透明、可追溯的规则解析：能理解的条件会逐项列出，默认假设会明确标注，暂不支持的偏好也会如实说明。余位与费用均来自平台预测与车场登记数据，仅供出行参考。</p></div>
        </div>

        <div class="try-card paper-card">
          <span class="eyebrow">试试这样说</span>
          <button v-for="idea in starterIdeas.slice(0, 3)" :key="`try-${idea.title}`" type="button" class="try-row" @click="chooseIdea(idea.text)"><el-icon><ChatDotRound /></el-icon><span>{{ idea.text }}</span></button>
        </div>
      </aside>
    </section>
  </div>
</template>

<style scoped>
.assistant-page { padding-bottom: 82px; }
.intro-stamp { display: flex; align-items: center; gap: 10px; padding: 9px 14px 9px 10px; background: rgba(253, 245, 247,.1); border: 1px solid rgba(255, 255, 255,.23); border-radius: 13px; color: #fdf5f7; }
.stamp-glyph { width: 36px; height: 36px; border-radius: 9px; border: 1px solid rgba(246, 201, 209,.55); font-family: var(--font-serif); font-size: 20px; font-weight: 700; display: inline-flex; align-items: center; justify-content: center; color: #f6c9d1; transform: rotate(-4deg); }
.intro-stamp > span:last-child { display: flex; flex-direction: column; gap: 3px; }
.intro-stamp strong { font-family: var(--font-serif); font-size: 14px; letter-spacing: .04em; white-space: nowrap; }
.intro-stamp small { color: rgba(253, 245, 247,.63); font-size: 12px; white-space: nowrap; letter-spacing: .03em; }
.assistant-layout { display: grid; grid-template-columns: minmax(0, 1fr) 315px; align-items: start; gap: 23px; padding-top: 34px; }
.chat-shell { border-radius: 23px; display: flex; flex-direction: column; overflow: hidden; min-width: 0; box-shadow: 0 20px 48px -32px rgba(93, 65, 60,.35); border-color: #e2d5d3; }
.chat-head { display: flex; align-items: center; justify-content: space-between; padding: 16px 22px; background: linear-gradient(100deg, #f7eff2, #fdf5f7 62%); border-bottom: 1px solid rgba(219, 205, 202,.7); }
.chat-person { display: flex; align-items: center; gap: 10px; }
.chat-person > div { display: flex; flex-direction: column; gap: 3px; }
.chat-person strong { font-family: var(--font-serif); font-size: 17px; font-weight: 800; color: #7c3048; letter-spacing: .03em; }
.chat-person small { display: flex; align-items: center; gap: 5px; color: var(--ink-3); font-size: 12px; }
.chat-person small i { display: inline-block; width: 5px; height: 5px; border-radius: 50%; background: #d0859c; box-shadow: 0 0 0 3px rgba(208, 133, 156,.12); }
.clear-btn { background: transparent; border: 0; display: inline-flex; align-items: center; gap: 4px; color: var(--ink-3); font-size: 12px; cursor: pointer; padding: 6px 4px; transition: color .2s; font-family: inherit; }
.clear-btn:hover { color: var(--vermilion); }
.clear-btn:disabled { opacity: .45; cursor: not-allowed; }
.chat-scroll { height: 526px; min-height: 360px; overflow-y: auto; padding: 22px 23px 12px; background: #fdf5f7; background-image: radial-gradient(rgba(173, 128, 121,.12) .7px, transparent .7px); background-size: 14px 14px; }
.chat-welcome { margin-bottom: 19px; }
.welcome-line { display: flex; align-items: center; gap: 9px; margin-bottom: 13px; }
.welcome-line span { flex: 1; height: 1px; background: linear-gradient(90deg, transparent, rgba(193, 169, 165,.55)); }
.welcome-line span:last-child { background: linear-gradient(90deg, rgba(193, 169, 165,.55), transparent); }
.welcome-line em { font-style: normal; font-family: var(--font-serif); font-size: 12px; letter-spacing: .1em; color: #956d67; white-space: nowrap; }
.idea-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 9px; }
.idea-card { display: flex; align-items: flex-start; gap: 9px; text-align: left; background: rgba(252, 242, 244,.8); border: 1px solid rgba(220, 202, 200,.8); border-radius: 12px; padding: 11px 10px; cursor: pointer; transition: all .22s; color: var(--ink-2); font-family: inherit; }
.idea-card:hover { border-color: rgba(178, 63, 99,.45); background: #fdf5f7; transform: translateY(-2px); box-shadow: 0 8px 17px -13px rgba(178, 63, 99,.45); }
.idea-glyph { flex-shrink: 0; width: 29px; height: 29px; border-radius: 8px; background: #f8f0f3; color: var(--jade); display: inline-flex; align-items: center; justify-content: center; font-family: var(--font-serif); font-size: 15px; font-weight: 700; }
.idea-card:nth-child(2) .idea-glyph { background: #f9edef; color: var(--vermilion); }
.idea-card:nth-child(3) .idea-glyph { background: #f6e0e4; color: #996159; }
.idea-card:nth-child(4) .idea-glyph { background: #f5e8ea; color: #82615c; }
.idea-content { display: flex; flex-direction: column; gap: 4px; min-width: 0; flex: 1; }
.idea-content strong { font-family: var(--font-serif); font-size: 12.5px; font-weight: 700; letter-spacing: .02em; }
.idea-content small { color: var(--ink-3); font-size: 12px; line-height: 1.75; display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; }
.idea-arrow { color: #b49c98; font-size: 12px; flex-shrink: 0; margin-top: 3px; }
.msg-row { display: flex; align-items: flex-start; gap: 9px; margin-bottom: 18px; }
.msg-user { justify-content: flex-end; }
.avatar { flex-shrink: 0; width: 31px; height: 31px; border-radius: 10px; display: inline-flex; align-items: center; justify-content: center; overflow: hidden; }
.user-avatar { background: linear-gradient(135deg, #c05b7b, #9e3859); color: #f7ecf0; font-family: var(--font-serif); font-size: 13px; font-weight: 700; border-radius: 10px 10px 3px 10px; }
.bot-avatar { width: 34px; height: 34px; background: #f7e3e6; border: 1px solid #eeced3; }
.bubble { padding: 11px 15px; font-size: 13px; line-height: 1.82; border-radius: 15px; max-width: 100%; }
.user-bubble { background: linear-gradient(135deg, #b74468, #a0395a); color: #fdf5f7; border-radius: 15px 15px 3px 15px; max-width: 82%; box-shadow: 0 6px 14px -10px rgba(142, 51, 79,.7); white-space: pre-wrap; overflow-wrap: anywhere; }
.assistant-content { flex: 1; min-width: 0; max-width: calc(100% - 43px); }
.bot-bubble { background: #fbeff1; border: 1px solid #efd1d6; border-radius: 4px 16px 16px 16px; color: var(--ink); padding: 13px 16px; }
.reply-text { margin: 0; white-space: pre-wrap; overflow-wrap: anywhere; }
.reply-error { color: #a34b5c; }
.typing { display: flex; align-items: center; gap: 4px; height: 22px; color: var(--ink-3); }
.typing span { width: 5px; height: 5px; border-radius: 50%; background: var(--jade); opacity: .45; animation: typing 1.2s infinite ease-in-out; }
.typing span:nth-child(2) { animation-delay: .15s; }
.typing span:nth-child(3) { animation-delay: .3s; }
.typing em { margin-left: 6px; font-style: normal; font-size: 12px; }
@keyframes typing { 0%, 60%, 100% { opacity: .3; transform: translateY(0); } 30% { opacity: 1; transform: translateY(-3px); } }
.understanding { background: rgba(249, 241, 244,.65); border: 1px solid rgba(221, 182, 194,.63); border-radius: 10px; padding: 10px 12px; margin-top: 11px; }
.understanding.partial { background: #fcebee; border-color: #e7d0cc; }
.understanding-head { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; font-size: 12px; color: #b8466b; font-weight: 600; letter-spacing: .04em; margin-bottom: 8px; }
.understanding.partial .understanding-head { color: #985348; }
.understanding-head small { font-weight: 400; color: var(--ink-3); margin-left: 5px; letter-spacing: 0; }
.criteria-grid { display: flex; flex-wrap: wrap; gap: 5px; }
.criteria-chip { display: inline-flex; align-items: center; gap: 5px; padding: 3px 7px; border-radius: 6px; background: rgba(253, 245, 247,.8); border: 1px solid rgba(206, 195, 198,.62); font-size: 12px; color: var(--ink); line-height: 1.5; }
.criteria-chip em { font-style: normal; color: var(--ink-3); font-size: 12px; }
.assumption-note, .unsupported-note { margin: 7px 0 0; font-size: 12px; color: var(--ink-3); line-height: 1.7; display: flex; align-items: flex-start; gap: 5px; }
.assumption-note span, .unsupported-note span { flex-shrink: 0; background: rgba(173, 128, 121,.17); color: #8e5a52; border-radius: 4px; padding: 0 4px; font-size: 12px; margin-top: 2px; }
.unsupported-note span { background: rgba(188, 94, 111,.1); color: #a94c5d; }
.reply-plan { margin-top: 13px; }
.plan-head { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 4px 10px; margin-bottom: 7px; }
.plan-head span { font-family: var(--font-serif); font-size: 12px; font-weight: 700; color: var(--ink); display: inline-flex; align-items: center; gap: 5px; }
.plan-head i { width: 4px; height: 12px; border-radius: 2px; background: var(--vermilion); }
.plan-head small { color: var(--ink-3); font-size: 12px; }
.reply-rec-list { display: flex; flex-direction: column; gap: 6px; }
.reply-rec { display: flex; gap: 8px; align-items: flex-start; padding: 9px 8px; border-radius: 10px; border: 1px solid rgba(224, 212, 210,.8); background: #fdf5f7; }
.reply-rec:first-child { border-color: rgba(173, 128, 121,.48); background: linear-gradient(100deg, #fdf5f7, #fdf5f7); }
.rec-rank { font-family: Georgia, serif; font-style: italic; font-size: 15px; color: var(--gold); line-height: 1.5; width: 21px; flex-shrink: 0; }
.reply-rec:first-child .rec-rank { color: var(--vermilion); }
.rec-main { flex: 1; min-width: 0; }
.rec-title { display: flex; flex-wrap: wrap; align-items: center; gap: 5px 8px; }
.rec-title strong { font-family: var(--font-serif); font-size: 13px; font-weight: 800; color: var(--ink); }
.rec-match { font-size: 12px; font-weight: 600; padding: 1px 5px; border-radius: 4px; color: #af3f62; background: rgba(178, 63, 99,.09); white-space: nowrap; }
.rec-addr { margin: 3px 0 6px; color: var(--ink-3); font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.rec-stats { display: flex; flex-wrap: wrap; gap: 3px 9px; font-size: 12px; color: var(--ink-2); }
.rec-stats b { font-family: Georgia, serif; font-size: 14px; font-weight: 700; color: #af3f62; }
.rec-reasons { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 7px; }
.rec-reasons span { font-size: 12px; color: #825f59; background: rgba(173, 128, 121,.08); padding: 2px 5px; border-radius: 4px; line-height: 1.5; }
.rec-go { flex-shrink: 0; font-size: 12px; color: var(--jade); border: 1px solid rgba(178, 63, 99,.25); border-radius: 6px; padding: 4px 7px; margin-top: 2px; transition: all .2s; }
.rec-go:hover { background: var(--jade); color: #fdf5f7; border-color: var(--jade); }
.plan-more { width: 100%; margin-top: 9px; font-size: 12px; padding: 7px; }
.no-result-tip { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px; margin-top: 11px; background: rgba(252, 235, 238,.8); border: 1px solid #e7d0cc; border-radius: 9px; padding: 9px 10px; color: #845852; font-size: 12px; }
.followups { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin: 3px 0 4px 43px; }
.followups > span { font-size: 12px; color: var(--ink-3); margin-right: 2px; }
.followups button { border: 1px solid rgba(192, 171, 177,.8); background: rgba(253, 245, 247,.8); color: var(--ink-2); border-radius: 15px; padding: 4px 9px; font-size: 12px; line-height: 1.5; cursor: pointer; transition: all .2s; font-family: inherit; }
.followups button:hover { border-color: var(--jade); color: var(--jade); background: #fff; }
.chat-composer { display: flex; align-items: flex-end; gap: 9px; padding: 13px 15px 6px; border-top: 1px solid rgba(227, 214, 212,.8); background: #fdf5f7; }
.chat-composer :deep(.el-textarea__inner) { border-radius: 12px; background: #fcf4f5; box-shadow: 0 0 0 1px rgba(216, 199, 196,.85) inset; font-size: 13px; line-height: 1.7; padding: 11px 12px 25px; color: var(--ink); resize: none; }
.chat-composer :deep(.el-textarea__inner:focus) { box-shadow: 0 0 0 1px var(--jade) inset; background: #fdf5f7; }
.chat-composer :deep(.el-input__count) { bottom: 5px; right: 10px; font-size: 12px; background: transparent; color: var(--ink-4); }
.send-btn { display: inline-flex; align-items: center; justify-content: center; gap: 5px; flex-shrink: 0; height: 45px; padding: 0 15px; border: 0; border-radius: 12px; background: linear-gradient(135deg, #bd4b6f, #a03859); color: #fdf5f7; cursor: pointer; font-family: inherit; font-size: 12.5px; font-weight: 600; box-shadow: 0 8px 14px -10px rgba(157, 54, 86,.8); transition: all .2s; }
.send-btn:hover { background: #8e314f; transform: translateY(-1px); }
.send-btn:disabled { opacity: .42; cursor: not-allowed; transform: none; box-shadow: none; }
.send-btn .el-icon { font-size: 16px; }
.composer-hint { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 3px 10px; padding: 0 17px 11px; margin: 0; background: #fdf5f7; color: #a19095; font-size: 12px; line-height: 1.65; }
.assistant-side { display: flex; flex-direction: column; gap: 15px; min-width: 0; }
.ability-card { border-radius: 19px; padding: 21px 20px 17px; background: rgba(253, 245, 247,.8); }
.eyebrow { font-size: 12px; letter-spacing: .11em; color: #9d6c64; font-weight: 600; }
.ability-card h3 { font-family: var(--font-serif); font-size: 19px; font-weight: 800; margin: 5px 0 17px; color: var(--ink); }
.ability-list { display: flex; flex-direction: column; gap: 13px; }
.ability-item { display: flex; align-items: flex-start; gap: 9px; }
.ability-icon { width: 28px; height: 28px; flex-shrink: 0; border-radius: 8px; display: inline-flex; align-items: center; justify-content: center; background: #f9f1f4; color: #bb476c; font-size: 14px; }
.ability-item:nth-child(2) .ability-icon { background: #f8e6e9; color: #9d645b; }
.ability-item:nth-child(3) .ability-icon { background: #f9eff1; color: #b35b6b; }
.ability-item:nth-child(4) .ability-icon { background: #f5e8ea; color: #82615c; }
.ability-item strong { display: block; font-family: var(--font-serif); font-size: 12.5px; color: var(--ink); margin-bottom: 2px; }
.ability-item p { margin: 0; color: var(--ink-3); font-size: 12px; line-height: 1.75; }
.principle-card { display: flex; align-items: flex-start; gap: 10px; padding: 16px 16px 16px 15px; border: 1px solid rgba(184, 150, 145,.45); background: linear-gradient(135deg, #fae6ea, #f6dbe0); border-radius: 15px; position: relative; overflow: hidden; }
.principle-card::after { content: ""; position: absolute; right: -18px; bottom: -30px; width: 80px; height: 80px; border: 12px solid rgba(173, 128, 121,.08); border-radius: 50%; pointer-events: none; }
.principle-mark { flex-shrink: 0; width: 28px; height: 28px; border: 1px solid rgba(165, 105, 95,.52); border-radius: 7px; display: inline-flex; align-items: center; justify-content: center; color: #935d55; font-family: var(--font-serif); font-size: 16px; font-weight: 700; transform: rotate(-4deg); }
.principle-card strong { display: block; font-family: var(--font-serif); font-size: 12.5px; color: #6c443d; margin-bottom: 5px; letter-spacing: .02em; position: relative; z-index: 1; }
.principle-card p { margin: 0; color: #89645f; font-size: 12px; line-height: 1.85; position: relative; z-index: 1; }
.try-card { border-radius: 19px; padding: 18px 19px 12px; background: rgba(253, 245, 247,.76); }
.try-row { display: flex; align-items: flex-start; gap: 7px; width: 100%; padding: 10px 2px; border: 0; border-bottom: 1px dashed rgba(209, 190, 187,.75); background: transparent; cursor: pointer; text-align: left; color: var(--ink-2); font-family: inherit; font-size: 12px; line-height: 1.7; transition: color .2s; }
.try-row:last-child { border-bottom: 0; }
.try-row:hover { color: var(--jade); }
.try-row .el-icon { flex-shrink: 0; font-size: 12px; margin-top: 3px; color: #ac8a85; }
@media (max-width: 1040px) {
  .assistant-layout { grid-template-columns: minmax(0, 1fr) 275px; gap: 17px; }
  .chat-scroll { padding-left: 17px; padding-right: 17px; }
  .ability-card { padding-left: 16px; padding-right: 16px; }
}
@media (max-width: 850px) {
  .assistant-layout { grid-template-columns: 1fr; }
  .assistant-side { display: grid; grid-template-columns: 1fr 1fr; gap: 13px; align-items: start; }
  .try-card { display: none; }
  .principle-card { height: 100%; }
}
@media (max-width: 600px) {
  .assistant-page { padding-bottom: 55px; }
  .assistant-layout { padding-top: 22px; gap: 15px; }
  .chat-head { padding: 13px 14px; }
  .chat-scroll { height: 490px; padding: 16px 11px 9px; }
  .idea-grid { grid-template-columns: 1fr; gap: 7px; }
  .idea-card { padding: 9px; }
  .idea-content small { -webkit-line-clamp: 2; }
  .msg-row { gap: 6px; margin-bottom: 15px; }
  .avatar { width: 27px; height: 27px; border-radius: 8px; }
  .bot-avatar { width: 28px; height: 28px; }
  .bot-avatar :deep(svg) { width: 24px; height: 24px; }
  .assistant-content { max-width: calc(100% - 34px); }
  .bubble { padding: 9px 11px; font-size: 12px; line-height: 1.78; }
  .followups { margin-left: 33px; }
  .followups > span { flex-basis: 100%; }
  .chat-composer { padding: 10px 10px 5px; gap: 6px; }
  .send-btn { padding: 0 11px; height: 43px; }
  .send-btn span { display: none; }
  .send-btn .el-icon { font-size: 19px; }
  .composer-hint { padding: 0 12px 9px; font-size: 12px; }
  .assistant-side { grid-template-columns: 1fr; }
  .principle-card { height: auto; }
}
</style>
