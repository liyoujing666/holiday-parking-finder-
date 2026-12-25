<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import suzhouDistricts from '@/assets/suzhou-districts.json'

const props = defineProps({
  lots: { type: Array, default: () => [] },
  selectedId: { type: [Number, String], default: null },
  height: { type: String, default: '600px' },
})
const emit = defineEmits(['select-lot'])
const el = ref(null)
let chart = null
let observer = null
let registered = false

function colorOf(lot) {
  const ratio = lot.totalSpaces ? lot.freeSpaces / lot.totalSpaces : 0
  if (ratio >= 0.4) return '#b23f63'
  if (ratio >= 0.2) return '#ad8079'
  return '#bc5e6f'
}

function buildOption() {
  const selected = Number(props.selectedId)
  const points = props.lots.map((lot) => {
    const isSelected = Number(lot.id) === selected
    return {
      name: lot.name,
      value: [Number(lot.longitude), Number(lot.latitude), lot.freeSpaces, lot.totalSpaces],
      lot,
      symbolSize: isSelected ? 24 : 8 + Math.max(0, Math.min(10, ((lot.freeSpaces || 0) / Math.max(1, lot.totalSpaces)) * 11)),
      itemStyle: {
        color: isSelected ? '#bc5e6f' : colorOf(lot),
        borderColor: '#fdf5f7',
        borderWidth: isSelected ? 3 : 1.6,
        shadowBlur: isSelected ? 18 : 6,
        shadowColor: isSelected ? 'rgba(188, 94, 111, 0.55)' : 'rgba(57, 35, 44, 0.25)',
      },
      z: isSelected ? 10 : 3,
    }
  })

  return {
    animationDuration: 700,
    aria: { enabled: true, description: '苏州市各区县停车场分布示意图' },
    tooltip: {
      trigger: 'item',
      confine: true,
      backgroundColor: 'rgba(57, 35, 44, 0.95)',
      borderWidth: 0,
      padding: [12, 15],
      textStyle: { color: '#fdf5f7', fontSize: 12.5 },
      formatter(params) {
        if (params.seriesType === 'scatter') {
          const lot = params.data.lot
          return `<div style="font-family:serif;font-size:15px;margin-bottom:5px;color:#cba099">${lot.name}</div>
            <div style="opacity:.85">${lot.district} · ${lot.address}</div>
            <div style="margin-top:7px">实时余位 <b style="font-size:17px">${lot.freeSpaces}</b> / ${lot.totalSpaces} 个</div>
            <div style="opacity:.75">参考价 ¥${Number(lot.pricePerHour)} / 小时</div>
            <div style="margin-top:8px;color:#dba0b3">点击查看详情与 24 小时余位预测 →</div>`
        }
        return `<div style="font-family:serif;font-size:15px;color:#cba099">${params.name || '苏州市'}</div>`
      },
    },
    geo: {
      map: 'suzhou-districts',
      roam: true,
      zoom: 1.14,
      scaleLimit: { min: 0.85, max: 4 },
      label: { show: true, color: '#645a5c', fontSize: 12, fontFamily: 'Songti SC, SimSun, serif' },
      itemStyle: { areaColor: '#f0d3d8', borderColor: '#b69e9a', borderWidth: 1.1, shadowBlur: 18, shadowColor: 'rgba(107, 70, 64, 0.08)', shadowOffsetY: 8 },
      emphasis: { label: { color: '#39232c', fontSize: 12 }, itemStyle: { areaColor: '#e0cdca', borderColor: '#ad8079', borderWidth: 1.5 }, scale: false },
      select: { disabled: true },
    },
    series: [
      {
        name: '停车场',
        type: 'scatter',
        coordinateSystem: 'geo',
        data: points,
        progressive: 0,
        emphasis: { scale: 1.45, itemStyle: { borderColor: '#fdf5f7', borderWidth: 2.5 } },
      },
    ],
  }
}

function render() {
  if (!el.value) return
  if (!registered) { echarts.registerMap('suzhou-districts', suzhouDistricts); registered = true }
  if (!chart) {
    chart = echarts.init(el.value, null, { renderer: 'canvas' })
    chart.on('click', (params) => {
      if (params.seriesType === 'scatter' && params.data?.lot) emit('select-lot', params.data.lot)
    })
  }
  chart.setOption(buildOption(), true)
}

onMounted(async () => {
  await nextTick()
  render()
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(el.value)
})
watch(() => [props.lots, props.selectedId], () => nextTick(render), { deep: true })
onBeforeUnmount(() => { observer?.disconnect(); chart?.dispose(); chart = null })
</script>

<template>
  <div ref="el" class="map-chart" :style="{ height }" role="img" aria-label="苏州停车场分布地图"></div>
</template>

<style scoped>
.map-chart { width: 100%; background: radial-gradient(circle at 45% 42%, rgba(253, 245, 247,.72), rgba(248, 229, 232,.32) 68%); border-radius: 18px; }
</style>
