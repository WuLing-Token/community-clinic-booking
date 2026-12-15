import { createRouter, createWebHistory } from 'vue-router'
import { ROLE_HOME, useSessionStore } from '../stores/session'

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
        { path: 'home', component: () => import('../views/patient/Home.vue'), meta: { title: '首页' } },
        { path: 'triage', component: () => import('../views/patient/Triage.vue'), meta: { title: '症状分诊' } },
        { path: 'departments', component: () => import('../views/patient/Departments.vue'), meta: { title: '选科室' } },
        { path: 'departments/:id', component: () => import('../views/patient/DeptDoctors.vue'), meta: { title: '选医生' } },
        { path: 'doctors/:id', component: () => import('../views/patient/DoctorSchedule.vue'), meta: { title: '选号' } },
        { path: 'appointments', component: () => import('../views/patient/Appointments.vue'), meta: { title: '我的预约' } },
        { path: 'pay/:id', component: () => import('../views/patient/Pay.vue'), meta: { title: '模拟支付' } },
        { path: 'queue/:id', component: () => import('../views/patient/Queue.vue'), meta: { title: '候诊进度' } },
        { path: 'visitors', component: () => import('../views/patient/Visitors.vue'), meta: { title: '就诊人' } },
        { path: 'messages', component: () => import('../views/patient/Messages.vue'), meta: { title: '消息中心' } }
      ]
    },
    {
      path: '/doctor',
      component: () => import('../layouts/DoctorLayout.vue'),
      meta: { role: 'DOCTOR' },
      redirect: '/doctor/queue',
      children: [
        { path: 'queue', component: () => import('../views/doctor/Today.vue'), meta: { title: '当日接诊' } },
        { path: 'schedules', component: () => import('../views/doctor/Schedules.vue'), meta: { title: '我的排班' } }
      ]
    },
    {
      path: '/admin',
      component: () => import('../layouts/AdminLayout.vue'),
      meta: { role: 'ADMIN' },
      redirect: '/admin/dashboard',
      children: [
        { path: 'dashboard', component: () => import('../views/admin/Dashboard.vue'), meta: { title: '统计看板' } },
        { path: 'departments', component: () => import('../views/admin/Departments.vue'), meta: { title: '科室管理' } },
        { path: 'doctors', component: () => import('../views/admin/Doctors.vue'), meta: { title: '医生管理' } },
        { path: 'templates', component: () => import('../views/admin/Templates.vue'), meta: { title: '周模板排班' } },
        { path: 'schedules', component: () => import('../views/admin/Schedules.vue'), meta: { title: '排班与号源' } },
        { path: 'rules', component: () => import('../views/admin/Rules.vue'), meta: { title: '分诊规则' } },
        { path: 'users', component: () => import('../views/admin/Users.vue'), meta: { title: '用户' } },
        { path: 'appointments', component: () => import('../views/admin/Records.vue'), meta: { title: '挂号记录' } }
      ]
    }
  ]
})

router.beforeEach((to) => {
  const session = useSessionStore()
  const role = to.matched.find((record) => record.meta.role)?.meta.role
  if (!role) {
    if (session.user && (to.path === '/login' || to.path === '/register' || to.path === '/')) {
      return ROLE_HOME[session.user.role] || '/login'
    }
    return true
  }
  if (!session.token || !session.user) return '/login'
  if (session.user.role !== role) return ROLE_HOME[session.user.role] || '/login'
  return true
})

export default router
