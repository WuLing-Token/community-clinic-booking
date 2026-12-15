<template>
  <div v-loading="loading">
    <div class="filters">
      <button v-for="item in APPOINTMENT_FILTERS" :key="item.value" type="button" :class="{ on: status === item.value }" @click="status = item.value; load()">
        {{ item.label }}
      </button>
    </div>
    <div class="card-grid">
      <article v-for="item in list" :key="item.id" class="card">
        <div class="top">
          <StatusTag :status="item.status" :passed="item.passed" :chronic="item.chronicRevisit" />
          <small>{{ item.appointmentNo }}</small>
        </div>
        <h3>{{ item.departmentName }} · {{ item.doctorName }}</h3>
        <p>{{ shortDate(item.workDate) }} {{ item.periodLabel }} {{ hm(item.visitTime) }}-{{ hm(item.visitEndTime) }}</p>
        <p class="muted">{{ item.visitorName }} · {{ item.location }} · {{ item.queueNo == null ? '未签到' : `排队号 ${item.queueNo}` }}</p>
        <p class="muted">{{ item.payStatusLabel }} · {{ money(item.regFee) }}</p>
        <p v-if="item.status === 'CHECKED_IN'">前面还有 {{ item.aheadCount ?? 0 }} 人</p>
        <div class="actions">
          <el-button v-if="item.status === 'UNPAID'" type="primary" size="small" @click="router.push(`/patient/pay/${item.id}`)">去支付</el-button>
          <el-button v-if="item.status === 'BOOKED' && item.workDate === today" type="primary" size="small" @click="checkIn(item)">签到</el-button>
          <el-button v-if="item.status === 'CHECKED_IN' || item.status === 'IN_VISIT'" size="small" @click="router.push(`/patient/queue/${item.id}`)">候诊进度</el-button>
          <el-button v-if="item.status === 'UNPAID' || item.status === 'BOOKED'" size="small" @click="openMove(item)">改约</el-button>
          <el-button v-if="item.status === 'UNPAID' || item.status === 'BOOKED'" size="small" @click="cancel(item)">取消</el-button>
        </div>
      </article>
    </div>
    <p v-if="!loading && !list.length" class="empty-copy">没有挂号记录</p>

    <el-dialog v-model="move.visible" title="改约" width="min(520px, 92vw)">
      <p class="muted">改约会释放原号源并占用新号源。待支付订单会重新计算 10 分钟支付时限；已支付不用重新付款。</p>
      <div class="dates">
        <button v-for="day in move.days" :key="day" type="button" :class="{ on: move.date === day }" @click="move.date = day; move.slotId = null">
          {{ day.slice(5) }}
        </button>
      </div>
      <div class="slots">
        <button
          v-for="slot in moveSlots"
          :key="slot.id"
          type="button"
          :disabled="slot.expired || slot.remaining <= 0"
          :class="{ on: move.slotId === slot.id, off: slot.expired || slot.remaining <= 0 }"
          @click="move.slotId = slot.id"
        >
          {{ hm(slot.startTime) }} {{ slot.expired ? '已过期' : slot.remaining <= 0 ? '已满' : `余${slot.remaining}` }}
        </button>
      </div>
      <template #footer>
        <el-button @click="move.visible = false">返回</el-button>
        <el-button type="primary" :disabled="!move.slotId" :loading="move.loading" @click="confirmMove">确认改约</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'
import StatusTag from '../../components/StatusTag.vue'
import { addDays, hm, money, shortDate, todayStr } from '../../utils/datetime'
import { APPOINTMENT_FILTERS } from '../../utils/dict'
import { onClinic } from '../../composables/useClinicEvents'

const router = useRouter()
const loading = ref(false)
const list = ref([])
const status = ref('')
const today = todayStr()
const move = reactive({ visible: false, loading: false, source: null, schedules: [], date: today, slotId: null, days: [] })
const moveSlots = computed(() => move.schedules.filter((item) => item.workDate === move.date).flatMap((item) => item.slots || []))

async function load() {
  loading.value = true
  try {
    const res = await http.get('/patient/appointments', { params: status.value ? { status: status.value } : {} })
    list.value = res.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

async function checkIn(item) {
  try {
    await http.post(`/patient/appointments/${item.id}/check-in`)
    ElMessage.success('签到成功')
    router.push(`/patient/queue/${item.id}`)
  } catch {
    // 拦截器已经提示
  }
}

async function cancel(item) {
  try {
    const { value } = await ElMessageBox.prompt('可以留空', '取消预约', {
      confirmButtonText: '确认取消',
      cancelButtonText: '返回',
      inputPlaceholder: '临时有事'
    })
    await http.post(`/patient/appointments/${item.id}/cancel`, { reason: value || '' })
    ElMessage.success('已取消，号源已释放')
    await load()
  } catch {
    // 取消对话框或接口错误
  }
}

async function openMove(item) {
  move.source = item
  move.slotId = null
  move.visible = true
  move.days = Array.from({ length: 7 }, (_, index) => addDays(today, index))
  move.date = move.days.includes(item.workDate) ? item.workDate : move.days[0]
  const res = await http.get(`/catalog/doctors/${item.doctorId}/schedules`, { params: { from: move.days[0], to: move.days[6] } })
  move.schedules = res.data || []
}

async function confirmMove() {
  move.loading = true
  try {
    const res = await http.post(`/patient/appointments/${move.source.id}/reschedule`, { slotId: move.slotId })
    move.visible = false
    if (res.data.status === 'UNPAID') {
      ElMessage.success('已改约，请继续支付')
      router.push(`/patient/pay/${res.data.id}`)
    } else {
      ElMessage.success('改约成功')
      await load()
    }
  } catch {
    // 拦截器已经提示
  } finally {
    move.loading = false
  }
}

onClinic('clinic-queue', () => load())
onMounted(load)
</script>

<style scoped>
.filters, .dates, .slots { display: flex; gap: 8px; overflow-x: auto; }
.filters { margin-bottom: 12px; }
.filters button, .dates button, .slots button {
  flex: none;
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 999px;
  padding: 6px 12px;
  cursor: pointer;
}
.filters button.on, .dates button.on, .slots button.on { background: var(--brand); color: #fff; border-color: var(--brand); }
.slots { flex-wrap: wrap; margin-top: 10px; }
.slots button.off { background: #eef1f0; color: #9aa8a6; }
.card-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}
.card { background: #fff; border: 1px solid var(--line); border-radius: 16px; padding: 16px; }
.top { display: flex; justify-content: space-between; gap: 8px; }
.top small, .muted { color: var(--muted); }
.card h3 { margin: 8px 0 4px; }
.actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
@media (max-width: 859px) {
  .card-grid { grid-template-columns: 1fr; gap: 10px; }
  .card { padding: 14px; }
}
</style>
