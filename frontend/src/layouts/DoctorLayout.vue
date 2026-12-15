<template>
  <div class="shell">
    <aside>
      <div>
        <strong>医生工作站</strong>
        <p>{{ session.realName }}</p>
      </div>
      <router-link to="/doctor/queue">当日接诊</router-link>
      <router-link to="/doctor/schedules">我的排班</router-link>
      <button type="button" @click="logout">退出登录</button>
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
.shell { min-height: 100vh; display: grid; grid-template-columns: 220px 1fr; }
aside {
  background: #14332f;
  color: #f4fffd;
  padding: 24px 18px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
aside strong { font-size: 18px; }
aside p { margin: 6px 0 18px; color: #9dccc6; font-size: 13px; }
aside a, aside button {
  text-align: left;
  color: #e7f6f3;
  background: transparent;
  border: 0;
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 14px;
}
aside a.router-link-active { background: rgba(255, 255, 255, 0.12); color: #fff; }
aside button { margin-top: auto; color: #b7d4cf; cursor: pointer; }
main { padding: 22px 24px 40px; min-width: 0; }
@media (max-width: 800px) {
  .shell { grid-template-columns: 1fr; }
  aside button { margin-top: 8px; }
}
</style>
