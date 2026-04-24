<template>
  <div class="auth-layout" @mousemove="onMouse">
    <!-- 动态背景粒子 -->
    <div class="bg-particles">
      <span v-for="n in 20" :key="n" class="particle" :style="particleStyle(n)"></span>
    </div>
    <!-- 脉搏线动画 -->
    <svg class="pulse-svg" viewBox="0 0 1200 100" preserveAspectRatio="none">
      <polyline class="pulse-line" points="0,50 80,50 100,50 120,20 140,80 160,35 180,65 200,50 280,50 360,50 380,50 400,20 420,80 440,35 460,65 480,50 560,50 640,50 660,50 680,20 700,80 720,35 740,65 760,50 840,50 920,50 940,50 960,20 980,80 1000,35 1020,65 1040,50 1120,50 1200,50" />
    </svg>
    <!-- 鼠标跟随光晕 -->
    <div class="mouse-glow" :style="{ left: mouseX + 'px', top: mouseY + 'px' }"></div>

    <div class="auth-box">
      <div class="auth-logo">
        <div class="logo-pulse">
          <span class="logo-icon">🩺</span>
        </div>
        <h1>健康监测系统</h1>
        <p>MAX30102 血氧心率实时监测平台</p>
      </div>
      <router-view />
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
const mouseX = ref(-200)
const mouseY = ref(-200)
function onMouse(e) { mouseX.value = e.clientX; mouseY.value = e.clientY }

function particleStyle(n) {
  const size = 4 + Math.random() * 12
  const left = Math.random() * 100
  const delay = Math.random() * 20
  const duration = 15 + Math.random() * 25
  const opacity = 0.15 + Math.random() * 0.35
  return {
    width: size + 'px', height: size + 'px',
    left: left + '%', bottom: '-20px',
    animationDelay: delay + 's',
    animationDuration: duration + 's',
    opacity
  }
}
</script>

<style scoped>
.auth-layout {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(-45deg, #0f2027, #203a43, #2c5364, #0a1628);
  background-size: 400% 400%;
  animation: gradientShift 12s ease infinite;
  position: relative;
  overflow: hidden;
}
@keyframes gradientShift {
  0%   { background-position: 0% 50%; }
  50%  { background-position: 100% 50%; }
  100% { background-position: 0% 50%; }
}

/* 粒子 */
.bg-particles { position: absolute; inset: 0; pointer-events: none; z-index: 0; }
.particle {
  position: absolute;
  border-radius: 50%;
  background: rgba(64, 158, 255, 0.6);
  animation: floatUp linear infinite;
  filter: blur(1px);
}
@keyframes floatUp {
  0%   { transform: translateY(0) scale(1); opacity: 0; }
  10%  { opacity: 1; }
  90%  { opacity: 1; }
  100% { transform: translateY(-100vh) scale(0.3); opacity: 0; }
}

/* 脉搏线 */
.pulse-svg {
  position: absolute;
  bottom: 15%;
  left: 0;
  width: 100%;
  height: 80px;
  opacity: 0.15;
  z-index: 0;
}
.pulse-line {
  fill: none;
  stroke: #409eff;
  stroke-width: 2;
  stroke-dasharray: 2400;
  stroke-dashoffset: 2400;
  animation: drawPulse 4s linear infinite;
}
@keyframes drawPulse {
  0%   { stroke-dashoffset: 2400; }
  100% { stroke-dashoffset: 0; }
}

/* 鼠标光晕 */
.mouse-glow {
  position: fixed;
  width: 300px;
  height: 300px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(64,158,255,.12) 0%, transparent 70%);
  transform: translate(-50%, -50%);
  pointer-events: none;
  z-index: 0;
  transition: left .15s ease-out, top .15s ease-out;
}

/* 登录卡片 */
.auth-box {
  width: 440px;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(24px);
  border-radius: 20px;
  padding: 44px 40px;
  box-shadow:
    0 25px 60px rgba(0, 0, 0, 0.3),
    0 0 0 1px rgba(255,255,255,.1),
    inset 0 1px 0 rgba(255,255,255,.5);
  position: relative;
  z-index: 1;
  animation: cardIn .7s ease-out;
}
@keyframes cardIn {
  0%   { opacity: 0; transform: translateY(40px) scale(.96); }
  100% { opacity: 1; transform: translateY(0) scale(1); }
}

/* Logo */
.auth-logo { text-align: center; margin-bottom: 32px; }
.logo-pulse {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: linear-gradient(135deg, #e8f4fd, #d1eaff);
  animation: logoPulse 2s ease-in-out infinite;
  margin-bottom: 8px;
}
@keyframes logoPulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(64,158,255,.4); }
  50%      { box-shadow: 0 0 0 16px rgba(64,158,255,0); }
}
.logo-icon { font-size: 36px; }
.auth-logo h1 {
  font-size: 24px;
  font-weight: 800;
  background: linear-gradient(135deg, #1a73e8, #0d47a1, #1565c0);
  background-size: 200% auto;
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  animation: textShine 3s linear infinite;
  margin: 8px 0 6px;
}
@keyframes textShine {
  0%   { background-position: 0% center; }
  100% { background-position: 200% center; }
}
.auth-logo p {
  font-size: 13px;
  color: #909399;
}
</style>