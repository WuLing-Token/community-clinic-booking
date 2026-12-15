<template>
  <div class="shell">
    <aside>
      <div>
        <strong>门诊管理</strong>
        <p>{{ session.realName || '管理员' }}</p>
      </div>
      <router-link v-for="item in links" :key="item.to" :to="item.to">{{ item.label }}</router-link>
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

const router = useRouter()
const session = useSessionStore()
const links = [
  { to: '/admin/dashboard', label: '统计看板' },
  { to: '/admin/departments', label: '科室管理' },
  { to: '/admin/doctors', label: '医生管理' },
  { to: '/admin/templates', label: '周模板' },
  { to: '/admin/schedules', label: '排班与号源' },
  { to: '/admin/rules', label: '分诊规则' },
  { to: '/admin/users', label: '用户' },
  { to: '/admin/appointments', label: '挂号记录' }
]

function logout() {
  session.logout()
  router.push('/login')
}
</script>

<style scoped>
.shell { min-height: 100vh; display: grid; grid-template-columns: 220px 1fr; }
aside {
  background: #102421;
  color: #f4fffd;
  padding: 24px 18px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
aside strong { font-size: 18px; }
aside p { margin: 6px 0 16px; color: #9dccc6; font-size: 13px; }
aside a, aside button {
  text-align: left;
  color: #e7f6f3;
  background: transparent;
  border: 0;
  border-radius: 8px;
  padding: 9px 12px;
  font-size: 14px;
  cursor: pointer;
}
aside a.router-link-active { background: rgba(255, 255, 255, 0.12); }
aside button { margin-top: auto; color: #b7d4cf; }
main { padding: 22px 24px 40px; min-width: 0; }
@media (max-width: 900px) {
  .shell { grid-template-columns: 1fr; }
  aside button { margin-top: 8px; }
}
</style>
