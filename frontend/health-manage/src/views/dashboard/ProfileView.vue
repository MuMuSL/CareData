<template>
  <div class="profile-view">
    <div class="page-header"><h2>个人中心</h2></div>

    <el-row :gutter="16">
      <!-- 个人信息编辑 -->
      <el-col :span="14">
        <div class="card">
          <div class="card-title">个人信息</div>
          <el-form :model="form" label-width="80px" v-if="!loading">
            <el-form-item label="用户名">
              <el-input :value="form.username" disabled />
            </el-form-item>
            <el-form-item label="昵称">
              <el-input v-model="form.nickname" placeholder="请输入昵称" />
            </el-form-item>
            <el-form-item label="年龄">
              <el-input-number v-model="form.age" :min="1" :max="120" controls-position="right" style="width:100%" />
            </el-form-item>
            <el-form-item label="性别">
              <el-radio-group v-model="form.gender">
                <el-radio :value="0">未知</el-radio>
                <el-radio :value="1">男</el-radio>
                <el-radio :value="2">女</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="save">保存修改</el-button>
            </el-form-item>
          </el-form>
          <el-skeleton v-else :rows="5" animated />
        </div>
      </el-col>

      <!-- 头像 & 账号信息 -->
      <el-col :span="10">
        <div class="card avatar-card">
          <el-avatar :size="80" style="background:#409eff;font-size:32px">
            {{ avatarText }}
          </el-avatar>
          <div class="user-info">
            <div class="user-name">{{ form.nickname || form.username }}</div>
            <div class="user-sub">用户名：{{ form.username }}</div>
            <div class="user-sub">性别：{{ genderLabel[form.gender] }}</div>
            <div class="user-sub">年龄：{{ form.age || '--' }} 岁</div>
          </div>
        </div>

        <!-- 健康提示卡 -->
        <div class="card tip-card" style="margin-top:16px">
          <div class="card-title">健康参考标准</div>
          <el-descriptions :column="1" size="small" border>
            <el-descriptions-item label="正常心率">60 - 100 BPM</el-descriptions-item>
            <el-descriptions-item label="偏快心率">100 - 120 BPM</el-descriptions-item>
            <el-descriptions-item label="危险心率">> 120 或 < 50 BPM</el-descriptions-item>
            <el-descriptions-item label="正常血氧">≥ 95 %</el-descriptions-item>
            <el-descriptions-item label="偏低血氧">90 - 95 %</el-descriptions-item>
            <el-descriptions-item label="危险血氧">< 90 %</el-descriptions-item>
          </el-descriptions>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { getProfile, updateProfile } from '@/api/user'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'

const userStore = useUserStore()
const loading = ref(true)
const saving  = ref(false)
const form    = ref({ username:'', nickname:'', age: null, gender: 0 })

const genderLabel = { 0:'未知', 1:'男', 2:'女' }
const avatarText = computed(() => (form.value.nickname || form.value.username || '?')[0].toUpperCase())

onMounted(async () => {
  try {
    const res = await getProfile()
    form.value = res.data
  } catch {} finally {
    loading.value = false
  }
})

async function save() {
  saving.value = true
  try {
    const res = await updateProfile(form.value)
    form.value = res.data
    // 同步 store 昵称
    userStore.nickname = res.data.nickname
    localStorage.setItem('nickname', res.data.nickname)
    ElMessage.success('保存成功')
  } catch {} finally {
    saving.value = false
  }
}
</script>

<style scoped>
.profile-view { display: flex; flex-direction: column; gap: 16px; }
.page-header h2 { font-size: 18px; font-weight: 700; }
.card { background:#fff; border-radius:12px; padding:24px; box-shadow:0 2px 8px rgba(0,0,0,.06); }
.card-title { font-size: 15px; font-weight: 700; margin-bottom: 20px; }

.avatar-card { display: flex; align-items: center; gap: 20px; }
.user-name { font-size: 20px; font-weight: 700; margin-bottom: 6px; }
.user-sub  { font-size: 13px; color: #909399; margin-top: 4px; }
</style>