<template>
  <div class="monitor-view">
    <el-row :gutter="16">
      <!-- 实时数据卡 -->
      <el-col :span="8">
        <div class="card data-input-card">
          <h3>手动录入 / 模拟数据</h3>
          <p class="sub-tip">输入当前心率与血氧数值，上传并保存记录</p>
          <el-form :model="form" label-position="top" style="margin-top:16px">
            <el-form-item label="心率 (BPM)">
              <el-input-number v-model="form.heartRate" :min="30" :max="200"
                               size="large" style="width:100%" controls-position="right" />
            </el-form-item>
            <el-form-item label="血氧饱和度 (%)">
              <el-input-number v-model="form.spo2" :min="50" :max="100" :precision="1"
                               size="large" style="width:100%" controls-position="right" />
            </el-form-item>
            <el-form-item label="体温 (°C, 可选)">
              <el-input-number v-model="form.temperature" :min="35" :max="42" :precision="1"
                               size="large" style="width:100%" controls-position="right" />
            </el-form-item>
            <el-button type="primary" size="large" style="width:100%" :loading="uploading" @click="upload">
              上传记录
            </el-button>
            <el-button style="width:100%;margin-top:8px" @click="startMock">
              {{ mocking ? '停止模拟' : '启动模拟数据' }}
            </el-button>
          </el-form>
        </div>
      </el-col>

      <!-- 实时状态展示 -->
      <el-col :span="16">
        <el-row :gutter="12">
          <el-col :span="12">
            <div class="card metric-card hr-card">
              <div class="metric-label">心率</div>
              <div class="metric-value pulse" :class="statusClass">{{ displayHR }}</div>
              <div class="metric-unit">BPM</div>
              <div class="metric-range">正常范围：60 - 100 BPM</div>
            </div>
          </el-col>
          <el-col :span="12">
            <div class="card metric-card spo2-card">
              <div class="metric-label">血氧饱和度</div>
              <div class="metric-value" :class="statusClass">{{ displaySpo2 }}</div>
              <div class="metric-unit">SpO₂ %</div>
              <div class="metric-range">正常范围：≥ 95%</div>
            </div>
          </el-col>
        </el-row>

        <!-- 健康状态提示 -->
        <div class="card status-panel" style="margin-top:12px" v-if="currentRecord">
          <el-alert :title="statusConfig[currentRecord.status]?.title"
                    :description="statusConfig[currentRecord.status]?.desc"
                    :type="statusConfig[currentRecord.status]?.type"
                    show-icon :closable="false" />
        </div>

        <!-- 当次记录列表 -->
        <div class="card" style="margin-top:12px">
          <div class="card-header-plain">本次会话记录（最近10条）</div>
          <el-table :data="sessionRecords" size="small" max-height="200">
            <el-table-column label="时间" width="100">
              <template #default="{ row }">{{ fmtTime(row.recordTime) }}</template>
            </el-table-column>
            <el-table-column label="心率" prop="heartRate" width="90">
              <template #default="{ row }">{{ row.heartRate }} BPM</template>
            </el-table-column>
            <el-table-column label="血氧" prop="spo2">
              <template #default="{ row }">{{ row.spo2 }}%</template>
            </el-table-column>
            <el-table-column label="体温" prop="temperature">
              <template #default="{ row }">{{ row.temperature || '--' }}°C</template>
            </el-table-column>
            <el-table-column label="状态">
              <template #default="{ row }">
                <el-tag :type="tagType[row.status]" size="small">{{ tagLabel[row.status] }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onUnmounted } from 'vue'
import { saveRecord, getRecords } from '@/api/health'
import { ElMessage } from 'element-plus'

const form = ref({ heartRate: 75, spo2: 98.5, temperature: 36.5 })
const uploading = ref(false)
const mocking   = ref(false)
const currentRecord  = ref(null)
const sessionRecords = ref([])
let mockTimer = null

const displayHR   = computed(() => currentRecord.value?.heartRate  ?? form.value.heartRate)
const displaySpo2 = computed(() => currentRecord.value?.spo2       ?? form.value.spo2)
const statusClass = computed(() => {
  const s = currentRecord.value?.status || 'normal'
  return { 'status-normal': s==='normal', 'status-warning': s==='warning', 'status-danger': s==='danger' }
})

const statusConfig = {
  normal:  { title: '健康状态：正常', desc: '您的心率和血氧均在正常范围内，请继续保持。', type: 'success' },
  warning: { title: '健康状态：异常', desc: '检测到心率或血氧偏离正常范围，建议休息并持续观察。', type: 'warning' },
  danger:  { title: '健康状态：危险！', desc: '检测到严重异常！请立即就医或拨打急救电话 120。', type: 'error' }
}

const tagType  = { normal:'success', warning:'warning', danger:'danger' }
const tagLabel = { normal:'正常', warning:'异常', danger:'危险' }

async function upload() {
  uploading.value = true
  try {
    const res = await saveRecord(form.value)
    currentRecord.value = res.data
    sessionRecords.value.unshift(res.data)
    if (sessionRecords.value.length > 10) sessionRecords.value.pop()
    ElMessage.success('记录上传成功')
  } catch {} finally {
    uploading.value = false
  }
}

function startMock() {
  if (mocking.value) {
    clearInterval(mockTimer)
    mocking.value = false
    return
  }
  mocking.value = true
  mockTimer = setInterval(() => {
    form.value.heartRate  = Math.floor(Math.random() * 60 + 60) // 60-120
    form.value.spo2       = +(Math.random() * 6 + 94).toFixed(1)  // 94-100
    form.value.temperature = +(Math.random() * 1.5 + 36).toFixed(1) // 36-37.5
    upload()
  }, 3000)
}

function fmtTime(t) {
  if (!t) return '--'
  return new Date(t).toLocaleTimeString('zh-CN')
}

onUnmounted(() => { if (mockTimer) clearInterval(mockTimer) })
</script>

<style scoped>
.monitor-view { display: flex; flex-direction: column; gap: 0; }
.data-input-card h3 { font-size: 16px; font-weight: 700; margin-bottom: 4px; }
.sub-tip { font-size: 13px; color: #909399; }

.metric-card {
  text-align: center;
  padding: 32px 20px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 2px 8px rgba(0,0,0,.06);
}
.metric-label { font-size: 14px; color: #909399; }
.metric-value {
  font-size: 64px;
  font-weight: 800;
  line-height: 1.1;
  margin: 8px 0 4px;
  transition: color .3s;
}
.metric-unit { font-size: 16px; color: #606266; }
.metric-range { font-size: 12px; color: #b0b8c4; margin-top: 8px; }

.status-normal  { color: #67c23a; }
.status-warning { color: #e6a23c; }
.status-danger  { color: #f56c6c; }

.card-header-plain {
  font-size: 14px; font-weight: 600; margin-bottom: 12px;
  padding-bottom: 8px; border-bottom: 1px solid #f0f0f0;
}

.card { background:#fff; border-radius:12px; padding:20px; box-shadow:0 2px 8px rgba(0,0,0,.06); }

@keyframes pulse { 0%,100%{transform:scale(1)} 50%{transform:scale(1.06)} }
.pulse { animation: pulse 1.5s ease-in-out infinite; }
</style>