<template>
  <div class="register">
    <section class="brand">
      <p>社区门诊</p>
      <h1>患者注册</h1>
      <span>创建账号后可在线预约、管理就诊人与接收叫号提醒</span>
    </section>
    <section class="panel">
      <div class="form-box">
        <h2>注册新账号</h2>
        <el-form :model="form" label-width="64px" @submit.prevent="submit">
          <el-form-item label="用户名"><el-input v-model="form.username" placeholder="请输入用户名" /></el-form-item>
          <el-form-item label="密码"><el-input v-model="form.password" type="password" show-password placeholder="至少 6 位" /></el-form-item>
          <el-form-item label="姓名"><el-input v-model="form.realName" placeholder="请输入真实姓名" /></el-form-item>
          <el-form-item label="手机"><el-input v-model="form.phone" placeholder="请输入手机号" /></el-form-item>
          <el-form-item label="性别">
            <el-select v-model="form.sex" placeholder="请选择" style="width: 100%">
              <el-option label="男" value="男" />
              <el-option label="女" value="女" />
            </el-select>
          </el-form-item>
          <el-form-item label="年龄"><el-input-number v-model="form.age" :min="0" :max="120" style="width: 100%" /></el-form-item>
          <div class="actions">
            <el-button type="primary" class="submit-btn" :loading="loading" @click="submit">注册并登录</el-button>
            <router-link to="/login" class="back">返回登录</router-link>
          </div>
        </el-form>
      </div>
    </section>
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
.register { min-height: 100vh; display: grid; grid-template-columns: 1.05fr 1fr; }
.brand {
  background: #0a4f4a;
  color: #f4fffd;
  padding: 72px;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}
.brand p { margin: 0; letter-spacing: 0.2em; }
.brand h1 { font-size: 44px; margin: 8px 0; }
.panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px 48px;
  background: #fff;
}
.form-box { width: min(440px, 100%); }
.form-box h2 { margin-bottom: 20px; font-size: 24px; }
.actions { display: flex; align-items: center; gap: 16px; margin-top: 8px; }
.submit-btn { flex: 1; }
.back { color: var(--brand); white-space: nowrap; font-size: 14px; }
@media (max-width: 859px) {
  .register { grid-template-columns: 1fr; align-content: start; min-height: 100vh; background: #fff; }
  .brand { padding: 26px 20px; }
  .brand h1 { font-size: 28px; }
  .panel { padding: 24px 16px 32px; align-items: flex-start; }
  .form-box h2 { font-size: 20px; margin-bottom: 16px; }
}
</style>
