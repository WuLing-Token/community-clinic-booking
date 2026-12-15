<template>
  <div class="shell">
    <aside>
      <strong>门诊管理</strong>
      <router-link to="/admin/dashboard">统计</router-link>
      <router-link to="/admin/departments">科室</router-link>
      <router-link to="/admin/doctors">医生</router-link>
      <router-link to="/admin/templates">周模板</router-link>
      <router-link to="/admin/schedules">排班发布</router-link>
      <router-link to="/admin/rules">分诊规则</router-link>
      <router-link to="/admin/users">用户</router-link>
      <router-link to="/admin/appointments">挂号记录</router-link>
      <el-button text @click="logout">退出</el-button>
    </aside>
    <main><router-view /></main>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { clearSession } from '../api/http'

const router = useRouter()
function logout() {
  clearSession()
  router.push('/login')
}
</script>

<style scoped>
.shell { min-height: 100vh; display: grid; grid-template-columns: 200px 1fr; }
aside { background: #14332f; color: #f4fffd; padding: 20px; display: flex; flex-direction: column; gap: 12px; }
aside a.router-link-active { color: #8ee0d6; }
main { padding: 20px; }
button.el-button { color: #f4fffd; }
@media (max-width: 800px) { .shell { grid-template-columns: 1fr; } }
</style>
