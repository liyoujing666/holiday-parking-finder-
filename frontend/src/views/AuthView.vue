<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Check, Lock, User } from '@element-plus/icons-vue'
import BrandMark from '@/components/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'

const props = defineProps({ mode: { type: String, default: 'login' } })
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const formRef = ref(null)
const submitting = ref(false)
const isLogin = computed(() => props.mode === 'login')
const redirectQuery = computed(() => (typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/') && !route.query.redirect.startsWith('//') ? route.query.redirect : ''))
const form = reactive({ username: '', nickname: '', password: '', confirmPassword: '' })
const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}
const registerRules = {
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }, { max: 32, message: '昵称不能超过 32 个字符', trigger: 'blur' }],
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }, { pattern: /^[A-Za-z0-9_]{4,20}$/, message: '用户名为 4–20 位字母、数字或下划线', trigger: 'blur' }],
  password: [{ required: true, message: '请设置密码', trigger: 'blur' }, { pattern: /^(?=.*[A-Za-z])(?=.*\d).{6,32}$/, message: '密码需为 6–32 位，且同时包含字母和数字', trigger: 'blur' }],
  confirmPassword: [{ required: true, message: '请再次输入密码', trigger: 'blur' }, { validator: (_rule, value, callback) => value === form.password ? callback() : callback(new Error('两次输入的密码不一致')), trigger: 'blur' }],
}
const rules = computed(() => (isLogin.value ? loginRules : registerRules))
const submitLabel = computed(() => (isLogin.value ? '登 录' : '注册并登录'))

watch(() => props.mode, () => {
  form.password = ''
  form.confirmPassword = ''
  formRef.value?.clearValidate()
})

function fillDemo(role) {
  form.username = role === 'admin' ? 'admin' : 'demo'
  form.password = role === 'admin' ? 'Admin@123' : 'Demo@123'
  formRef.value?.clearValidate()
}

function destinationAfterAuth(user) {
  if (redirectQuery.value) return redirectQuery.value
  return user.role === 'ADMIN' ? '/admin' : '/account'
}

async function submit() {
  if (!formRef.value || submitting.value) return
  try { await formRef.value.validate() } catch { return }
  submitting.value = true
  try {
    const payload = isLogin.value
      ? { username: form.username.trim(), password: form.password }
      : { username: form.username.trim(), nickname: form.nickname.trim(), password: form.password }
    const user = isLogin.value ? await auth.login(payload) : await auth.register(payload)
    ElMessage.success(isLogin.value ? `欢迎回来，${user.nickname || user.username}` : '注册成功，已为你自动登录')
    await router.replace(destinationAfterAuth(user))
  } catch (error) {
    ElMessage.error(error.message || (isLogin.value ? '登录失败，请检查账号与密码' : '注册失败，请稍后重试'))
  } finally { submitting.value = false }
}
</script>

<template>
  <div class="auth-page">
    <section class="auth-art">
      <div class="art-grain"></div>
      <RouterLink to="/" class="art-brand"><BrandMark :size="42" :label="false" /><span><strong>姑苏停</strong><small>苏州节假日智慧停车</small></span></RouterLink>
      <div class="art-copy">
        <span class="art-eyebrow">SUZHOU · HOLIDAY PARKING</span>
        <h1>一城烟水，<br /><em>停在从容处。</em></h1>
        <p>把时间留给园林、街巷与家人，<br />把找车位的琐碎，交给小苏。</p>
      </div>
      <div class="art-scene" aria-hidden="true">
        <div class="scene-moon"></div>
        <svg viewBox="0 0 760 340" preserveAspectRatio="xMidYMax slice">
          <defs>
            <linearGradient id="pagoda" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#cfada7" stop-opacity=".62" /><stop offset="1" stop-color="#cfada7" stop-opacity=".13" /></linearGradient>
            <linearGradient id="water" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#dcbfbb" stop-opacity=".2" /><stop offset="1" stop-color="#dcbfbb" stop-opacity="0" /></linearGradient>
          </defs>
          <path d="M0 264 Q120 230 232 254 T480 250 T760 240 L760 340 L0 340Z" fill="url(#water)" />
          <g fill="url(#pagoda)">
            <path d="M150 252 L150 187 L169 190 L169 252Z" /><path d="M132 190 L159 157 L186 190 L169 183 L149 183Z" />
            <path d="M144 157 L144 111 L160 113 L160 157Z" /><path d="M130 160 L152 131 L174 160 L160 154 L143 154Z" />
            <path d="M147 131 L147 90 L158 92 L158 131Z" /><path d="M137 133 L152 108 L168 133 L158 128 L146 128Z" />
            <path d="M150 109 L152 72 L154 109Z" />
            <path d="M571 251 L571 213 L591 213 L591 251Z" /><path d="M550 216 L580 189 L611 216 L590 208 L571 208Z" />
            <path d="M562 191 L562 160 L579 160 L579 191Z" /><path d="M548 164 L571 141 L594 164 L578 156 L563 156Z" />
            <path d="M570 143 L571 125 L573 143Z" />
          </g>
          <g fill="none" stroke="#d3b4b0" stroke-opacity=".26" stroke-width="1.2">
            <path d="M16 278 Q120 256 246 270 T520 265 T742 260" />
            <path d="M0 298 Q150 274 300 292 T600 284 T760 286" />
            <path d="M72 317 Q220 297 380 311 T720 304" />
            <path d="M224 236 Q360 286 535 236" /><path d="M239 236 Q360 271 519 236" stroke-opacity=".16" />
            <path d="M213 254 Q360 307 548 254" stroke-opacity=".14" />
            <path d="M260 236 Q375 262 508 236" stroke-opacity=".18" />
          </g>
          <g fill="#d3b4b0" fill-opacity=".27"><circle cx="650" cy="70" r="2" /><circle cx="612" cy="111" r="1.3" /><circle cx="694" cy="124" r="1.5" /><circle cx="90" cy="96" r="1.5" /><circle cx="243" cy="76" r="1.2" /></g>
        </svg>
      </div>
      <div class="art-foot"><span></span><p>知休知作 · 从容出行</p></div>
    </section>

    <section class="auth-panel">
      <div class="auth-box">
        <RouterLink to="/" class="panel-back">← 返回首页</RouterLink>
        <div class="panel-heading">
          <span class="panel-seal">{{ isLogin ? '迎' : '新' }}</span>
          <div><span class="eyebrow">{{ isLogin ? 'WELCOME BACK' : 'JOIN GUSU' }}</span><h2>{{ isLogin ? '欢迎回来' : '在这里，安放每一次出发' }}</h2><p>{{ isLogin ? '登录后可收藏常去车场、上报现场余位，并保存你的出行计划。' : '创建属于你的姑苏停账号，让每一次假日出行都更从容。' }}</p></div>
        </div>

        <div class="auth-tabs" role="tablist"><RouterLink :to="{ path: '/login', query: redirectQuery ? { redirect: redirectQuery } : {} }" :class="{ active: isLogin }">登录</RouterLink><RouterLink :to="{ path: '/register', query: redirectQuery ? { redirect: redirectQuery } : {} }" :class="{ active: !isLogin }">注册新账号</RouterLink><i :class="{ right: !isLogin }"></i></div>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" class="auth-form" @submit.prevent="submit">
          <el-form-item v-if="!isLogin" label="怎么称呼你" prop="nickname"><el-input v-model="form.nickname" maxlength="32" size="large" placeholder="一个喜欢的昵称，将显示在个人中心" :prefix-icon="User" autocomplete="nickname" /></el-form-item>
          <el-form-item label="用户名" prop="username"><el-input v-model="form.username" maxlength="20" size="large" placeholder="4–20 位字母、数字或下划线" :prefix-icon="User" :autocomplete="isLogin ? 'username' : 'username'" /></el-form-item>
          <el-form-item label="密码" prop="password"><el-input v-model="form.password" size="large" type="password" show-password maxlength="32" placeholder="请输入密码" :prefix-icon="Lock" :autocomplete="isLogin ? 'current-password' : 'new-password'" @keyup.enter="submit" /></el-form-item>
          <el-form-item v-if="!isLogin" label="确认密码" prop="confirmPassword"><el-input v-model="form.confirmPassword" size="large" type="password" show-password maxlength="32" placeholder="请再次输入密码" :prefix-icon="Lock" autocomplete="new-password" @keyup.enter="submit" /></el-form-item>
          <p v-if="!isLogin" class="password-hint"><span></span>密码长度 6–32 位，需同时包含字母与数字</p>
          <button type="submit" class="submit-btn" :disabled="submitting"><span>{{ submitting ? '请稍候…' : submitLabel }}</span><el-icon v-if="!submitting"><ArrowRight /></el-icon></button>
        </el-form>

        <div v-if="isLogin" class="demo-box">
          <div class="demo-title"><span>演示账号</span><small>点击即可填入，仅供本地课程演示</small></div>
          <div class="demo-rows">
            <button type="button" @click="fillDemo('user')"><span><strong>普通用户</strong><small>收藏 · 上报 · 个人中心</small></span><code>demo / Demo@123</code></button>
            <button type="button" @click="fillDemo('admin')"><span><strong>管理员</strong><small>审核 · 车场与节假日管理</small></span><code>admin / Admin@123</code></button>
          </div>
        </div>

        <p class="auth-switch"><template v-if="isLogin">还没有账号？<RouterLink :to="{ path: '/register', query: redirectQuery ? { redirect: redirectQuery } : {} }">用一分钟注册 <ArrowRight /></RouterLink></template><template v-else>已经有账号了？<RouterLink :to="{ path: '/login', query: redirectQuery ? { redirect: redirectQuery } : {} }">直接登录 <ArrowRight /></RouterLink></template></p>
        <p class="auth-legal"><Check /> 登录或注册即表示你已知晓：余位预测与费用为参考信息，实际以车场现场公示为准。</p>
      </div>
    </section>
  </div>
</template>

<style scoped>
.auth-page { min-height: 100vh; display: grid; grid-template-columns: minmax(390px, 46%) minmax(0, 1fr); background: #faeff1; }
.auth-art { position: relative; min-height: 100vh; overflow: hidden; background: linear-gradient(155deg, #772c44 0%, #8c3450 46%, #a33e5e 100%); color: #fdf5f7; display: flex; flex-direction: column; padding: 36px 44px 29px; isolation: isolate; }
.art-grain { position: absolute; inset: 0; opacity: .18; background-image: radial-gradient(rgba(249, 220, 225,.65) .6px, transparent .6px); background-size: 9px 9px; z-index: -1; }
.auth-art::before { content: ""; position: absolute; width: 430px; height: 430px; border-radius: 50%; border: 1px solid rgba(223, 185, 180,.13); left: -165px; top: -160px; box-shadow: 0 0 0 45px rgba(223, 185, 180,.035), 0 0 0 90px rgba(223, 185, 180,.025); z-index: -1; }
.art-brand { display: inline-flex; align-items: center; gap: 10px; color: #fdf5f7; align-self: flex-start; position: relative; z-index: 3; }
.art-brand > span { display: flex; flex-direction: column; gap: 2px; }
.art-brand strong { font-family: var(--font-serif); font-size: 19px; font-weight: 800; letter-spacing: .08em; }
.art-brand small { font-size: 12px; letter-spacing: .1em; color: rgba(253, 245, 247,.56); }
.art-copy { position: relative; z-index: 2; margin-top: clamp(42px, 10vh, 115px); }
.art-eyebrow { display: inline-block; color: #dcb3ad; font-size: 12px; letter-spacing: .2em; margin-bottom: 17px; }
.art-copy h1 { font-family: var(--font-serif); font-weight: 800; font-size: clamp(38px, 4.5vw, 63px); line-height: 1.28; letter-spacing: .045em; color: #fdf5f7; margin: 0 0 20px; text-shadow: 0 3px 24px rgba(79, 25, 42,.22); }
.art-copy h1 em { font-style: normal; color: #e3bfb9; position: relative; }
.art-copy h1 em::after { content: ""; display: block; position: absolute; width: 42px; height: 3px; background: var(--vermilion); bottom: -4px; left: 6px; border-radius: 2px; opacity: .86; }
.art-copy p { color: rgba(253, 245, 247,.68); font-family: var(--font-serif); font-size: 15px; line-height: 2.1; letter-spacing: .05em; margin: 0; }
.art-scene { position: absolute; bottom: 0; left: 0; right: 0; height: 42vh; min-height: 245px; z-index: 0; pointer-events: none; }
.art-scene svg { width: 100%; height: 100%; display: block; }
.scene-moon { position: absolute; width: 165px; height: 165px; border-radius: 50%; right: 14%; top: -13%; background: radial-gradient(circle at 40% 38%, rgba(248, 211, 217,.28), rgba(221, 180, 174,.1) 63%, rgba(221, 180, 174,.025)); box-shadow: 0 0 70px rgba(226, 180, 173,.115); border: 1px solid rgba(230, 197, 192,.13); }
.art-foot { position: relative; z-index: 2; margin-top: auto; padding-top: 20px; display: flex; align-items: center; gap: 10px; color: rgba(253, 245, 247,.45); }
.art-foot span { width: 24px; height: 1px; background: rgba(223, 185, 180,.52); }
.art-foot p { margin: 0; font-family: var(--font-serif); font-size: 12px; letter-spacing: .16em; }
.auth-panel { display: flex; align-items: center; justify-content: center; padding: 35px 35px; position: relative; overflow: hidden; }
.auth-panel::before { content: ""; position: absolute; right: -100px; top: -90px; width: 320px; height: 320px; border-radius: 50%; border: 48px solid rgba(173, 128, 121,.045); pointer-events: none; }
.auth-panel::after { content: "停"; position: absolute; right: 5%; bottom: -40px; font-family: var(--font-serif); font-weight: 800; font-size: 240px; line-height: 1; color: rgba(178, 63, 99,.026); pointer-events: none; }
.auth-box { width: 100%; max-width: 436px; position: relative; z-index: 1; }
.panel-back { display: inline-block; margin-bottom: 29px; color: var(--ink-3); font-size: 12px; transition: color .2s; }
.panel-back:hover { color: var(--jade); }
.panel-heading { display: flex; align-items: flex-start; gap: 13px; margin-bottom: 23px; }
.panel-seal { flex-shrink: 0; width: 42px; height: 42px; display: inline-flex; align-items: center; justify-content: center; border: 2px solid rgba(188, 94, 111,.7); border-radius: 10px; color: var(--vermilion); font-family: var(--font-serif); font-size: 22px; font-weight: 800; transform: rotate(-4deg); background: rgba(188, 94, 111,.04); box-shadow: 2px 2px 0 rgba(188, 94, 111,.11); margin-top: 3px; }
.eyebrow { color: #a16d66; font-size: 12px; letter-spacing: .17em; font-weight: 600; }
.panel-heading h2 { font-family: var(--font-serif); font-size: clamp(26px, 2.55vw, 33px); font-weight: 800; color: var(--ink); margin: 5px 0 9px; line-height: 1.35; letter-spacing: .025em; }
.panel-heading p { margin: 0; color: var(--ink-3); font-size: 12px; line-height: 1.85; }
.auth-tabs { display: flex; position: relative; border-bottom: 1px solid var(--line); margin-bottom: 20px; gap: 25px; }
.auth-tabs a { padding: 10px 1px 11px; font-family: var(--font-serif); font-weight: 700; font-size: 14px; color: var(--ink-3); transition: color .2s; position: relative; z-index: 1; }
.auth-tabs a.active { color: var(--jade); }
.auth-tabs i { position: absolute; bottom: -1px; left: 0; width: 31px; height: 2.5px; background: var(--jade); border-radius: 2px; transition: transform .27s ease; }
.auth-tabs i.right { transform: translateX(85px); width: 80px; }
.auth-form :deep(.el-form-item) { margin-bottom: 14px; }
.auth-form :deep(.el-form-item__label) { color: var(--ink-2); font-size: 12px; font-weight: 600; padding-bottom: 5px; height: auto; line-height: 1.5; }
.auth-form :deep(.el-input__wrapper) { background: rgba(253, 245, 247,.7); border-radius: 10px; box-shadow: 0 0 0 1px #ddcfcd inset; padding: 1px 13px; transition: all .2s; }
.auth-form :deep(.el-input__wrapper.is-focus) { box-shadow: 0 0 0 1.5px var(--jade) inset, 0 5px 15px -10px rgba(178, 63, 99,.35); background: #fdf5f7; }
.auth-form :deep(.el-input__inner) { font-size: 13px; color: var(--ink); }
.auth-form :deep(.el-input__prefix) { color: #ab969b; }
.auth-form :deep(.el-form-item__error) { font-size: 12px; padding-top: 3px; }
.password-hint { display: flex; align-items: center; gap: 5px; color: var(--ink-3); font-size: 12px; margin: -2px 0 14px; }
.password-hint span { width: 4px; height: 4px; border-radius: 50%; background: var(--gold); }
.submit-btn { display: flex; align-items: center; justify-content: center; gap: 7px; position: relative; width: 100%; height: 46px; margin-top: 4px; border: 0; border-radius: 11px; background: linear-gradient(110deg, #a73c5e, #c2587a); color: #fdf5f7; font-family: var(--font-serif); font-weight: 700; font-size: 15px; letter-spacing: .12em; cursor: pointer; box-shadow: 0 11px 22px -13px rgba(155, 52, 85,.75); transition: all .25s; overflow: hidden; }
.submit-btn::before { content: ""; position: absolute; top: 0; left: -60%; width: 40%; height: 100%; transform: skewX(-22deg); background: linear-gradient(90deg, transparent, rgba(255, 255, 255,.15), transparent); transition: left .45s; }
.submit-btn:hover { background: linear-gradient(110deg, #943453, #b84368); transform: translateY(-1px); box-shadow: 0 14px 23px -12px rgba(155, 52, 85,.8); }
.submit-btn:hover::before { left: 130%; }
.submit-btn:disabled { opacity: .75; cursor: wait; transform: none; }
.submit-btn .el-icon { font-size: 14px; }
.demo-box { margin-top: 19px; padding: 12px 13px 9px; background: rgba(252, 240, 242,.82); border: 1px dashed rgba(185, 154, 149,.68); border-radius: 11px; }
.demo-title { display: flex; align-items: baseline; gap: 8px; margin-bottom: 5px; }
.demo-title span { color: #8c5b53; font-family: var(--font-serif); font-size: 12px; font-weight: 700; }
.demo-title small { color: var(--ink-4); font-size: 12px; }
.demo-rows { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.demo-rows button { display: flex; flex-direction: column; align-items: flex-start; gap: 4px; padding: 8px 9px; border-radius: 8px; border: 1px solid rgba(213, 193, 190,.72); background: rgba(253, 245, 247,.7); cursor: pointer; text-align: left; transition: all .2s; font-family: inherit; min-width: 0; }
.demo-rows button:hover { border-color: var(--jade); background: #fdf5f7; transform: translateY(-1px); }
.demo-rows button > span { display: flex; flex-direction: column; gap: 1px; }
.demo-rows strong { font-family: var(--font-serif); font-size: 12px; font-weight: 700; color: var(--ink); }
.demo-rows small { color: var(--ink-4); font-size: 12px; white-space: nowrap; }
.demo-rows code { font-family: Consolas, monospace; font-size: 12px; color: #b75675; background: rgba(178, 63, 99,.065); padding: 1px 4px; border-radius: 3px; white-space: nowrap; }
.auth-switch { text-align: center; margin: 19px 0 0; color: var(--ink-3); font-size: 12px; }
.auth-switch a { display: inline-flex; align-items: center; gap: 2px; color: var(--jade); font-weight: 600; margin-left: 4px; transition: gap .2s; }
.auth-switch a:hover { gap: 6px; color: #8d314e; }
.auth-switch a svg { width: 10px; height: 10px; }
.auth-legal { display: flex; align-items: flex-start; justify-content: center; gap: 4px; color: var(--ink-4); font-size: 12px; line-height: 1.7; margin: 14px 0 0; text-align: center; }
.auth-legal svg { flex-shrink: 0; width: 11px; height: 11px; color: #9d8289; margin-top: 2px; }
@media (max-width: 940px) {
  .auth-page { grid-template-columns: minmax(310px, 38%) minmax(0, 1fr); }
  .auth-art { padding: 27px 28px 23px; }
  .art-copy h1 { font-size: 39px; }
  .art-copy p { font-size: 13px; }
  .auth-panel { padding: 30px 27px; }
  .art-copy { margin-top: 62px; }
}
@media (max-width: 720px) {
  .auth-page { display: block; background: linear-gradient(180deg, #87324d 0, #993a58 170px, #faeff1 170px); }
  .auth-art { min-height: 0; height: 170px; padding: 22px 22px 0; background: linear-gradient(155deg, #772c44, #a33e5e); }
  .art-grain { display: none; }
  .art-copy { margin-top: 19px; }
  .art-copy h1 { font-size: 26px; margin-bottom: 0; line-height: 1.3; }
  .art-copy h1 br { display: none; }
  .art-copy h1 em::after { display: none; }
  .art-copy p, .art-eyebrow, .art-foot, .art-scene { display: none; }
  .art-brand strong { font-size: 17px; }
  .art-brand small { font-size: 12px; }
  .auth-panel { padding: 23px 22px 31px; align-items: flex-start; }
  .panel-back { display: none; }
  .panel-heading { margin-bottom: 18px; gap: 10px; }
  .panel-seal { width: 35px; height: 35px; font-size: 19px; }
  .panel-heading h2 { font-size: 24px; margin-top: 4px; }
  .panel-heading p { font-size: 12px; }
  .auth-tabs { margin-bottom: 16px; }
  .demo-rows { grid-template-columns: 1fr; }
  .demo-rows button { flex-direction: row; align-items: center; justify-content: space-between; }
  .demo-rows button > span { flex-direction: row; align-items: baseline; gap: 6px; }
  .auth-form :deep(.el-form-item) { margin-bottom: 12px; }
}
@media (min-width: 721px) and (min-height: 850px) {
  .art-copy { margin-top: 135px; }
}
</style>
