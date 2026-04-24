<template>
  <div class="alert-view">
    <div class="page-header">
      <h2>预警记录</h2>
      <el-button @click="markRead" :disabled="!alerts.length">全部标为已读</el-button>
    </div>

    <div class="card">
      <el-table :data="alerts" v-loading="loading" empty-text="暂无预警记录">
        <el-table-column label="时间" width="180">
          <template #default="{ row }">{{ fmtTime(row.alertTime) }}</template>
        </el-table-column>
        <el-table-column label="类型" width="100">
          <template #default="{ row }">
            <el-tag :type="typeMap[row.alertType]" size="small">{{ typeLabel[row.alertType] || row.alertType }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="数值" prop="alertValue" width="180" />
        <el-table-column label="描述" prop="alertMsg" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.isRead ? 'info' : 'danger'" size="small">
              {{ row.isRead ? '已读' : '未读' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAlerts, markAllRead } from '@/api/alert'
import { ElMessage } from 'element-plus'

const alerts  = ref([])
const loading = ref(false)

const typeMap   = { danger:'danger', warning:'warning' }
const typeLabel = { danger:'危险', warning:'警告' }

function fmtTime(t) {
  return t ? new Date(t).toLocaleString('zh-CN') : '--'
}

async function loadAlerts() {
  loading.value = true
  try { const res = await getAlerts(); alerts.value = res.data } catch {}
  finally { loading.value = false }
}

async function markRead() {
  try { await markAllRead(); await loadAlerts(); ElMessage.success('已全部标为已读') } catch {}
}

onMounted(loadAlerts)
</script>

<style scoped>
.alert-view { display: flex; flex-direction: column; gap: 16px; }
.page-header { display: flex; justify-content: space-between; align-items: center; }
.page-header h2 { font-size: 18px; font-weight: 700; }
.card { background:#fff; border-radius:12px; padding:20px; box-shadow:0 2px 8px rgba(0,0,0,.06); }
</style>