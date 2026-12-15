<template>
  <div class="shell">
    <header>
      <strong>社区门诊</strong>
      <nav>
        <router-link to="/patient/home">首页</router-link>
        <router-link to="/patient/triage">分诊</router-link>
        <router-link to="/patient/departments">科室</router-link>
        <router-link to="/patient/appointments">挂号</router-link>
        <router-link to="/patient/visitors">就诊人</router-link>
        <router-link to="/patient/messages">消息</router-link>
      </nav>
      <el-button text @click="logout">退出</el-button>
    </header>
    <main>
      <router-view />
    </main>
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
.shell { min-height: 100vh; }
header { display: flex; align-items: center; gap: 16px; padding: 12px 20px; background: #fff; border-bottom: 1px solid #e4eeec; }
nav { display: flex; gap: 14px; flex: 1; flex-wrap: wrap; }
nav a.router-link-active { color: #0e7c74; font-weight: 600; }
main { padding: 20px; max-width: 1080px; margin: 0 auto; }
</style>
