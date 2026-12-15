<template>
  <div v-loading="loading">
    <section v-if="order && order.status === 'UNPAID'" class="pay">
      <p class="label">待支付</p>
      <h2>{{ money(order.regFee) }}</h2>
      <p class="clock" :class="{ danger: clock === '00:00' }">{{ clock }}</p>
      <p class="muted">请在倒计时结束前完成模拟支付，超时后号源会释放。</p>
      <ul>
        <li>{{ order.departmentName }} · {{ order.doctorName }}</li>
        <li>{{ order.workDate }} {{ order.periodLabel }} {{ hm(order.visitTime) }}-{{ hm(order.visitEndTime) }}</li>
        <li>就诊人 {{ order.visitorName }}</li>
        <li>单号 {{ order.appointmentNo }}</li>
      </ul>
      <el-button type="primary" class="full" :loading="acting" @click="pay">确认支付</el-button>
      <el-button class="full gap" :loading="acting" @click="cancel">取消订单</el-button>
    </section>

    <section v-else-if="order && order.status === 'BOOKED'" class="result">
      <h2>支付成功</h2>
      <p>号源已保留，请按就诊时间签到。</p>
      <el-button type="primary" @click="router.push('/patient/appointments')">查看预约</el-button>
    </section>

    <section v-else-if="order && order.status === 'CANCELLED'" class="result warn">
      <h2>号源已释放</h2>
      <p>{{ order.cancelReason === '支付超时' ? '支付超时，号源已退回。' : '订单已取消，号源已退回。' }}</p>
      <el-button type="primary" @click="router.push('/patient/departments')">重新选号</el-button>
    </section>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'
import { countdown, hm, money } from '../../utils/datetime'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const acting = ref(false)
const order = ref(null)
const clock = ref('--:--')
let timer = 0
let poll = 0
let loadTicket = 0

async function load() {
  const ticket = ++loadTicket
  const res = await http.get(`/patient/appointments/${route.params.id}`)
  if (ticket !== loadTicket) return
  order.value = res.data
  tick()
}

function tick() {
  if (!order.value || order.value.status !== 'UNPAID') return
  const left = countdown(order.value.holdExpireAt)
  clock.value = left.text
  if (left.expired) load().catch(() => {})
}

async function pay() {
  acting.value = true
  loadTicket += 1
  try {
    const res = await http.post(`/patient/appointments/${route.params.id}/pay`)
    order.value = res.data
    ElMessage.success('支付成功，预约已生效')
  } catch {
    await load().catch(() => {})
  } finally {
    acting.value = false
  }
}

async function cancel() {
  try {
    await ElMessageBox.confirm('取消后号源会立即释放。', '取消订单', { type: 'warning' })
  } catch {
    return
  }
  acting.value = true
  loadTicket += 1
  try {
    const res = await http.post(`/patient/appointments/${route.params.id}/cancel`, { reason: '放弃支付' })
    order.value = res.data
  } catch {
    await load().catch(() => {})
  } finally {
    acting.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    await load()
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
  timer = window.setInterval(tick, 1000)
  poll = window.setInterval(() => {
    if (order.value?.status === 'UNPAID') load().catch(() => {})
  }, 4000)
})

onUnmounted(() => {
  window.clearInterval(timer)
  window.clearInterval(poll)
})
</script>

<style scoped>
.pay, .result {
  background: #fff;
  border-radius: 18px;
  padding: 32px 36px;
  max-width: 560px;
  margin: 20px auto;
  border: 1px solid var(--line);
  text-align: center;
}
.label { color: var(--muted); }
.pay h2 { font-size: 40px; margin: 6px 0; }
.clock { font-size: 32px; letter-spacing: 0.08em; color: var(--brand-dark); margin: 8px 0; }
.clock.danger { color: #c45656; }
ul { list-style: none; padding: 0; margin: 16px 0; text-align: left; color: #35514d; }
li { padding: 8px 0; border-top: 1px solid var(--line); }
.full { width: 100%; }
.gap { margin-top: 8px; margin-left: 0 !important; }
.result h2 { margin-bottom: 8px; }
.result.warn h2 { color: #b88230; }
@media (max-width: 859px) {
  .pay, .result { max-width: none; margin: 0; padding: 22px 16px; }
}
</style>
