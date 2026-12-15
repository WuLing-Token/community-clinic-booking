import { createRouter, createWebHistory } from 'vue-router'
import { currentUser } from '../api/http'

const placeholder = () => import('../views/Placeholder.vue')

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: () => import('../views/Login.vue') },
    { path: '/register', component: () => import('../views/Register.vue') },
    {
      path: '/patient',
      component: () => import('../layouts/PatientLayout.vue'),
      meta: { role: 'PATIENT' },
      redirect: '/patient/home',
      children: [
        { path: 'home', component: placeholder, meta: { title: '首页' } },
        { path: 'triage', component: placeholder, meta: { title: '症状分诊' } },
        { path: 'departments', component: placeholder, meta: { title: '科室与号源' } },
        { path: 'doctors/:id', component: placeholder, meta: { title: '医生排班' } },
        { path: 'appointments', component: placeholder, meta: { title: '我的挂号' } },
        { path: 'pay/:id', component: placeholder, meta: { title: '模拟支付' } },
        { path: 'visitors', component: placeholder, meta: { title: '就诊人' } },
        { path: 'messages', component: placeholder, meta: { title: '消息' } }
      ]
    },
    {
      path: '/doctor',
      component: () => import('../layouts/DoctorLayout.vue'),
      meta: { role: 'DOCTOR' },
      redirect: '/doctor/queue',
      children: [
        { path: 'queue', component: placeholder, meta: { title: '今日接诊' } },
        { path: 'schedules', component: placeholder, meta: { title: '我的排班' } }
      ]
    },
    {
      path: '/admin',
      component: () => import('../layouts/AdminLayout.vue'),
      meta: { role: 'ADMIN' },
      redirect: '/admin/dashboard',
      children: [
        { path: 'dashboard', component: placeholder, meta: { title: '统计' } },
        { path: 'departments', component: placeholder, meta: { title: '科室' } },
        { path: 'doctors', component: placeholder, meta: { title: '医生' } },
        { path: 'templates', component: placeholder, meta: { title: '周模板' } },
        { path: 'schedules', component: placeholder, meta: { title: '排班发布' } },
        { path: 'rules', component: placeholder, meta: { title: '分诊规则' } },
        { path: 'users', component: placeholder, meta: { title: '用户' } },
        { path: 'appointments', component: placeholder, meta: { title: '挂号记录' } }
      ]
    }
  ]
})

const homeOf = {
  PATIENT: '/patient/home',
  DOCTOR: '/doctor/queue',
  ADMIN: '/admin/dashboard'
}

router.beforeEach((to) => {
  const user = currentUser()
  const role = to.matched.find((record) => record.meta.role)?.meta.role
  if (!role) {
    if (user && (to.path === '/login' || to.path === '/register')) {
      return homeOf[user.role] || '/login'
    }
    return true
  }
  if (!user) return '/login'
  if (user.role !== role) return homeOf[user.role] || '/login'
  return true
})

export default router
