<template>
  <div class="patient-app">
    <aside class="patient-rail">
      <div class="rail-brand">
        <strong>社区门诊</strong>
        <p>{{ session.realName || '患者' }} · 患者服务</p>
      </div>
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
    </aside>
    <div class="patient-workspace">
      <header class="topbar">
        <strong class="mobile-brand">社区门诊</strong>
        <span class="page-title">{{ title }}</span>
        <div class="topbar-actions">
          <span class="user-chip">{{ session.realName || '患者' }}</span>
          <button type="button" class="logout-btn" @click="logout">退出</button>
        </div>
      </header>
      <main class="patient-main">
        <div class="patient-container">
          <router-view />
        </div>
      </main>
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
.patient-app {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 228px minmax(0, 1fr);
  background: var(--bg);
}
.patient-rail {
  position: sticky;
  top: 0;
  height: 100vh;
  background: #0f3f3b;
  color: #f4fffd;
  padding: 24px 16px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.rail-brand strong { display: block; font-size: 19px; letter-spacing: 0.04em; }
.rail-brand p { margin-top: 6px; color: #9dccc6; font-size: 13px; }
.tabbar {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.tabbar a {
  display: flex;
  flex-direction: row;
  align-items: center;
  gap: 10px;
  padding: 11px 14px;
  border-radius: 10px;
  color: #dff5f1;
  font-size: 14px;
  transition: background 0.15s ease;
}
.tabbar a:hover { background: rgba(255, 255, 255, 0.08); }
.tabbar a.router-link-active {
  background: rgba(255, 255, 255, 0.16);
  color: #fff;
  font-weight: 650;
}
.tabbar .el-icon { font-size: 18px; }
.patient-workspace { min-width: 0; display: flex; flex-direction: column; }
.topbar {
  position: sticky;
  top: 0;
  z-index: 10;
  height: 60px;
  padding: 0 28px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  background: #fff;
  border-bottom: 1px solid var(--line);
}
.mobile-brand { display: none; color: var(--brand-dark); }
.page-title { font-size: 18px; font-weight: 650; }
.topbar-actions { display: flex; align-items: center; gap: 12px; }
.user-chip { color: var(--muted); font-size: 13px; }
.logout-btn {
  border: 1px solid var(--line);
  background: #fff;
  color: var(--ink);
  border-radius: 8px;
  padding: 6px 12px;
  font-size: 13px;
  cursor: pointer;
}
.logout-btn:hover { border-color: var(--brand); color: var(--brand); }
.patient-main { padding: 24px 28px 40px; min-width: 0; }
.patient-container { max-width: 1160px; margin: 0 auto; width: 100%; }

@media (max-width: 859px) {
  .patient-app { display: block; }
  .patient-rail { display: contents; }
  .rail-brand { display: none; }
  .topbar {
    height: auto;
    padding: 12px 16px;
    display: grid;
    grid-template-columns: auto 1fr auto;
    align-items: center;
  }
  .mobile-brand { display: block; }
  .page-title { text-align: center; font-size: 16px; }
  .user-chip { display: none; }
  .logout-btn { border: 0; background: transparent; padding: 0; color: var(--muted); font-size: 14px; }
  .patient-main { padding: 14px 14px 86px; }
  .tabbar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    width: 100%;
    display: grid;
    grid-template-columns: repeat(5, 1fr);
    gap: 0;
    background: #fff;
    border-top: 1px solid var(--line);
    padding-bottom: env(safe-area-inset-bottom);
    z-index: 20;
  }
  .tabbar a {
    flex-direction: column;
    gap: 2px;
    padding: 8px 0 10px;
    border-radius: 0;
    color: var(--muted);
    font-size: 11px;
  }
  .tabbar a:hover { background: transparent; }
  .tabbar a.router-link-active {
    background: transparent;
    color: var(--brand);
    font-weight: 650;
  }
}
</style>
