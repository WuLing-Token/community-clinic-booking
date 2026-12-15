<template>
  <div class="shell">
    <aside>
      <strong>医生工作站</strong>
      <router-link to="/doctor/queue">今日接诊</router-link>
      <router-link to="/doctor/schedules">我的排班</router-link>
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
aside { background: #14332f; color: #f4fffd; padding: 20px; display: flex; flex-direction: column; gap: 14px; }
aside a.router-link-active { color: #8ee0d6; }
main { padding: 20px; }
@media (max-width: 800px) { .shell { grid-template-columns: 1fr; } }
</style>
