<script setup>
defineProps({
  eyebrow: { type: String, default: '' },
  title: { type: String, required: true },
  description: { type: String, default: '' },
  tone: { type: String, default: 'paper' },
})
</script>

<template>
  <section class="page-intro" :class="`tone-${tone}`">
    <div class="container intro-inner">
      <div class="intro-copy">
        <h1>{{ title }}</h1>
        <p v-if="description">{{ description }}</p>
      </div>
      <div v-if="$slots.default" class="intro-extra"><slot /></div>
    </div>
  </section>
</template>

<style scoped>
.page-intro { position: relative; padding: 30px 0 26px; border-bottom: 1px solid var(--line); }
.page-intro.tone-green { background: #8f3f58; border-bottom: 0; color: #fff; }
.intro-inner { display: flex; align-items: center; justify-content: space-between; gap: 28px; }
.intro-copy h1 { margin-bottom: 8px; font-size: clamp(26px, 3vw, 34px); font-weight: 700; }
.intro-copy p { max-width: 760px; margin: 0; color: var(--ink-3); font-size: 15px; line-height: 1.8; }
.tone-green .intro-copy h1 { color: #fff; }
.tone-green .intro-copy p { color: rgba(255, 250, 251, 0.82); }
.intro-extra { flex-shrink: 0; }
@media (max-width: 760px) {
  .page-intro { padding: 22px 0 20px; }
  .intro-inner { flex-direction: column; align-items: flex-start; gap: 16px; }
  .intro-extra { width: 100%; }
}
</style>
