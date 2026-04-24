<template>
  <el-form :model="form" :rules="rules" ref="formRef" @submit.prevent="handleLogin">
    <el-form-item prop="username">
      <el-input v-model="form.username" placeholder="用户名" size="large" prefix-icon="User" />
    </el-form-item>
    <el-form-item prop="password">
      <el-input v-model="form.password" placeholder="密码" type="password" size="large"
                prefix-icon="Lock" show-password @keyup.enter="handleLogin" />
    </el-form-item>
    <el-button type="primary" size="large" style="width:100%;margin-top:8px"
               :loading="loading" @click="handleLogin">
      登 录
    </el-button>
    <div style="text-align:center;margin-top:16px;color:#909399;font-size:14px">
      没有账号？
      <router-link to="/auth/register" style="color:#409eff">立即注册</router-link>
    </div>
  </el-form>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'

const router    = useRouter()
const userStore = useUserStore()
const formRef   = ref()
const loading   = ref(false)

const form = reactive({ username: '', password: '' })
const rules = {
  username: [{ required: true, message: '请输入用户名' }],
  password: [{ required: true, message: '请输入密码' }]
}

async function handleLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    await userStore.doLogin(form)
    ElMessage.success('登录成功')
    router.push('/')
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}
</script>