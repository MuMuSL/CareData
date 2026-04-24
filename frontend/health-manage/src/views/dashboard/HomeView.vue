<template>
  <div class="home-view">
    <!-- 顶部欢迎 -->
    <div class="welcome-banner">
      <div>
        <h2>你好，{{ userStore.nickname || userStore.username }} 👋</h2>
        <p>{{ today }} · 实时掌握您的健康状态</p>
      </div>
      <el-button type="primary" @click="$router.push('/monitor')">开始监测</el-button>
    </div>

    <!-- 四格统计卡 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :span="6" v-for="item in statCards" :key="item.label">
        <div class="stat-card" :style="{ borderTop: `4px solid ${item.color}` }">
          <div class="stat-icon" :style="{ color: item.color }">
            <el-icon :size="32"><component :is="item.icon" /></el-icon>
          </div>
          <div class="stat-info">
            <div class="stat-value">{{ item.value }}</div>
            <div class="stat-label">{{ item.label }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 健康仪表盘 + 最新报告 + 最近记录 -->
    <el-row :gutter="16" style="margin-top:16px">
      <!-- 健康评分仪表盘 -->
      <el-col :span="8">
        <div class="card gauge-card">
          <div class="card-header">
            <span>健康评分</span>
            <el-button link type="primary" @click="$router.push('/report')">查看报告</el-button>
          </div>
          <div ref="gaugeRef" class="gauge-chart"></div>
          <div v-if="latestReport" class="gauge-level" :style="{ color: scoreColor }">
            {{ levelText[latestReport.healthLevel] }}
          </div>
        </div>
      </el-col>

      <!-- 最新报告 -->
      <el-col :span="8">
        <div class="card">
          <div class="card-header">
            <span>最新健康报告</span>
            <el-button link type="primary" @click="$router.push('/report')">详情</el-button>
          </div>
          <div v-if="latestReport" class="report-summary">
            <div class="summary-item">
              <div class="summary-label">平均心率</div>
              <div class="summary-value" style="color:#f56c6c">{{ latestReport.avgHeartRate }} <small>BPM</small></div>
            </div>
            <div class="summary-item">
              <div class="summary-label">平均血氧</div>
              <div class="summary-value" style="color:#409eff">{{ latestReport.avgSpo2 }} <small>%</small></div>
            </div>
            <div class="summary-item">
              <div class="summary-label">心率范围</div>
              <div class="summary-value">{{ latestReport.minHeartRate }}~{{ latestReport.maxHeartRate }}</div>
            </div>
            <div class="summary-item">
              <div class="summary-label">血氧范围</div>
              <div class="summary-value">{{ latestReport.minSpo2 }}~{{ latestReport.maxSpo2 }}%</div>
            </div>
            <div v-if="latestReport.suggestions" class="suggestion-preview">
              <p class="sp-label">健康建议</p>
              <p class="sp-text">{{ latestReport.suggestions.slice(0, 80) }}{{ latestReport.suggestions.length > 80 ? '...' : '' }}</p>
            </div>
          </div>
          <el-empty v-else description="暂无报告" :image-size="60" />
        </div>
      </el-col>

      <!-- 最近记录 -->
      <el-col :span="8">
        <div class="card">
          <div class="card-header">
            <span>最近监测记录</span>
            <el-button link type="primary" @click="$router.push('/monitor')">上传数据</el-button>
          </div>
          <el-table :data="recentRecords" size="small" max-height="280">
            <el-table-column label="时间" width="100">
              <template #default="{ row }">{{ formatTime(row.recordTime) }}</template>
            </el-table-column>
            <el-table-column label="心率" width="75">
              <template #default="{ row }">{{ row.heartRate }}</template>
            </el-table-column>
            <el-table-column label="血氧" width="65">
              <template #default="{ row }">{{ row.spo2 }}%</template>
            </el-table-column>
            <el-table-column label="状态">
              <template #default="{ row }">
                <el-tag :type="statusType[row.status]" size="small">{{ statusLabel[row.status] }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import { useUserStore } from '@/stores/user'
import { getLatestReport, getRecords } from '@/api/health'
import { getUnread } from '@/api/alert'

const userStore    = ref(useUserStore())
const latestReport = ref(null)
const recentRecords = ref([])
const unreadCount  = ref(0)
const gaugeRef     = ref(null)

const today = new Date().toLocaleDateString('zh-CN', { year:'numeric', month:'long', day:'numeric', weekday:'long' })

const levelText = { excellent:'极佳', good:'良好', fair:'一般', poor:'较差' }
const statusType  = { normal:'success', warning:'warning', danger:'danger' }
const statusLabel = { normal:'正常', warning:'异常', danger:'危险' }

const scoreColor = computed(() => {
  const s = latestReport.value?.healthScore || 0
  if (s >= 90) return '#67c23a'
  if (s >= 75) return '#409eff'
  if (s >= 60) return '#e6a23c'
  return '#f56c6c'
})

const statCards = computed(() => [
  { label: '平均心率', value: latestReport.value ? `${latestReport.value.avgHeartRate} BPM` : '--', color: '#f56c6c', icon: 'Heart' },
  { label: '平均血氧', value: latestReport.value ? `${latestReport.value.avgSpo2}%` : '--', color: '#409eff', icon: 'Cloudy' },
  { label: '健康评分', value: latestReport.value ? `${latestReport.value.healthScore}分` : '--', color: '#67c23a', icon: 'Trophy' },
  { label: '未读预警', value: unreadCount.value + '条', color: '#e6a23c', icon: 'Bell' }
])

function formatTime(t) {
  if (!t) return '--'
  return new Date(t).toLocaleString('zh-CN', { month:'2-digit', day:'2-digit', hour:'2-digit', minute:'2-digit' })
}

function initGauge(score) {
  if (!gaugeRef.value) return
  const chart = echarts.init(gaugeRef.value)
  const color = score >= 90 ? '#67c23a' : score >= 75 ? '#409eff' : score >= 60 ? '#e6a23c' : '#f56c6c'
  chart.setOption({
    series: [{
      type: 'gauge',
      startAngle: 200,
      endAngle: -20,
      min: 0,
      max: 100,
      radius: '90%',
      progress: { show: true, width: 14, roundCap: true, itemStyle: { color } },
      pointer: { show: false },
      axisLine: { lineStyle: { width: 14, color: [[1, '#e8e8e8']] } },
      axisTick: { show: false },
      splitLine: { show: false },
      axisLabel: { show: false },
      detail: { valueAnimation: true, fontSize: 36, fontWeight: 800, offsetCenter: [0, '0%'], color },
      data: [{ value: score }]
    }]
  })
  window.addEventListener('resize', () => chart.resize())
}

onMounted(async () => {
  try { const res = await getLatestReport(); latestReport.value = res.data } catch {}
  try { const res = await getRecords(8);     recentRecords.value = res.data } catch {}
  try { const res = await getUnread();       unreadCount.value  = res.data?.length || 0 } catch {}
  nextTick(() => initGauge(latestReport.value?.healthScore || 0))
})
</script>

<style scoped>
.home-view { display: flex; flex-direction: column; gap: 16px; }

.welcome-banner {
  background: linear-gradient(135deg, #1a73e8, #0d47a1);
  color: #fff;
  border-radius: 12px;
  padding: 24px 28px;
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.welcome-banner h2 { font-size: 20px; font-weight: 700; }
.welcome-banner p  { font-size: 13px; opacity: .85; margin-top: 4px; }

.stat-row { margin-top: 0; }
.stat-card {
  background: #fff;
  border-radius: 12px;
  padding: 20px;
  display: flex;
  align-items: center;
  gap: 16px;
  box-shadow: 0 2px 8px rgba(0,0,0,.06);
}
.stat-value { font-size: 24px; font-weight: 700; }
.stat-label { font-size: 13px; color: #909399; margin-top: 4px; }

.card {
  background: #fff;
  border-radius: 12px;
  padding: 20px;
  box-shadow: 0 2px 8px rgba(0,0,0,.06);
  height: 100%;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid #f0f0f0;
}

/* 仪表盘 */
.gauge-card { text-align: center; }
.gauge-chart { width: 100%; height: 220px; }
.gauge-level { font-size: 18px; font-weight: 700; margin-top: -10px; }

/* 报告摘要 */
.report-summary { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.summary-item { text-align: center; padding: 8px; background: #f8f9fa; border-radius: 8px; }
.summary-label { font-size: 12px; color: #909399; }
.summary-value { font-size: 22px; font-weight: 700; margin-top: 4px; }
.summary-value small { font-size: 12px; font-weight: 400; color: #909399; }
.suggestion-preview { grid-column: 1 / -1; text-align: left; padding: 10px; background: #f0f7ff; border-radius: 8px; }
.sp-label { font-size: 12px; color: #409eff; font-weight: 600; margin-bottom: 4px; }
.sp-text { font-size: 12px; color: #606266; line-height: 1.6; }
</style>