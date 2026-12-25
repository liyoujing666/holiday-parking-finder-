<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  forecasts: { type: Array, default: () => [] },
  total: { type: Number, default: 0 },
  highlightHour: { type: Number, default: -1 },
})
const el = ref(null)
let chart = null
let observer = null

function buildOption() {
  const data = props.forecasts || []
  const hours = data.map((d) => `${String(d.hour).padStart(2, '0')}:00`)
  const predicted = data.map((d) => d.predictedFreeSpaces)
  const low = data.map((d) => d.freeRangeLow)
  const delta = data.map((d) => Math.max(0, d.freeRangeHigh - d.freeRangeLow))
  const highlight = props.highlightHour

  return {
    animationDuration: 650,
    animationEasing: 'cubicOut',
    aria: { enabled: true, description: '未来 24 小时预计剩余车位曲线及预测区间' },
    grid: { left: 46, right: 24, top: 32, bottom: 34 },
    tooltip: {
      trigger: 'axis',
      backgroundColor: 'rgba(57, 35, 44, 0.94)',
      borderWidth: 0,
      padding: [12, 15],
      textStyle: { color: '#fdf5f7', fontSize: 12.5, fontFamily: 'Microsoft YaHei, sans-serif' },
      axisPointer: { type: 'line', lineStyle: { color: '#ad8079', type: 'dashed' } },
      formatter(params) {
        const idx = params[0]?.dataIndex
        const d = data[idx]
        if (!d) return ''
        return [
          `<div style="font-family:Georgia,serif;font-size:15px;color:#cba099;margin-bottom:6px">${String(d.hour).padStart(2, '0')}:00 – ${String((d.hour + 1) % 24).padStart(2, '0')}:00</div>`,
          `<div style="margin-bottom:3px">预计余位 <b style="font-size:18px;color:#fdf5f7">${d.predictedFreeSpaces}</b> 个</div>`,
          `<div style="opacity:.72;margin-bottom:3px">可能区间 ${d.freeRangeLow} – ${d.freeRangeHigh} 个</div>`,
          `<div style="opacity:.72;margin-bottom:5px">预测置信度 ${(d.confidence * 100).toFixed(0)}%</div>`,
          d.open ? '<div style="color:#dba0b3">● 该时段正常开放</div>' : '<div style="color:#e8b3bd">● 该时段未开放，数值仅供趋势参考</div>',
        ].join('')
      },
    },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: hours,
      axisLine: { lineStyle: { color: '#dbcfcd' } },
      axisTick: { show: false },
      axisLabel: { color: '#877a7d', fontSize: 12, interval: 2, margin: 12 },
    },
    yAxis: {
      type: 'value',
      min: 0,
      max: Math.max(Number(props.total) || 0, ...(data.map((d) => d.freeRangeHigh) || [0])) || 'auto',
      splitNumber: 4,
      axisLabel: { color: '#877a7d', fontSize: 12 },
      splitLine: { lineStyle: { color: '#f2dcdf', type: 'dashed' } },
    },
    series: [
      {
        name: '区间下沿', type: 'line', stack: 'confidence', data: low, symbol: 'none', silent: true,
        lineStyle: { opacity: 0 }, areaStyle: { opacity: 0 }, tooltip: { show: false }, emphasis: { disabled: true },
      },
      {
        name: '预测区间', type: 'line', stack: 'confidence', data: delta, symbol: 'none', silent: true,
        lineStyle: { opacity: 0 }, areaStyle: { color: 'rgba(178, 63, 99, 0.13)' }, tooltip: { show: false }, emphasis: { disabled: true },
      },
      {
        name: '预计余位',
        type: 'line',
        smooth: 0.32,
        data: predicted,
        symbol: 'circle',
        symbolSize: 6,
        showSymbol: false,
        lineStyle: { color: '#b23f63', width: 3, cap: 'round' },
        itemStyle: { color: '#b23f63', borderColor: '#fdf5f7', borderWidth: 2 },
        emphasis: { focus: 'series', scale: 1.5 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(178, 63, 99, 0.24)' },
            { offset: 0.7, color: 'rgba(178, 63, 99, 0.04)' },
            { offset: 1, color: 'rgba(178, 63, 99, 0)' },
          ]),
        },
        markLine: highlight >= 0 ? {
          silent: true,
          symbol: 'none',
          lineStyle: { color: '#bc5e6f', type: 'dashed', width: 1.2 },
          label: { show: true, formatter: `计划到达 ${String(highlight).padStart(2, '0')}:00`, color: '#a84356', fontSize: 12, position: 'insideEndTop' },
          data: [{ xAxis: `${String(highlight).padStart(2, '0')}:00` }],
        } : undefined,
      },
    ],
  }
}

function render() {
  if (!el.value) return
  if (!chart) chart = echarts.init(el.value, null, { renderer: 'canvas' })
  chart.setOption(buildOption(), true)
}

onMounted(async () => {
  await nextTick()
  render()
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(el.value)
})
watch(() => [props.forecasts, props.total, props.highlightHour], () => nextTick(render), { deep: true })
onBeforeUnmount(() => { observer?.disconnect(); chart?.dispose(); chart = null })
</script>

<template>
  <div ref="el" class="forecast-chart" role="img" aria-label="24 小时预计余位走势图"></div>
</template>

<style scoped>
.forecast-chart { width: 100%; height: 310px; }
</style>
