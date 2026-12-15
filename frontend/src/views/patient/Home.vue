<template>
  <div class="home" v-loading="loading">
    <section class="hero">
      <p>你好，{{ session.realName || '患者' }}</p>
      <h2>今天想挂哪个科？</h2>
      <span>分时段号源 · 到院签到 · 候诊叫号</span>
    </section>

    <el-alert
      v-for="item in risks"
      :key="item.id"
      class="gap"
      :type="item.noShowCount >= 3 ? 'error' : 'warning'"
      :closable="false"
      show-icon
      :title="item.noShowCount >= 3 ? '已限制预约' : '爽约限制提示'"
      :description="`${item.name}近 90 天爽约 ${item.noShowCount} 次，累计 3 次后将不能再预约。`"
    />

    <section v-if="current" class="card">
      <div class="card-top">
        <StatusTag :status="current.status" :passed="current.passed" :chronic="current.chronicRevisit" />
        <small>{{ current.appointmentNo }}</small>
      </div>
      <h3>{{ current.departmentName }} · {{ current.doctorName }}</h3>
      <p>{{ current.workDate }} {{ current.periodLabel }} {{ hm(current.visitTime) }}-{{ hm(current.visitEndTime) }}</p>
      <p class="muted">{{ current.visitorName }} · {{ current.location }} · {{ current.queueNo == null ? '未签到' : `排队号 ${current.queueNo}` }}</p>
      <div v-if="current.status === 'CHECKED_IN'" class="queue-line">
        前面还有 <b>{{ current.aheadCount ?? 0 }}</b> 人
        <span v-if="current.currentQueueNo">，当前叫号 {{ current.currentQueueNo }}</span>
      </div>
      <div class="actions">
        <el-button v-if="current.status === 'UNPAID'" type="primary" @click="go(`/patient/pay/${current.id}`)">去支付</el-button>
        <el-button v-if="canCheckIn(current)" type="primary" @click="checkIn(current)">签到</el-button>
        <el-button v-if="current.status === 'CHECKED_IN' || current.status === 'IN_VISIT'" type="primary" plain @click="go(`/patient/queue/${current.id}`)">候诊进度</el-button>
        <el-button plain @click="go('/patient/appointments')">全部预约</el-button>
      </div>
    </section>

    <section class="quick">
      <button type="button" @click="go('/patient/departments')">
        <b>预约挂号</b>
        <span>选科室、医生和号源</span>
      </button>
      <button type="button" @click="go('/patient/triage')">
        <b>症状分诊</b>
        <span>不确定挂哪一科</span>
      </button>
    </section>

    <h3 class="block-title">科室</h3>
    <div class="depts">
      <button v-for="item in departments" :key="item.id" type="button" @click="openDept(item)">
        <strong>{{ item.name }}</strong>
        <span>{{ item.location }}</span>
        <em>{{ money(item.regFee) }} · {{ item.doctorCount }} 位医生</em>
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../../api/http'
import StatusTag from '../../components/StatusTag.vue'
import { useSessionStore } from '../../stores/session'
import { hm, money, todayStr } from '../../utils/datetime'

const router = useRouter()
const session = useSessionStore()
const loading = ref(false)
const departments = ref([])
const appointments = ref([])
const visitors = ref([])

const risks = computed(() => visitors.value.filter((item) => item.noShowCount > 0))
const current = computed(() => {
  const active = ['UNPAID', 'BOOKED', 'CHECKED_IN', 'IN_VISIT']
  return appointments.value
    .filter((item) => active.includes(item.status))
    .sort((a, b) => `${a.workDate}T${a.visitTime}`.localeCompare(`${b.workDate}T${b.visitTime}`))[0]
})

function go(path) {
  router.push(path)
}

function openDept(item) {
  if (item.name === '急诊科') {
    ElMessage.warning('急诊请直接到急诊门口就诊，线上不放号')
    return
  }
  router.push(`/patient/departments/${item.id}`)
}

function canCheckIn(item) {
  return item.status === 'BOOKED' && item.workDate === todayStr()
}

async function checkIn(item) {
  try {
    await http.post(`/patient/appointments/${item.id}/check-in`)
    ElMessage.success('签到成功，请留意叫号')
    await load()
  } catch {
    // 拦截器已经提示
  }
}

async function load() {
  loading.value = true
  try {
    const [deptRes, apptRes, visitorRes] = await Promise.all([
      http.get('/catalog/departments'),
      http.get('/patient/appointments'),
      http.get('/patient/visitors')
    ])
    departments.value = deptRes.data || []
    appointments.value = apptRes.data || []
    visitors.value = visitorRes.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.hero {
  background: linear-gradient(155deg, #0a4f4a, #12887d 70%, #1aa396);
  color: #f4fffd;
  border-radius: 18px;
  padding: 22px 18px;
}
.hero p { letter-spacing: 0.08em; font-size: 13px; opacity: 0.85; }
.hero h2 { margin: 8px 0; font-size: 26px; }
.hero span { font-size: 13px; opacity: 0.9; }
.gap { margin-top: 12px; }
.card, .quick button, .depts button {
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 16px;
}
.card { margin-top: 12px; padding: 14px; }
.card-top { display: flex; justify-content: space-between; gap: 8px; align-items: center; }
.card-top small { color: var(--muted); }
.card h3 { margin: 10px 0 4px; font-size: 18px; }
.queue-line { margin-top: 8px; color: var(--brand-dark); }
.queue-line b { font-size: 20px; }
.actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.quick { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 12px; }
.quick button { text-align: left; padding: 14px; }
.quick b, .depts strong { display: block; }
.quick span, .depts span, .depts em { display: block; color: var(--muted); font-size: 12px; font-style: normal; }
.depts em { margin-top: 4px; }
.block-title { margin: 18px 0 10px; font-size: 16px; }
.depts { display: grid; gap: 8px; }
.depts button { text-align: left; padding: 12px 14px; }
.depts strong { font-size: 16px; }
</style>
