<template>
  <div class="report-view">
    <div class="page-header">
      <h2>健康报告</h2>
      <div style="display:flex;gap:10px">
        <el-button @click="exportCSV">导出CSV</el-button>
        <el-button @click="printReport">打印/导出PDF</el-button>
        <el-button type="primary" :loading="generating" @click="generate">生成今日报告</el-button>
      </div>
    </div>

    <div v-if="report" class="report-content">
      <!-- 评分卡 -->
      <div class="score-banner" :class="`score-${report.healthLevel}`">
        <div class="score-left">
          <div class="score-number">{{ report.healthScore }}</div>
          <div class="score-label">健康评分</div>
        </div>
        <div class="score-right">
          <div class="level-text">{{ levelMap[report.healthLevel] }}</div>
          <div class="report-date">报告日期：{{ report.reportDate }}</div>
          <el-progress
            :percentage="report.healthScore"
            :color="progressColor"
            :stroke-width="10"
            style="width:240px;margin-top:12px"
          />
        </div>
      </div>

      <!-- 数据指标 -->
      <el-row :gutter="16" class="metrics-row">
        <el-col :span="6" v-for="m in metrics" :key="m.label">
          <div class="metric-card">
            <div class="mc-label">{{ m.label }}</div>
            <div class="mc-value" :style="{ color: m.color }">{{ m.value }}</div>
            <div class="mc-unit">{{ m.unit }}</div>
          </div>
        </el-col>
      </el-row>

      <!-- 建议 -->
      <div class="card suggestion-card">
        <div class="card-title">
          <el-icon style="color:#409eff"><InfoFilled /></el-icon>
          健康建议
        </div>
        <div class="suggestion-text">{{ report.suggestions }}</div>
      </div>

      <!-- 注意事项 -->
      <el-alert
        title="医疗免责声明"
        description="本报告基于传感器数据自动生成，仅供参考，不构成医疗诊断建议。如有不适，请及时就医。"
        type="info"
        show-icon
        :closable="false"
        style="border-radius:12px"
      />
    </div>

    <el-empty v-else-if="!generating"
      description="暂无健康报告，请先上传心率和血氧数据，然后点击【生成今日报告】"
      :image-size="120">
      <el-button type="primary" @click="$router.push('/monitor')">去上传数据</el-button>
    </el-empty>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getLatestReport, generateReport } from '@/api/health'
import { ElMessage } from 'element-plus'

const report     = ref(null)
const generating = ref(false)

const levelMap = { excellent:'健康状况极佳', good:'健康状况良好', fair:'健康状况一般', poor:'健康状况较差' }

const progressColor = computed(() => {
  const s = report.value?.healthScore || 0
  if (s >= 90) return '#67c23a'
  if (s >= 75) return '#409eff'
  if (s >= 60) return '#e6a23c'
  return '#f56c6c'
})

const metrics = computed(() => {
  if (!report.value) return []
  const r = report.value
  return [
    { label:'平均心率', value: r.avgHeartRate, unit:'BPM', color:'#f56c6c' },
    { label:'平均血氧', value: r.avgSpo2,      unit:'%',   color:'#409eff' },
    { label:'心率范围', value: `${r.minHeartRate}~${r.maxHeartRate}`, unit:'BPM', color:'#e6a23c' },
    { label:'血氧范围', value: `${r.minSpo2}~${r.maxSpo2}`, unit:'%', color:'#67c23a' }
  ]
})

async function generate() {
  generating.value = true
  try {
    const res = await generateReport()
    report.value = res.data
    ElMessage.success('报告生成成功')
  } catch {} finally {
    generating.value = false
  }
}

function exportCSV() {
  const token = localStorage.getItem('token')
  fetch('/api/health/export-csv?limit=200', {
    headers: { Authorization: `Bearer ${token}` }
  }).then(res => res.blob()).then(blob => {
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = 'health_records.csv'
    link.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  }).catch(() => ElMessage.error('导出失败'))
}

function printReport() {
  window.print()
}

onMounted(async () => {
  try { const res = await getLatestReport(); report.value = res.data } catch {}
})
</script>

<style scoped>
.report-view { display: flex; flex-direction: column; gap: 16px; }
.page-header { display: flex; justify-content: space-between; align-items: center; }
.page-header h2 { font-size: 18px; font-weight: 700; }

.report-content { display: flex; flex-direction: column; gap: 16px; }

/* 评分横幅 */
.score-banner {
  border-radius: 16px;
  padding: 32px 36px;
  display: flex;
  align-items: center;
  gap: 48px;
  color: #fff;
}
.score-excellent { background: linear-gradient(135deg, #56c68d, #2db27d); }
.score-good      { background: linear-gradient(135deg, #5b9cf6, #1a73e8); }
.score-fair      { background: linear-gradient(135deg, #f5a623, #e08c00); }
.score-poor      { background: linear-gradient(135deg, #f56c6c, #c0392b); }

.score-number { font-size: 80px; font-weight: 900; line-height: 1; }
.score-label  { font-size: 16px; opacity: .85; margin-top: 4px; }
.level-text   { font-size: 24px; font-weight: 700; }
.report-date  { font-size: 13px; opacity: .8; margin-top: 4px; }

/* 指标卡 */
.metrics-row { margin: 0; }
.metric-card {
  background: #fff;
  border-radius: 12px;
  padding: 20px;
  text-align: center;
  box-shadow: 0 2px 8px rgba(0,0,0,.06);
}
.mc-label { font-size: 13px; color: #909399; }
.mc-value { font-size: 30px; font-weight: 800; margin: 8px 0 2px; }
.mc-unit  { font-size: 13px; color: #909399; }

/* 建议卡 */
.card { background:#fff; border-radius:12px; padding:24px; box-shadow:0 2px 8px rgba(0,0,0,.06); }
.card-title {
  font-size: 16px; font-weight: 700; margin-bottom: 16px;
  display: flex; align-items: center; gap: 8px;
}
.suggestion-text {
  font-size: 14px;
  line-height: 2;
  color: #606266;
  white-space: pre-wrap;
}

/* 打印优化 */
@media print {
  body * { visibility: hidden; }
  .report-view, .report-view * { visibility: visible; }
  .report-view { position: absolute; left: 0; top: 0; width: 100%; padding: 20px; }
  .page-header .el-button { display: none !important; }
  .score-banner { print-color-adjust: exact; -webkit-print-color-adjust: exact; }
  .metric-card { border: 1px solid #ddd; }
}
</style>