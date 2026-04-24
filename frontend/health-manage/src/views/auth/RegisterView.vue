<template>
  <el-form :model="form" :rules="rules" ref="formRef">
    <el-form-item prop="username">
      <el-input v-model="form.username" placeholder="用户名（3-20位）" size="large" prefix-icon="User" />
    </el-form-item>
    <el-form-item prop="password">
      <el-input v-model="form.password" placeholder="密码（6-30位）" type="password"
                size="large" prefix-icon="Lock" show-password />
    </el-form-item>
    <el-form-item prop="nickname">
      <el-input v-model="form.nickname" placeholder="昵称（选填）" size="large" prefix-icon="Smile" />
    </el-form-item>
    <el-form-item prop="age">
      <el-input-number v-model="form.age" placeholder="年龄" :min="1" :max="120"
                       size="large" style="width:100%" controls-position="right" />
    </el-form-item>
    <el-form-item prop="gender">
      <el-radio-group v-model="form.gender" size="large">
        <el-radio :value="0">未知</el-radio>
        <el-radio :value="1">男</el-radio>
        <el-radio :value="2">女</el-radio>
      </el-radio-group>
    </el-form-item>
    <el-button type="primary" size="large" style="width:100%;margin-top:8px"
               :loading="loading" @click="handleRegister">
      注 册
    </el-button>
    <div style="text-align:center;margin-top:16px;color:#909399;font-size:14px">
      已有账号？
      <router-link to="/auth/login" style="color:#409eff">立即登录</router-link>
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

const form = reactive({ username: '', password: '', nickname: '', age: null, gender: 0 })
const rules = {
  username: [
    { required: true, message: '请输入用户名' },
    { min: 3, max: 20, message: '用户名长度3-20位' }
  ],
  password: [
    { required: true, message: '请输入密码' },
    { min: 6, max: 30, message: '密码长度6-30位' }
  ]
}

async function handleRegister() {
  await formRef.value.validate()
  loading.value = true
  try {
    await userStore.doRegister(form)
    ElMessage.success('注册成功，已自动登录')
    router.push('/')
  } catch {
  } finally {
    loading.value = false
  }
}
</script>