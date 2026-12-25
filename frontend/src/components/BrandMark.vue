<script setup>
defineProps({
  light: { type: Boolean, default: false },
  label: { type: Boolean, default: true },
  size: { type: Number, default: 38 },
})
</script>

<template>
  <span class="brand-mark" :class="{ light, 'no-label': !label }">
    <svg :width="size" :height="size" viewBox="0 0 64 64" aria-hidden="true" class="brand-emblem">
      <rect width="64" height="64" rx="15" fill="currentColor" />
      <path d="M9 47c9-6 15 6 24 0s11-6 22-2v11H9z" fill="#fff" opacity=".13" />
      <path d="M32 11c-10 0-17 7-17 16.5C15 39 32 52 32 52s17-13 17-24.5C49 18 42 11 32 11z" fill="none" stroke="#fffafb" stroke-width="3" />
      <path d="M25.5 39V24.5H33c4.9 0 8 2.8 8 6.8s-3.1 6.8-8 6.8h-3.2" fill="none" stroke="#fffafb" stroke-width="3.4" stroke-linecap="round" stroke-linejoin="round" />
    </svg>
    <span v-if="label" class="brand-words"><strong>姑苏停</strong></span>
  </span>
</template>

<style scoped>
.brand-mark { display: inline-flex; align-items: center; gap: 10px; color: var(--jade); }
.brand-emblem { flex-shrink: 0; }
.brand-words { display: flex; align-items: center; line-height: 1; }
.brand-words strong { font-family: var(--font-sans); font-size: 23px; letter-spacing: 0.04em; color: var(--ink); font-weight: 800; }
.brand-mark.light .brand-emblem { color: #a84a66; }
.brand-mark.light .brand-words strong { color: var(--ink); }
.brand-mark.no-label .brand-words { display: none; }
</style>
