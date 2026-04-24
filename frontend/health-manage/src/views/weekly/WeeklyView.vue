<template>
  <div class="weekly-view">
    <div class="page-header">
      <h2>一周健康趋势</h2>
      <el-button type="primary" :loading="loading" @click="loadData">刷新数据</el-button>
    </div>

    <!-- 统计摘要 -->
    <el-row :gutter="16" class="summary-row" v-if="chartData">
      <el-col :span="8">
        <div class="summary-card" style="border-color:#f56c6c">
          <div class="sc-label">本周平均心率</div>
          <div class="sc-value" style="color:#f56c6c">{{ chartData.avgHeartRate }} <small>BPM</small></div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="summary-card" style="border-color:#409eff">
          <div class="sc-label">本周平均血氧</div>
          <div class="sc-value" style="color:#409eff">{{ chartData.avgSpo2 }} <small>%</small></div>
        </div>
      </el-col>
      <el-col :span="8">
        <div class="summary-card" style="border-color:#67c23a">
          <div class="sc-label">正常天数</div>
          <div class="sc-value" style="color:#67c23a">{{ chartData.normalDays }} <small>天</small></div>
        </div>
      </el-col>
    </el-row>

    <!-- 心率折线图 -->
    <div class="card chart-card">
      <div class="chart-title">心率趋势（BPM）</div>
      <div ref="hrChartEl" class="chart-box"></div>
    </div>

    <!-- 血氧折线图 -->
    <div class="card chart-card">
      <div class="chart-title">血氧饱和度趋势（%）</div>
      <div ref="spo2ChartEl" class="chart-box"></div>
    </div>

    <!-- 健康状态柱状图 -->
    <div class="card chart-card">
      <div class="chart-title">每日状态分布</div>
      <div ref="statusChartEl" class="chart-box" style="height:200px"></div>
    </div>

    <el-empty v-if="!loading && !chartData" description="暂无本周数据，请先在【实时监测】中上传数据" />
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { getWeeklyChart } from '@/api/health'

const loading       = ref(false)
const chartData     = ref(null)
const hrChartEl     = ref()
const spo2ChartEl   = ref()
const statusChartEl = ref()

let hrChart = null, spo2Chart = null, statusChart = null

async function loadData() {
  loading.value = true
  try {
    const res = await getWeeklyChart()
    chartData.value = res.data
    await nextTick()
    renderCharts(res.data)
  } catch {} finally {
    loading.value = false
  }
}

function renderCharts(data) {
  const { dates, heartRates, spo2List, statusList } = data

  // ===== 心率折线图 =====
  if (!hrChart) hrChart = echarts.init(hrChartEl.value)
  hrChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, top: 30, bottom: 40 },
    xAxis: { type: 'category', data: dates, axisLabel: { color: '#606266' } },
    yAxis: {
      type: 'value', name: 'BPM', min: 40, max: 140,
      splitLine: { lineStyle: { color: '#f0f0f0' } },
      axisLabel: { color: '#606266' }
    },
    series: [{
      name: '心率',
      type: 'line',
      data: heartRates,
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      lineStyle: { color: '#f56c6c', width: 3 },
      itemStyle: { color: '#f56c6c' },
      areaStyle: {
        color: { type: 'linear', x:0,y:0,x2:0,y2:1,
          colorStops: [{ offset:0, color:'rgba(245,108,108,.25)' }, { offset:1, color:'rgba(245,108,108,0)' }] }
      },
      markLine: {
        data: [
          { yAxis: 60,  name:'下限', lineStyle:{ color:'#e6a23c', type:'dashed' } },
          { yAxis: 100, name:'上限', lineStyle:{ color:'#e6a23c', type:'dashed' } }
        ],
        label: { formatter: '{b}: {c}' }
      }
    }]
  })

  // ===== 血氧折线图 =====
  if (!spo2Chart) spo2Chart = echarts.init(spo2ChartEl.value)
  spo2Chart.setOption({
    tooltip: { trigger: 'axis', formatter: params => `${params[0].name}<br/>血氧: ${params[0].value}%` },
    grid: { left: 55, right: 20, top: 30, bottom: 40 },
    xAxis: { type: 'category', data: dates, axisLabel: { color: '#606266' } },
    yAxis: {
      type: 'value', name: '%', min: 88, max: 101,
      splitLine: { lineStyle: { color: '#f0f0f0' } },
      axisLabel: { color: '#606266' }
    },
    series: [{
      name: '血氧',
      type: 'line',
      data: spo2List,
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      lineStyle: { color: '#409eff', width: 3 },
      itemStyle: { color: '#409eff' },
      areaStyle: {
        color: { type: 'linear', x:0,y:0,x2:0,y2:1,
          colorStops: [{ offset:0, color:'rgba(64,158,255,.25)' }, { offset:1, color:'rgba(64,158,255,0)' }] }
      },
      markLine: {
        data: [{ yAxis: 95, name:'警戒线', lineStyle:{ color:'#e6a23c', type:'dashed' } }],
        label: { formatter: '警戒: {c}%' }
      }
    }]
  })

  // ===== 状态柱状图 =====
  const statusCount = { normal: 0, warning: 0, danger: 0 }
  statusList.forEach(s => { if (statusCount[s] !== undefined) statusCount[s]++ })

  if (!statusChart) statusChart = echarts.init(statusChartEl.value)
  statusChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['正常', '异常', '危险'], right: 10 },
    grid: { left: 40, right: 10, top: 40, bottom: 30 },
    xAxis: { type: 'category', data: ['本周统计'] },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name:'正常', type:'bar', data:[statusCount.normal],  itemStyle:{ color:'#67c23a' }, barWidth: 40 },
      { name:'异常', type:'bar', data:[statusCount.warning], itemStyle:{ color:'#e6a23c' }, barWidth: 40 },
      { name:'危险', type:'bar', data:[statusCount.danger],  itemStyle:{ color:'#f56c6c' }, barWidth: 40 }
    ]
  })
}

onMounted(loadData)
onUnmounted(() => {
  hrChart?.dispose(); spo2Chart?.dispose(); statusChart?.dispose()
})
</script>

<style scoped>
.weekly-view { display: flex; flex-direction: column; gap: 16px; }
.page-header {
  display: flex; justify-content: space-between; align-items: center;
}
.page-header h2 { font-size: 18px; font-weight: 700; }

.summary-row { margin: 0; }
.summary-card {
  background: #fff;
  border-radius: 12px;
  padding: 20px;
  border-left: 4px solid;
  box-shadow: 0 2px 8px rgba(0,0,0,.06);
  text-align: center;
}
.sc-label { font-size: 13px; color: #909399; }
.sc-value { font-size: 32px; font-weight: 800; margin-top: 6px; }
.sc-value small { font-size: 14px; font-weight: 400; color: #909399; }

.card { background:#fff; border-radius:12px; padding:20px; box-shadow:0 2px 8px rgba(0,0,0,.06); }
.chart-card { }
.chart-title { font-size: 15px; font-weight: 600; margin-bottom: 12px; }
.chart-box { width: 100%; height: 260px; }
</style>