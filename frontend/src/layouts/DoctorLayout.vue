<template>
  <div class="shell">
    <aside>
      <div class="aside-brand">
        <strong>医生工作站</strong>
        <p>{{ session.realName }}</p>
      </div>
      <nav class="side-nav">
        <router-link to="/doctor/queue">当日接诊</router-link>
        <router-link to="/doctor/schedules">我的排班</router-link>
      </nav>
      <button type="button" class="aside-logout" @click="logout">退出登录</button>
    </aside>
    <main>
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { useSessionStore } from '../stores/session'
import { useRealtime } from '../composables/useRealtime'

const router = useRouter()
const session = useSessionStore()
useRealtime()

function logout() {
  session.logout()
  router.push('/login')
}
</script>

<style scoped>
.shell { min-height: 100vh; display: grid; grid-template-columns: 220px minmax(0, 1fr); }
aside {
  position: sticky;
  top: 0;
  height: 100vh;
  background: #14332f;
  color: #f4fffd;
  padding: 24px 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.aside-brand strong { font-size: 18px; display: block; }
.aside-brand p { margin: 6px 0 8px; color: #9dccc6; font-size: 13px; }
.side-nav { display: flex; flex-direction: column; gap: 6px; }
.side-nav a, .aside-logout {
  text-align: left;
  color: #e7f6f3;
  background: transparent;
  border: 0;
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 14px;
  cursor: pointer;
}
.side-nav a.router-link-active { background: rgba(255, 255, 255, 0.14); color: #fff; font-weight: 600; }
.aside-logout { margin-top: auto; color: #b7d4cf; }
main { padding: 22px 24px 40px; min-width: 0; }
@media (max-width: 859px) {
  .shell { display: block; }
  aside {
    position: sticky;
    top: 0;
    z-index: 20;
    height: auto;
    padding: 10px 14px;
    display: grid;
    grid-template-columns: 1fr auto;
    grid-template-areas: "brand logout" "nav nav";
    align-items: center;
    gap: 8px;
  }
  .aside-brand { grid-area: brand; display: flex; align-items: baseline; gap: 8px; min-width: 0; }
  .aside-brand strong { font-size: 16px; }
  .aside-brand p { margin: 0; font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .aside-logout {
    grid-area: logout;
    margin-top: 0;
    padding: 5px 10px;
    font-size: 12px;
    border: 1px solid rgba(255, 255, 255, 0.24);
  }
  .side-nav {
    grid-area: nav;
    flex-direction: row;
    gap: 6px;
    overflow-x: auto;
    scrollbar-width: none;
  }
  .side-nav::-webkit-scrollbar { display: none; }
  .side-nav a {
    flex: none;
    white-space: nowrap;
    padding: 6px 12px;
    font-size: 13px;
    background: rgba(255, 255, 255, 0.06);
  }
  .side-nav a.router-link-active { background: rgba(255, 255, 255, 0.2); }
  main { padding: 14px 12px 32px; overflow-x: hidden; }
}
</style>
