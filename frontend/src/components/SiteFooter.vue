<script setup>
import BrandMark from './BrandMark.vue'
</script>

<template>
  <footer class="site-footer">
    <div class="container footer-top">
      <div class="footer-brand">
        <BrandMark :size="34" />
        <p>苏州节假日停车查询与余位预测。系统为课程演示，车场、余位与预测为模拟数据，实际以现场公示为准；节假日以官方通知为准。</p>
        <div class="tech-line">Spring Boot · Spring MVC · MyBatis · MySQL · Vue 3</div>
      </div>
      <div class="footer-col">
        <h4>停车服务</h4>
        <div class="footer-links"><RouterLink to="/finder">智慧找位</RouterLink><RouterLink to="/calendar">节假日日历</RouterLink><RouterLink to="/assistant">出行助手</RouterLink><RouterLink to="/map">停车地图</RouterLink></div>
      </div>
      <div class="footer-col">
        <h4>个人空间</h4>
        <div class="footer-links"><RouterLink to="/account">个人中心</RouterLink><RouterLink to="/account?tab=favorites">我的收藏</RouterLink><RouterLink to="/account?tab=reports">余位上报</RouterLink><RouterLink to="/login">登录 / 注册</RouterLink></div>
      </div>
    </div>
    <div class="container footer-bottom"><span>© 2026 姑苏停 · 苏州节假日智慧停车查询系统</span><span>数据仅供参考，出行请以现场为准</span></div>
  </footer>
</template>

<style scoped>
.site-footer { margin-top: auto; background: #f4e4e8; border-top: 1px solid var(--line); color: var(--ink-3); }
.footer-top { display: grid; grid-template-columns: 1.8fr 0.8fr 0.8fr; gap: 44px; padding-top: 36px; padding-bottom: 28px; }
.footer-brand p { max-width: 520px; margin: 12px 0 8px; color: var(--ink-3); font-size: 13px; line-height: 1.8; }
.tech-line { color: var(--ink-4); font-size: 12px; }
.footer-col h4 { margin-bottom: 12px; color: var(--ink); font-family: var(--font-sans); font-size: 14px; font-weight: 700; }
.footer-links { display: flex; flex-direction: column; gap: 8px; }
.footer-col a { width: fit-content; color: var(--ink-2); font-size: 14px; transition: color 0.18s; }
.footer-col a:hover { color: var(--jade-deep); }
.footer-bottom { display: flex; justify-content: space-between; gap: 16px; padding-top: 16px; padding-bottom: 20px; border-top: 1px solid var(--line); color: var(--ink-4); font-size: 12.5px; }
@media (max-width: 760px) { .footer-top { grid-template-columns: 1fr 1fr; gap: 24px; padding-top: 28px; } .footer-brand { grid-column: 1 / -1; } .footer-bottom { flex-direction: column; gap: 6px; } }
</style>
