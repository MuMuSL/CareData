<template>
  <el-container class="main-layout">
    <!-- 侧边栏 -->
    <el-aside width="220px" class="sidebar">
      <div class="sidebar-logo">
        <span>🩺</span>
        <span>健康监测</span>
      </div>
      <el-menu :default-active="activeMenu" router background-color="#001529"
               text-color="#b0b8c4" active-text-color="#409eff">
        <el-menu-item index="/">
          <el-icon><House /></el-icon>
          <span>首页概览</span>
        </el-menu-item>
        <el-menu-item index="/monitor">
          <el-icon><Monitor /></el-icon>
          <span>实时监测</span>
        </el-menu-item>
        <el-menu-item index="/weekly">
          <el-icon><TrendCharts /></el-icon>
          <span>周趋势图表</span>
        </el-menu-item>
        <el-menu-item index="/report">
          <el-icon><Document /></el-icon>
          <span>健康报告</span>
        </el-menu-item>
        <el-menu-item index="/alert">
          <el-icon><Bell /></el-icon>
          <span>预警记录</span>
          <el-badge v-if="unreadCount > 0" :value="unreadCount" class="badge" />
        </el-menu-item>
        <el-menu-item index="/profile">
          <el-icon><User /></el-icon>
          <span>个人中心</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <!-- 主内容区 -->
    <el-container>
      <!-- 顶栏 -->
      <el-header class="topbar">
        <div class="topbar-title">{{ pageTitle }}</div>
        <div class="topbar-right">
          <el-tag type="success" effect="plain" style="margin-right:12px">
            {{ userStore.nickname || userStore.username }}
          </el-tag>
          <el-button size="small" @click="logout">退出</el-button>
        </div>
      </el-header>

      <!-- 内容 -->
      <el-main class="main-content">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getUnread } from '@/api/alert'

const route     = useRoute()
const router    = useRouter()
const userStore = useUserStore()
const unreadCount = ref(0)

const activeMenu = computed(() => route.path)
const pageTitle  = computed(() => {
  const map = {
    '/':        '首页概览',
    '/monitor': '实时监测',
    '/weekly':  '周趋势图表',
    '/report':  '健康报告',
    '/alert':   '预警记录',
    '/profile': '个人中心'
  }
  return map[route.path] || '健康监测系统'
})

onMounted(async () => {
  try {
    const res = await getUnread()
    unreadCount.value = res.data?.length || 0
  } catch {}
})

function logout() {
  userStore.logout()
  router.push('/auth/login')
}
</script>

<style scoped>
.main-layout { height: 100vh; }

.sidebar {
  background: #001529;
  display: flex;
  flex-direction: column;
}
.sidebar-logo {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 20px;
  font-size: 18px;
  font-weight: 700;
  color: #fff;
  background: #000c17;
}
.sidebar-logo span:first-child { font-size: 24px; }

.el-menu { border-right: none; flex: 1; }
.badge { margin-left: 8px; }

.topbar {
  background: #fff;
  border-bottom: 1px solid #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  box-shadow: 0 1px 4px rgba(0,21,41,.08);
}
.topbar-title { font-size: 17px; font-weight: 600; }
.topbar-right { display: flex; align-items: center; }

.main-content { background: #f0f2f5; padding: 24px; overflow-y: auto; }
</style>