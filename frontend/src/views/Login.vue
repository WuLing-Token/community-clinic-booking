<template>
  <div class="login">
    <section class="brand">
      <p>社区门诊</p>
      <h1>预约挂号</h1>
      <span>分时段号源 · 候诊叫号 · 慢病复诊提醒</span>
    </section>
    <section class="panel">
      <h2>登录</h2>
      <el-form :model="form" @submit.prevent="submit">
        <el-form-item>
          <el-input v-model="form.username" placeholder="用户名" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.password" type="password" show-password placeholder="密码" @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" class="full" :loading="loading" @click="submit">登录</el-button>
      </el-form>
      <div class="quick">
        <el-button text @click="fill('patient_wang', 'patient123')">患者</el-button>
        <el-button text @click="fill('doctor_zhang', 'doctor123')">医生</el-button>
        <el-button text @click="fill('admin', 'admin123')">管理员</el-button>
      </div>
      <router-link to="/register">没有账号？注册患者</router-link>
    </section>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { saveSession } from '../api/http'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'patient_wang', password: 'patient123' })

function fill(username, password) {
  form.username = username
  form.password = password
}

async function submit() {
  loading.value = true
  try {
    const res = await http.post('/auth/login', form)
    saveSession(res.data)
    const home = { PATIENT: '/patient/home', DOCTOR: '/doctor/queue', ADMIN: '/admin/dashboard' }
    router.push(home[res.data.role] || '/')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login { min-height: 100vh; display: grid; grid-template-columns: 1.1fr 1fr; }
.brand { background: #0a4f4a; color: #f4fffd; padding: 72px; display: flex; flex-direction: column; justify-content: flex-end; }
.brand p { margin: 0; letter-spacing: 0.2em; }
.brand h1 { font-size: 48px; margin: 8px 0; }
.panel { display: flex; flex-direction: column; justify-content: center; padding: 48px; background: #fff; }
.full { width: 100%; }
.quick { margin: 8px 0 16px; }
@media (max-width: 800px) {
  .login { grid-template-columns: 1fr; }
  .brand { padding: 32px; }
  .brand h1 { font-size: 32px; }
}
</style>
