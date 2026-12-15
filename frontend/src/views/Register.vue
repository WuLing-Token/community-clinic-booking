<template>
  <div class="wrap">
    <el-card class="card">
      <h2>患者注册</h2>
      <el-form :model="form" label-width="72px" @submit.prevent="submit">
        <el-form-item label="用户名"><el-input v-model="form.username" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="手机"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="性别">
          <el-select v-model="form.sex" placeholder="请选择">
            <el-option label="男" value="男" />
            <el-option label="女" value="女" />
          </el-select>
        </el-form-item>
        <el-form-item label="年龄"><el-input-number v-model="form.age" :min="0" :max="120" /></el-form-item>
        <el-button type="primary" :loading="loading" @click="submit">注册并登录</el-button>
        <router-link to="/login" class="back">返回登录</router-link>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../api/http'
import { useSessionStore } from '../stores/session'

const router = useRouter()
const session = useSessionStore()
const loading = ref(false)
const form = reactive({ username: '', password: '', realName: '', phone: '', sex: '男', age: 30 })

async function submit() {
  loading.value = true
  try {
    const res = await http.post('/auth/register', form)
    session.setSession(res.data)
    router.push('/patient/home')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.wrap { min-height: 100vh; display: grid; place-items: center; padding: 24px; }
.card { width: min(480px, 100%); }
.back { margin-left: 12px; color: #0e7c74; }
</style>
