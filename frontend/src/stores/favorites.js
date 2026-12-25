import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as api from '@/api'

export const useFavoritesStore = defineStore('favorites', () => {
  const items = ref([])
  const loaded = ref(false)
  const loading = ref(false)
  const ids = computed(() => new Set(items.value.map((item) => item.lot.id)))

  async function fetch(force = false) {
    if (loading.value) return items.value
    if (loaded.value && !force) return items.value
    loading.value = true
    try {
      items.value = await api.getFavorites()
      loaded.value = true
      return items.value
    } finally {
      loading.value = false
    }
  }

  function has(lotId) {
    return ids.value.has(Number(lotId))
  }

  async function toggle(lotId) {
    if (has(lotId)) await api.removeFavorite(lotId)
    else await api.addFavorite(lotId)
    await fetch(true)
    return has(lotId)
  }

  function clear() {
    items.value = []
    loaded.value = false
  }

  return { items, loaded, loading, has, fetch, toggle, clear }
})
