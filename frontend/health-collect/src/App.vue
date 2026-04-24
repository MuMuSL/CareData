<script setup>
import { ref, reactive, computed, onMounted, onUnmounted, nextTick } from 'vue'
import * as echarts from 'echarts'
import axios from 'axios'
import { ElMessage } from 'element-plus'
import { Setting, Connection, SwitchButton } from '@element-plus/icons-vue'
import { createBluetoothModule } from './utils/bluetoothModule'

/* ======================== 登录状态 ======================== */
const token = ref(localStorage.getItem('serial_token') || '')
const nickname = ref(localStorage.getItem('serial_nickname') || '')
const isLoggedIn = computed(() => !!token.value)

/* 登录页动效 */
const loginMouseX = ref(-200)
const loginMouseY = ref(-200)
function onLoginMouse(e) { loginMouseX.value = e.clientX; loginMouseY.value = e.clientY }
function lpStyle(n) {
  const size = 3 + Math.random() * 8
  const x = Math.random() * 100
  const delay = Math.random() * 25
  const dur = 18 + Math.random() * 20
  return {
    width: size + 'px', height: size + 'px',
    left: x + '%', bottom: '-10px',
    animationDelay: delay + 's',
    animationDuration: dur + 's',
  }
}

const loginForm = reactive({ username: '', password: '' })
const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}
const loginFormRef = ref()
const loginLoading = ref(false)

async function handleLogin() {
  await loginFormRef.value.validate()
  loginLoading.value = true
  try {
    const res = await axios.post('/api/auth/login', loginForm)
    if (res.data.code !== 200) { ElMessage.error(res.data.message || '登录失败'); return }
    const d = res.data.data
    token.value = d.token
    nickname.value = d.nickname || d.username
    localStorage.setItem('serial_token', d.token)
    localStorage.setItem('serial_nickname', nickname.value)
    ElMessage.success('登录成功')
    nextTick(initChart)
    nextTick(startSync)
  } catch (e) {
    ElMessage.error(e.response?.data?.message || '登录失败')
  } finally {
    loginLoading.value = false
  }
}

function handleLogout() {
  disconnectSerial()
  stopSync()
  token.value = ''
  nickname.value = ''
  localStorage.removeItem('serial_token')
  localStorage.removeItem('serial_nickname')
  ElMessage.success('已退出登录')
}

/* ======================== 蓝牙模块（第一层 + 第二层） ======================== */
const bt = createBluetoothModule()
const btSupported = bt.isSupported()
const isConnected = ref(false)
const btDeviceName = ref('')

/* ======================== 实时数据 ======================== */
const currentData = reactive({ heartRate: 0, spo2: 0, temperature: 0 })

/**
 * 第三层：事件驱动 — 注册蓝牙模块回调，驱动 UI 更新
 *
 * bluetoothModule  ──onData──→  handleBleData()  ──→  更新卡片 / 图表 / 统计 / 紧急警报
 *                  ──onRawData→  addLog()
 *                  ──onConnect→  UI 状态切换
 *                  ──onDisconnect→  UI 状态切换
 */
function setupBluetoothCallbacks() {
  // 收到结构化数据 { HR, SPO2, Temperature }
  bt.on('onData', (dataObj) => {
    const hr   = dataObj.HR ?? currentData.heartRate
    const spo2 = dataObj.SPO2 ?? currentData.spo2
    const temp = dataObj.Temperature ?? currentData.temperature

    currentData.heartRate = hr
    currentData.spo2 = spo2
    currentData.temperature = temp

    // 会话统计
    trackSample(hr, spo2, temp)
    // 10 秒统计缓冲
    sampleBuf.hr.push(hr)
    sampleBuf.spo2.push(spo2)
    sampleBuf.temp.push(temp)
    // 图表
    const now = new Date().toLocaleTimeString()
    chartTimes.value.push(now)
    chartHR.value.push(hr)
    chartSpo2.value.push(spo2)
    chartTemp.value.push(temp)
    if (chartTimes.value.length > MAX_CHART) {
      chartTimes.value.shift(); chartHR.value.shift(); chartSpo2.value.shift(); chartTemp.value.shift()
    }
    refreshChart()
  })

  // 原始数据 → 日志
  bt.on('onRawData', (raw) => addLog(raw))

  // 连接成功
  bt.on('onConnect', (name) => {
    btDeviceName.value = name
    isConnected.value = true
    startTimer()
    startSession()
  })

  // 断开
  bt.on('onDisconnect', () => {
    isConnected.value = false
    stopTimer()
    stopSession()
  })

  // 重连中
  bt.on('onReconnecting', () => {
    ElMessage.warning('蓝牙断开，正在自动重连...')
  })

  // 错误
  bt.on('onError', (msg) => ElMessage.error(msg))

  // 日志
  bt.on('onLog', (msg) => addLog(msg))
}

/** 连接蓝牙（用户点击触发） */
function connectSerial() { bt.connect() }
/** 断开蓝牙 */
function disconnectSerial() { bt.disconnect() }

/* ======================== 语音播报 ======================== */
const isSpeaking = ref(false)

function speakSuggestions() {
  if (!report.value?.suggestions) { ElMessage.warning('暂无健康建议可播报'); return }
  if (!('speechSynthesis' in window)) { ElMessage.error('浏览器不支持语音播报'); return }

  // 如果正在播报，则停止
  if (speechSynthesis.speaking) {
    speechSynthesis.cancel()
    isSpeaking.value = false
    return
  }

  const text = `您的健康评分为${report.value.healthScore}分，等级${levelMap[report.value.healthLevel] || report.value.healthLevel}。${report.value.suggestions}`
  const utterance = new SpeechSynthesisUtterance(text)
  utterance.lang = 'zh-CN'
  utterance.rate = 0.9
  utterance.pitch = 1
  utterance.onstart = () => { isSpeaking.value = true }
  utterance.onend = () => { isSpeaking.value = false }
  utterance.onerror = () => { isSpeaking.value = false }
  speechSynthesis.speak(utterance)
}

/* ======================== 状态判断 ======================== */
function hrStatus(v) {
  if (v >= 60 && v <= 100) return { text: '正常', type: 'success' }
  if ((v >= 50 && v < 60) || (v > 100 && v <= 120)) return { text: '警告', type: 'warning' }
  return { text: '危险', type: 'danger' }
}
function spo2Status(v) {
  if (v >= 95 && v <= 100) return { text: '正常', type: 'success' }
  if (v >= 90 && v < 95) return { text: '警告', type: 'warning' }
  return { text: '危险', type: 'danger' }
}
function tempStatus(v) {
  if (v >= 36.0 && v <= 37.3) return { text: '正常', type: 'success' }
  if (v > 37.3 && v <= 38.5) return { text: '警告', type: 'warning' }
  if (v > 38.5 || (v > 0 && v < 35)) return { text: '危险', type: 'danger' }
  return { text: '--', type: 'info' }
}

/* ======================== 紧急警报（已移除） ======================== */

/* ======================== 日志 ======================== */
const logs = ref([])
function addLog(msg) {
  logs.value.unshift({ time: new Date().toLocaleTimeString(), msg })
  if (logs.value.length > 200) logs.value.pop()
}
function clearLogs() { logs.value = [] }

/* ======================== 图表 ======================== */
const chartTimes = ref([])
const chartHR = ref([])
const chartSpo2 = ref([])
const chartTemp = ref([])
const MAX_CHART = 60

let chartInstance = null
const chartRef = ref(null)

function initChart() {
  if (!chartRef.value) return
  chartInstance = echarts.init(chartRef.value)
  chartInstance.setOption({
    backgroundColor: 'transparent',
    tooltip: { trigger: 'axis' },
    legend: { data: ['心率', '血氧', '体温'], top: 5, textStyle: { color: '#606266' } },
    grid: { left: 55, right: 55, top: 40, bottom: 35 },
    xAxis: { type: 'category', data: [], axisLabel: { rotate: 30, color: '#909399' }, axisLine: { lineStyle: { color: '#dcdfe6' } } },
    yAxis: [
      { type: 'value', name: 'BPM / %', min: 0, nameTextStyle: { color: '#909399' }, axisLabel: { color: '#909399' }, splitLine: { lineStyle: { color: '#f0f0f0' } } },
      { type: 'value', name: '°C', min: 30, max: 42, nameTextStyle: { color: '#909399' }, axisLabel: { color: '#909399' }, splitLine: { show: false } }
    ],
    series: [
      { name: '心率', type: 'line', smooth: true, symbol: 'none', data: [], lineStyle: { width: 2 }, itemStyle: { color: '#f56c6c' }, areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: 'rgba(245,108,108,0.2)' }, { offset: 1, color: 'rgba(245,108,108,0)' }]) } },
      { name: '血氧', type: 'line', smooth: true, symbol: 'none', data: [], lineStyle: { width: 2 }, itemStyle: { color: '#0fbcb0' }, areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: 'rgba(15,188,176,0.2)' }, { offset: 1, color: 'rgba(15,188,176,0)' }]) } },
      { name: '体温', type: 'line', smooth: true, symbol: 'none', data: [], yAxisIndex: 1, lineStyle: { width: 2 }, itemStyle: { color: '#e6a23c' }, areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [{ offset: 0, color: 'rgba(230,162,60,0.2)' }, { offset: 1, color: 'rgba(230,162,60,0)' }]) } }
    ]
  })
  window.addEventListener('resize', () => chartInstance?.resize())
}

function refreshChart() {
  if (!chartInstance) return
  chartInstance.setOption({
    xAxis: { data: chartTimes.value },
    series: [{ data: chartHR.value }, { data: chartSpo2.value }, { data: chartTemp.value }]
  })
}

/* ======================== 10 秒统计 & 推送 ======================== */
const sampleBuf = reactive({ hr: [], spo2: [], temp: [] })
const stats = reactive({ avgHR: 0, avgSpo2: 0, avgTemp: 0, count: 0, lastPush: '--', pushStatus: 'idle' })
const autoPush = ref(false)
let statsTimer = null

/* ======================== 会话统计 ======================== */
const session = reactive({
  startTime: null,
  totalSamples: 0,
  pushSuccess: 0,
  pushFail: 0,
  minHR: Infinity, maxHR: 0,
  minSpo2: Infinity, maxSpo2: 0,
  minTemp: Infinity, maxTemp: 0,
})
const sessionDuration = ref('00:00:00')
let durationTimer = null

function startSession() {
  session.startTime = Date.now()
  session.totalSamples = 0; session.pushSuccess = 0; session.pushFail = 0
  session.minHR = Infinity; session.maxHR = 0
  session.minSpo2 = Infinity; session.maxSpo2 = 0
  session.minTemp = Infinity; session.maxTemp = 0
  durationTimer = setInterval(updateDuration, 1000)
}
function stopSession() { clearInterval(durationTimer); durationTimer = null }
function updateDuration() {
  if (!session.startTime) return
  const s = Math.floor((Date.now() - session.startTime) / 1000)
  const h = String(Math.floor(s / 3600)).padStart(2, '0')
  const m = String(Math.floor((s % 3600) / 60)).padStart(2, '0')
  const sec = String(s % 60).padStart(2, '0')
  sessionDuration.value = `${h}:${m}:${sec}`
}
function trackSample(hr, spo2, temp) {
  session.totalSamples++
  if (hr > 0) { session.minHR = Math.min(session.minHR, hr); session.maxHR = Math.max(session.maxHR, hr) }
  if (spo2 > 0) { session.minSpo2 = Math.min(session.minSpo2, spo2); session.maxSpo2 = Math.max(session.maxSpo2, spo2) }
  if (temp > 0) { session.minTemp = Math.min(session.minTemp, temp); session.maxTemp = Math.max(session.maxTemp, temp) }
}

const pushStatusType = computed(() => ({ pushing: 'warning', success: 'success', error: 'danger' }[stats.pushStatus] || 'info'))
const pushStatusText = computed(() => ({ pushing: '推送中...', success: '成功', error: '失败' }[stats.pushStatus] || '待推送'))

function calcStats() {
  if (!sampleBuf.hr.length) return
  const avg = arr => arr.reduce((a, b) => a + b, 0) / arr.length
  stats.avgHR = Math.round(avg(sampleBuf.hr))
  stats.avgSpo2 = +avg(sampleBuf.spo2).toFixed(1)
  stats.avgTemp = +avg(sampleBuf.temp).toFixed(1)
  stats.count = sampleBuf.hr.length
  sampleBuf.hr = []; sampleBuf.spo2 = []; sampleBuf.temp = []
}

async function pushData() {
  if (stats.avgHR === 0 && stats.avgSpo2 === 0 && stats.avgTemp === 0) { ElMessage.warning('暂无有效数据'); return }
  stats.pushStatus = 'pushing'
  try {
    const res = await axios.post('/api/health/push', {
      heartRate: stats.avgHR, spo2: stats.avgSpo2, temperature: stats.avgTemp
    }, { headers: { Authorization: `Bearer ${token.value}` } })
    if (res.data.code !== 200) throw new Error(res.data.message)
    stats.pushStatus = 'success'
    stats.lastPush = new Date().toLocaleTimeString()
    session.pushSuccess++
    addLog(`[推送成功] HR:${stats.avgHR}  SpO2:${stats.avgSpo2}  Temp:${stats.avgTemp}`)
  } catch (e) {
    stats.pushStatus = 'error'
    session.pushFail++
    const msg = e.response?.data?.message || e.message
    addLog(`[推送失败] ${msg}`)
    ElMessage.error('推送失败: ' + msg)
    if (e.response?.status === 401) { ElMessage.warning('登录已过期，请重新登录'); handleLogout() }
  }
}

function manualPush() {
  if (sampleBuf.hr.length) calcStats()
  if (stats.count === 0 && (currentData.heartRate || currentData.spo2)) {
    stats.avgHR = currentData.heartRate
    stats.avgSpo2 = currentData.spo2
    stats.avgTemp = currentData.temperature
    stats.count = 1
  }
  pushData()
}

function startTimer() {
  statsTimer = setInterval(() => {
    calcStats()
    if (autoPush.value && stats.count > 0) pushData()
  }, 10000)
}
function stopTimer() { clearInterval(statsTimer); statsTimer = null }

/* ======================== 模拟数据 ======================== */
const simulating = ref(false)
let simTimer = null

/** 模拟产生一条数据，走和蓝牙模块 onData 回调完全相同的处理路径 */
function simulateOneData() {
  const hr = Math.floor(65 + Math.random() * 30)
  const spo2 = Math.floor(94 + Math.random() * 6)
  const temp = +(35.8 + Math.random() * 2.2).toFixed(1)

  // 模拟原始日志
  addLog(`[模拟] HR:${hr} SpO2:${spo2} Temp:${temp}`)

  // 走第三层回调的同一条路径
  currentData.heartRate = hr
  currentData.spo2 = spo2
  currentData.temperature = temp

  trackSample(hr, spo2, temp)

  sampleBuf.hr.push(hr)
  sampleBuf.spo2.push(spo2)
  sampleBuf.temp.push(temp)

  const now = new Date().toLocaleTimeString()
  chartTimes.value.push(now)
  chartHR.value.push(hr)
  chartSpo2.value.push(spo2)
  chartTemp.value.push(temp)
  if (chartTimes.value.length > MAX_CHART) {
    chartTimes.value.shift(); chartHR.value.shift(); chartSpo2.value.shift(); chartTemp.value.shift()
  }
  refreshChart()
}

function startSim() {
  simulating.value = true
  startTimer()
  startSession()
  addLog('[模拟] 开始生成模拟数据（每秒一条）')
  simTimer = setInterval(simulateOneData, 1000)
}

function stopSim() {
  simulating.value = false
  clearInterval(simTimer); simTimer = null
  stopTimer()
  stopSession()
  addLog('[模拟] 已停止')
}

/* ======================== 健康报告 & 预警记录（从后端拉取） ======================== */
const authHeaders = computed(() => ({ headers: { Authorization: `Bearer ${token.value}` } }))
const report = ref(null)
const alerts = ref([])
let syncTimer = null

async function fetchReport() {
  try {
    const res = await axios.get('/api/health/report/latest', authHeaders.value)
    if (res.data.code === 200) report.value = res.data.data
  } catch (e) { /* ignore */ }
}

async function fetchAlerts() {
  try {
    const res = await axios.get('/api/alert/list', authHeaders.value)
    if (res.data.code === 200) alerts.value = (res.data.data || []).slice(0, 20)
  } catch (e) { /* ignore */ }
}

function startSync() {
  fetchReport(); fetchAlerts()
  syncTimer = setInterval(() => { fetchReport(); fetchAlerts() }, 15000)
}
function stopSync() { clearInterval(syncTimer); syncTimer = null }

const levelMap = { excellent: '优秀', good: '良好', fair: '一般', poor: '较差' }
const levelColor = { excellent: '#67c23a', good: '#409eff', fair: '#e6a23c', poor: '#f56c6c' }
function alertTypeTag(type) {
  if (type === 'danger') return { label: '危险', type: 'danger' }
  if (type === 'warning') return { label: '警告', type: 'warning' }
  return { label: '提示', type: 'info' }
}

/* ======================== 生命周期 ======================== */
setupBluetoothCallbacks()  // 注册回调（同步，不依赖 DOM）

onMounted(() => {
  if (isLoggedIn.value) {
    nextTick(initChart)
    startSync()
  }
})
onUnmounted(() => {
  stopTimer(); stopSim(); stopSync()
  chartInstance?.dispose()
  bt.destroy()
})
</script>

<template>
  <!-- ==================== 登录页 ==================== -->
  <div v-if="!isLoggedIn" class="login-page" @mousemove="onLoginMouse">
    <!-- 网格背景 -->
    <div class="grid-bg"></div>
    <!-- 浮动粒子 -->
    <div class="login-particles">
      <span v-for="n in 25" :key="n" class="lp" :style="lpStyle(n)"></span>
    </div>
    <!-- 数据流 -->
    <div class="data-streams">
      <div v-for="n in 6" :key="n" class="stream" :style="{ left: (n * 16 - 8) + '%', animationDelay: (n * 1.2) + 's', animationDuration: (8 + n * 2) + 's' }"></div>
    </div>
    <!-- 鼠标光晕 -->
    <div class="login-glow" :style="{ left: loginMouseX + 'px', top: loginMouseY + 'px' }"></div>

    <div class="login-box">
      <div class="login-header">
        <div class="login-icon-wrap">
          <span class="login-icon">📡</span>
          <span class="icon-ring"></span>
          <span class="icon-ring ring2"></span>
        </div>
        <h1>健康数据采集终端</h1>
        <p>HC-05 蓝牙 · STM32 数据采集</p>
      </div>
      <el-form :model="loginForm" :rules="loginRules" ref="loginFormRef" @submit.prevent="handleLogin">
        <el-form-item prop="username">
          <el-input v-model="loginForm.username" placeholder="用户名" size="large" prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="loginForm.password" placeholder="密码" type="password" size="large"
                    prefix-icon="Lock" show-password @keyup.enter="handleLogin" />
        </el-form-item>
        <el-button type="primary" size="large" :loading="loginLoading" @click="handleLogin"
                   style="width:100%;margin-top:8px;font-size:16px">
          登 录
        </el-button>
      </el-form>
      <p class="login-tip">使用健康监测系统的账号登录，数据将推送至对应账户</p>
    </div>
  </div>

  <!-- ==================== 主界面 ==================== -->
  <div v-else class="app-root">
    <!-- 顶栏 -->
    <header class="topbar">
      <div class="topbar-l">
        <h1 class="brand">健康数据采集终端</h1>
        <el-tag :type="isConnected ? 'success' : 'danger'" effect="dark" round class="conn-tag">
          <span class="conn-dot" :class="{ active: isConnected }"></span>
          {{ isConnected ? (btDeviceName || 'HC-05') + ' 已连接' : '蓝牙未连接' }}
        </el-tag>
      </div>
      <div class="topbar-r">
        <el-button v-if="!isConnected" type="primary" @click="connectSerial">
          <el-icon><Connection /></el-icon>&nbsp;连接蓝牙
        </el-button>
        <el-button v-else type="danger" @click="disconnectSerial">
          <el-icon><SwitchButton /></el-icon>&nbsp;断开
        </el-button>
        <el-divider direction="vertical" />
        <el-button v-if="!simulating" type="warning" plain @click="startSim" :disabled="isConnected">
          模拟数据
        </el-button>
        <el-button v-else type="warning" @click="stopSim">
          停止模拟
        </el-button>
        <el-divider direction="vertical" />
        <span class="label-text">自动推送</span>
        <el-switch v-model="autoPush" active-color="#67c23a" />
        <el-divider direction="vertical" />
        <span class="label-text user-name">{{ nickname }}</span>
        <el-button size="small" type="info" plain @click="handleLogout">退出</el-button>
      </div>
    </header>

    <!-- 浏览器不支持 -->
    <el-alert v-if="!btSupported" type="error" :closable="false" show-icon
      title="当前浏览器不支持 Web Bluetooth API，请使用 Chrome / Edge 浏览器" style="margin-bottom:16px" />

    <!-- 蓝牙提示 -->
    <el-alert v-if="btSupported && !isConnected" type="info" :closable="true" show-icon style="margin-bottom:16px">
      <template #title>
        点击「连接蓝牙」后在弹窗中选择 HC-05 设备，连接后自动接收数据，断线自动重连
      </template>
    </el-alert>

    <!-- 三张数据卡片 -->
    <div class="cards">
      <div class="card card-hr">
        <span class="card-emoji">&#10084;&#65039;</span>
        <div>
          <p class="card-label">心率</p>
          <p class="card-val"><strong>{{ currentData.heartRate }}</strong><small> BPM</small></p>
          <el-tag :type="hrStatus(currentData.heartRate).type" size="small" effect="dark" round>{{ hrStatus(currentData.heartRate).text }}</el-tag>
        </div>
      </div>
      <div class="card card-spo2">
        <span class="card-emoji">&#129681;</span>
        <div>
          <p class="card-label">血氧饱和度</p>
          <p class="card-val"><strong>{{ currentData.spo2 }}</strong><small> %</small></p>
          <el-tag :type="spo2Status(currentData.spo2).type" size="small" effect="dark" round>{{ spo2Status(currentData.spo2).text }}</el-tag>
        </div>
      </div>
      <div class="card card-temp">
        <span class="card-emoji">&#127777;&#65039;</span>
        <div>
          <p class="card-label">体温</p>
          <p class="card-val"><strong>{{ currentData.temperature }}</strong><small> °C</small></p>
          <el-tag :type="tempStatus(currentData.temperature).type" size="small" effect="dark" round>{{ tempStatus(currentData.temperature).text }}</el-tag>
        </div>
      </div>
    </div>

    <!-- 统计 + 图表 -->
    <div class="mid">
      <section class="panel stats-panel">
        <h3 class="panel-title">10 秒统计 / 推送</h3>
        <div class="stats-grid">
          <div class="si"><span class="sl">平均心率</span><span class="sv sv-hr">{{ stats.avgHR }} BPM</span></div>
          <div class="si"><span class="sl">平均血氧</span><span class="sv sv-spo2">{{ stats.avgSpo2 }}%</span></div>
          <div class="si"><span class="sl">平均体温</span><span class="sv sv-temp">{{ stats.avgTemp }}°C</span></div>
          <div class="si"><span class="sl">上次推送</span><span class="sv">{{ stats.lastPush }}</span></div>
          <div class="si"><span class="sl">推送状态</span><el-tag :type="pushStatusType" size="small" effect="dark" round>{{ pushStatusText }}</el-tag></div>
          <div class="si"><span class="sl">采样次数</span><span class="sv">{{ stats.count }} 次</span></div>
        </div>
        <el-button type="success" class="push-btn" :loading="stats.pushStatus==='pushing'" @click="manualPush">手动推送</el-button>

        <el-divider style="margin:16px 0 12px;border-color:var(--bd)" />
        <h3 class="panel-title">本次会话</h3>
        <div class="stats-grid">
          <div class="si"><span class="sl">采集时长</span><span class="sv">{{ sessionDuration }}</span></div>
          <div class="si"><span class="sl">总采样数</span><span class="sv">{{ session.totalSamples }}</span></div>
          <div class="si"><span class="sl">推送成功</span><span class="sv" style="color:#67c23a">{{ session.pushSuccess }}</span></div>
          <div class="si"><span class="sl">推送失败</span><span class="sv" style="color:#f56c6c">{{ session.pushFail }}</span></div>
          <div class="si"><span class="sl">心率范围</span><span class="sv sv-hr">{{ session.maxHR ? session.minHR+'~'+session.maxHR : '--' }}</span></div>
          <div class="si"><span class="sl">血氧范围</span><span class="sv sv-spo2">{{ session.maxSpo2 ? session.minSpo2+'~'+session.maxSpo2 : '--' }}</span></div>
        </div>
      </section>
      <section class="panel chart-panel">
        <h3 class="panel-title">实时趋势</h3>
        <div ref="chartRef" class="chart-box"></div>
      </section>
    </div>

    <!-- 健康报告 + 预警记录 -->
    <div class="info-row">
      <!-- 健康报告 -->
      <section class="panel report-panel">
        <h3 class="panel-title">健康报告（来自监测系统）</h3>
        <div v-if="report" class="report-body">
          <div class="report-score">
            <div class="score-circle" :style="{ borderColor: levelColor[report.healthLevel] || '#409eff' }">
              <span class="score-num" :style="{ color: levelColor[report.healthLevel] || '#409eff' }">{{ report.healthScore }}</span>
              <span class="score-label">健康评分</span>
            </div>
            <div class="score-info">
              <p class="score-level" :style="{ color: levelColor[report.healthLevel] || '#409eff' }">{{ levelMap[report.healthLevel] || report.healthLevel }}</p>
              <p class="score-date">报告日期：{{ report.reportDate }}</p>
            </div>
          </div>
          <div class="report-stats">
            <div class="rs-item"><span class="rs-l">平均心率</span><span class="rs-v sv-hr">{{ report.avgHeartRate }} BPM</span></div>
            <div class="rs-item"><span class="rs-l">平均血氧</span><span class="rs-v sv-spo2">{{ report.avgSpo2 }}%</span></div>
            <div class="rs-item"><span class="rs-l">心率范围</span><span class="rs-v">{{ report.minHeartRate }}~{{ report.maxHeartRate }}</span></div>
            <div class="rs-item"><span class="rs-l">血氧范围</span><span class="rs-v">{{ report.minSpo2 }}~{{ report.maxSpo2 }}%</span></div>
          </div>
          <div v-if="report.suggestions" class="report-suggest">
            <div class="suggest-head">
              <p class="rs-title">健康建议</p>
              <el-button size="small" :type="isSpeaking ? 'danger' : 'primary'" plain round @click="speakSuggestions">
                {{ isSpeaking ? '停止播报' : '语音播报' }}
              </el-button>
            </div>
            <p class="rs-text">{{ report.suggestions }}</p>
          </div>
        </div>
        <div v-else class="report-empty">暂无健康报告，请在监测系统中生成</div>
      </section>

      <!-- 预警记录 -->
      <section class="panel alert-panel">
        <h3 class="panel-title">预警记录（来自监测系统）
          <el-tag size="small" effect="dark" round type="danger" v-if="alerts.filter(a => !a.isRead).length" style="margin-left:8px">
            {{ alerts.filter(a => !a.isRead).length }} 条未读
          </el-tag>
        </h3>
        <div class="alert-list" v-if="alerts.length">
          <div v-for="a in alerts" :key="a.id" class="alert-item" :class="{ unread: !a.isRead }">
            <div class="alert-top">
              <el-tag :type="alertTypeTag(a.alertType).type" size="small" effect="dark" round>{{ alertTypeTag(a.alertType).label }}</el-tag>
              <span class="alert-time">{{ a.alertTime }}</span>
            </div>
            <p class="alert-msg">{{ a.alertMsg }}</p>
            <p class="alert-val">{{ a.alertValue }}</p>
          </div>
        </div>
        <div v-else class="report-empty">暂无预警记录</div>
      </section>
    </div>
  </div>
</template>

<style>
/* ============ 全局 ============ */
:root{
  --bg0:#f5f7fa;--bg1:#ffffff;--bg2:#f0f2f5;
  --bd:#e4e7ed;--t1:#303133;--t2:#909399;
  --red:#f56c6c;--cyan:#0fbcb0;--orange:#e6a23c;
}
*{margin:0;padding:0;box-sizing:border-box}
body{background:var(--bg0);color:var(--t1);font-family:'Microsoft YaHei','PingFang SC',sans-serif;min-height:100vh}

/* ============ 登录页 ============ */
.login-page{
  min-height:100vh;display:flex;align-items:center;justify-content:center;
  background:linear-gradient(-45deg,#0a0e27,#12082e,#0d1b30,#061220);
  background-size:400% 400%;animation:loginGrad 15s ease infinite;
  position:relative;overflow:hidden;
}
@keyframes loginGrad{0%{background-position:0% 50%}50%{background-position:100% 50%}100%{background-position:0% 50%}}

/* 网格 */
.grid-bg{
  position:absolute;inset:0;
  background-image:linear-gradient(rgba(64,158,255,.05) 1px,transparent 1px),linear-gradient(90deg,rgba(64,158,255,.05) 1px,transparent 1px);
  background-size:60px 60px;
  animation:gridMove 20s linear infinite;
}
@keyframes gridMove{0%{transform:translate(0,0)}100%{transform:translate(60px,60px)}}

/* 粒子 */
.login-particles{position:absolute;inset:0;pointer-events:none;z-index:0}
.lp{
  position:absolute;border-radius:50%;
  background:rgba(102,126,234,.5);
  animation:lpFloat linear infinite;
  filter:blur(1px);
}
@keyframes lpFloat{
  0%{transform:translateY(0) scale(1);opacity:0}
  10%{opacity:.7}
  90%{opacity:.7}
  100%{transform:translateY(-100vh) scale(.2);opacity:0}
}

/* 数据流 */
.data-streams{position:absolute;inset:0;pointer-events:none;z-index:0}
.stream{
  position:absolute;top:-20%;width:2px;height:30%;
  background:linear-gradient(to bottom,transparent,rgba(102,126,234,.3),transparent);
  animation:streamDown linear infinite;
}
@keyframes streamDown{0%{transform:translateY(-100%)}100%{transform:translateY(500%)}}

/* 鼠标光晕 */
.login-glow{
  position:fixed;width:350px;height:350px;border-radius:50%;
  background:radial-gradient(circle,rgba(102,126,234,.15) 0%,transparent 70%);
  transform:translate(-50%,-50%);pointer-events:none;z-index:0;
  transition:left .12s ease-out,top .12s ease-out;
}

/* 登录卡片 */
.login-box{
  width:420px;background:rgba(15,21,53,.8);backdrop-filter:blur(24px);
  border:1px solid rgba(102,126,234,.2);border-radius:20px;padding:44px 40px;
  box-shadow:0 25px 80px rgba(0,0,0,.5),0 0 40px rgba(102,126,234,.08);
  position:relative;z-index:1;
  animation:boxIn .7s ease-out;
}
@keyframes boxIn{0%{opacity:0;transform:translateY(30px) scale(.96)}100%{opacity:1;transform:translateY(0) scale(1)}}

/* Logo 动效 */
.login-header{text-align:center;margin-bottom:36px}
.login-icon-wrap{position:relative;display:inline-block;width:80px;height:80px;margin-bottom:8px}
.login-icon{font-size:42px;position:absolute;top:50%;left:50%;transform:translate(-50%,-50%);z-index:2}
.icon-ring{
  position:absolute;inset:0;border-radius:50%;
  border:2px solid rgba(102,126,234,.4);
  animation:ringPulse 2s ease-in-out infinite;
}
.ring2{animation-delay:1s;border-color:rgba(118,75,162,.3)}
@keyframes ringPulse{
  0%{transform:scale(.8);opacity:1}
  100%{transform:scale(1.6);opacity:0}
}
.login-header h1{
  font-size:24px;letter-spacing:1px;margin-bottom:6px;
  background:linear-gradient(90deg,#667eea,#764ba2,#f093fb,#667eea);
  background-size:300% auto;
  -webkit-background-clip:text;-webkit-text-fill-color:transparent;
  animation:titleShine 4s linear infinite;
}
@keyframes titleShine{0%{background-position:0% center}100%{background-position:300% center}}
.login-header p{font-size:13px;color:rgba(255,255,255,.55)}
.login-tip{text-align:center;margin-top:20px;font-size:12px;color:rgba(255,255,255,.45)}

/* Element Plus 输入框暗色适配 */
.login-box .el-input__wrapper{
  background:rgba(255,255,255,.12) !important;border:1px solid rgba(255,255,255,.25) !important;
  box-shadow:none !important;
}
.login-box .el-input__inner{color:#fff !important}
.login-box .el-input__inner::placeholder{color:rgba(255,255,255,.5) !important}
.login-box .el-input__prefix .el-icon{color:rgba(255,255,255,.6) !important}
.login-box .el-input .el-input__password .el-icon{color:rgba(255,255,255,.6) !important}
.login-box .el-input__suffix .el-icon{color:rgba(255,255,255,.6) !important}
.login-box .el-form-item__error{color:var(--red)}

/* ============ 主界面 ============ */
.app-root{max-width:1440px;margin:0 auto;padding:20px 24px}

/* 顶栏 */
.topbar{display:flex;justify-content:space-between;align-items:center;padding:14px 24px;background:var(--bg1);border:1px solid var(--bd);border-radius:14px;margin-bottom:18px;box-shadow:0 2px 8px rgba(0,0,0,.04)}
.topbar-l{display:flex;align-items:center;gap:14px}
.topbar-r{display:flex;align-items:center;gap:10px}
.brand{font-size:22px;letter-spacing:1px;font-weight:800;background:linear-gradient(135deg,#1a73e8,#0fbcb0);-webkit-background-clip:text;-webkit-text-fill-color:transparent}
.label-text{font-size:13px;color:var(--t2)}
.user-name{color:#1a73e8;font-weight:600;font-size:14px}

/* 蓝牙状态灯 */
.conn-tag{display:inline-flex;align-items:center;gap:6px}
.conn-dot{width:8px;height:8px;border-radius:50%;background:#f56c6c;display:inline-block}
.conn-dot.active{background:#67c23a;box-shadow:0 0 8px rgba(103,194,58,.6);animation:pulse 1.5s infinite}
@keyframes pulse{0%,100%{box-shadow:0 0 4px rgba(103,194,58,.4)}50%{box-shadow:0 0 12px rgba(103,194,58,.8)}}

/* 卡片 */
.cards{display:grid;grid-template-columns:repeat(3,1fr);gap:16px;margin-bottom:18px}
.card{display:flex;align-items:center;gap:18px;padding:26px 28px;border-radius:14px;border:1px solid var(--bd);transition:transform .2s,box-shadow .2s;background:var(--bg1)}
.card:hover{transform:translateY(-3px);box-shadow:0 8px 24px rgba(0,0,0,.08)}
.card-hr{background:linear-gradient(135deg,#fff5f5,#ffe8e8);border-color:rgba(245,108,108,.25)}
.card-spo2{background:linear-gradient(135deg,#f0faf9,#e0f7f5);border-color:rgba(15,188,176,.25)}
.card-temp{background:linear-gradient(135deg,#fff9f0,#fff3e0);border-color:rgba(230,162,60,.25)}
.card-emoji{font-size:42px}
.card-label{font-size:13px;color:var(--t2);margin-bottom:2px}
.card-val{font-size:34px;font-family:Consolas,'Courier New',monospace;margin-bottom:6px}
.card-val small{font-size:15px;color:var(--t2)}
.card-hr .card-val strong{color:var(--red)}
.card-spo2 .card-val strong{color:var(--cyan)}
.card-temp .card-val strong{color:var(--orange)}

/* 中间行 */
.mid{display:grid;grid-template-columns:320px 1fr;gap:16px;margin-bottom:18px}
.panel{background:var(--bg1);border:1px solid var(--bd);border-radius:14px;padding:20px;box-shadow:0 2px 8px rgba(0,0,0,.04)}
.panel-title{font-size:15px;margin-bottom:14px;color:var(--t1);font-weight:600}

/* 统计 */
.stats-grid{display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-bottom:16px}
.si{display:flex;flex-direction:column;gap:3px}
.sl{font-size:12px;color:var(--t2)}
.sv{font-size:17px;font-weight:700;font-family:Consolas,monospace;color:var(--t1)}
.sv-hr{color:var(--red)}.sv-spo2{color:var(--cyan)}.sv-temp{color:var(--orange)}
.push-btn{width:100%}

/* 图表 */
.chart-box{width:100%;height:310px}

/* ============ 健康报告 & 预警 ============ */
.info-row{display:grid;grid-template-columns:1fr 1fr;gap:16px;margin-bottom:18px}

/* 报告 */
.report-body{display:flex;flex-direction:column;gap:16px}
.report-score{display:flex;align-items:center;gap:20px}
.score-circle{width:80px;height:80px;border-radius:50%;border:3px solid;display:flex;flex-direction:column;align-items:center;justify-content:center;flex-shrink:0;background:#fafbfc}
.score-num{font-size:28px;font-weight:800;font-family:Consolas,monospace;line-height:1}
.score-label{font-size:10px;color:var(--t2);margin-top:2px}
.score-level{font-size:20px;font-weight:700}
.score-date{font-size:12px;color:var(--t2);margin-top:4px}
.report-stats{display:grid;grid-template-columns:1fr 1fr;gap:10px}
.rs-item{display:flex;justify-content:space-between;align-items:center;padding:8px 12px;background:#f8f9fa;border-radius:8px}
.rs-l{font-size:13px;color:var(--t2)}
.rs-v{font-size:15px;font-weight:700;font-family:Consolas,monospace;color:var(--t1)}
.report-suggest{background:#f0f7ff;border-radius:8px;padding:12px}
.suggest-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:6px}
.rs-title{font-size:13px;color:#1a73e8;font-weight:600}
.rs-text{font-size:13px;color:#606266;line-height:1.8}
.report-empty{text-align:center;color:var(--t2);padding:40px 0}

/* 预警列表 */
.alert-list{max-height:340px;overflow-y:auto;display:flex;flex-direction:column;gap:10px}
.alert-list::-webkit-scrollbar{width:5px}
.alert-list::-webkit-scrollbar-thumb{background:#dcdfe6;border-radius:3px}
.alert-item{padding:12px;background:#f8f9fa;border-radius:8px;border-left:3px solid var(--bd)}
.alert-item.unread{border-left-color:var(--red);background:#fef0f0}
.alert-top{display:flex;align-items:center;justify-content:space-between;margin-bottom:6px}
.alert-time{font-size:12px;color:var(--t2)}
.alert-msg{font-size:13px;color:var(--t1);line-height:1.6}
.alert-val{font-size:12px;color:var(--t2);margin-top:4px;font-family:Consolas,monospace}
</style>