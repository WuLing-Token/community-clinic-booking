<template>
  <div class="patient-app">
    <div class="frame">
      <header>
        <strong>社区门诊</strong>
        <span>{{ title }}</span>
        <button type="button" @click="logout">退出</button>
      </header>
      <main>
        <router-view />
      </main>
      <nav class="tabbar">
        <router-link to="/patient/home">
          <el-icon><House /></el-icon>
          <span>首页</span>
        </router-link>
        <router-link to="/patient/departments">
          <el-icon><FirstAidKit /></el-icon>
          <span>挂号</span>
        </router-link>
        <router-link to="/patient/appointments">
          <el-icon><Tickets /></el-icon>
          <span>预约</span>
        </router-link>
        <router-link to="/patient/messages">
          <el-badge :value="session.unread" :hidden="!session.unread" :max="99">
            <el-icon><Bell /></el-icon>
          </el-badge>
          <span>消息</span>
        </router-link>
        <router-link to="/patient/visitors">
          <el-icon><User /></el-icon>
          <span>就诊人</span>
        </router-link>
      </nav>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bell, FirstAidKit, House, Tickets, User } from '@element-plus/icons-vue'
import { useSessionStore } from '../stores/session'
import { useRealtime } from '../composables/useRealtime'

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const title = computed(() => route.meta.title || '社区门诊')

useRealtime()

function logout() {
  session.logout()
  router.push('/login')
}
</script>

<style scoped>
.patient-app { min-height: 100vh; background: #d5e4e0; }
.frame {
  width: min(480px, 100%);
  min-height: 100vh;
  margin: 0 auto;
  background: var(--bg);
  position: relative;
  box-shadow: 0 0 0 1px rgba(14, 124, 116, 0.08);
}
header {
  position: sticky;
  top: 0;
  z-index: 10;
  display: grid;
  grid-template-columns: auto 1fr auto;
  align-items: center;
  gap: 10px;
  padding: 12px 16px;
  background: #fff;
  border-bottom: 1px solid var(--line);
}
header strong { color: var(--brand-dark); }
header span { text-align: center; font-weight: 650; }
header button { border: 0; background: transparent; color: var(--muted); }
main { padding: 14px 14px 92px; }
.tabbar {
  position: fixed;
  left: 50%;
  transform: translateX(-50%);
  width: min(480px, 100%);
  bottom: 0;
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  background: #fff;
  border-top: 1px solid var(--line);
  padding-bottom: env(safe-area-inset-bottom);
  z-index: 20;
}
.tabbar a {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 8px 0 10px;
  color: var(--muted);
  font-size: 11px;
}
.tabbar a.router-link-active { color: var(--brand); font-weight: 650; }
.tabbar .el-icon { font-size: 18px; }
</style>
