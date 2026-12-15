<template>
  <div class="page" v-loading="loading">
    <div class="schedule-main">
      <section v-if="doctor" class="doctor">
        <h2>{{ doctor.realName }}</h2>
        <p>{{ doctor.title }} · {{ doctor.departmentName }}</p>
        <p class="muted">{{ doctor.specialty }}</p>
        <p class="fee">挂号费 {{ money(fee) }}</p>
      </section>

      <div class="dates">
        <button
          v-for="day in days"
          :key="day.date"
          type="button"
          :class="{ on: day.date === selectedDate }"
          @click="pickDate(day.date)"
        >
          <b>{{ day.mark }}</b>
          <span>{{ day.week }}</span>
        </button>
      </div>

      <p v-if="!groups.length" class="empty-copy">这天没有已发布排班</p>
      <section v-for="group in groups" :key="group.period" class="period">
        <h3>{{ group.periodLabel }}</h3>
        <div class="slots">
          <button
            v-for="slot in group.slots"
            :key="slot.id"
            type="button"
            :disabled="stateOf(slot) !== 'open'"
            :class="[stateOf(slot), { on: selectedId === slot.id }]"
            @click="selectedId = slot.id"
          >
            <b>{{ hm(slot.startTime) }}-{{ hm(slot.endTime) }}</b>
            <span>{{ textOf(slot) }}</span>
          </button>
        </div>
      </section>
    </div>

    <div class="book">
      <h3 class="book-title">确认预约信息</h3>
      <el-select v-model="visitorId" placeholder="选择就诊人" style="width: 100%">
        <el-option v-for="item in visitors" :key="item.id" :label="visitorLabel(item)" :value="item.id" />
      </el-select>
      <el-alert
        v-if="blocked"
        class="gap"
        type="error"
        :closable="false"
        show-icon
        title="该就诊人近 90 天爽约已达 3 次，暂不能预约"
      />
      <el-input v-model="symptom" class="gap" placeholder="主要症状，可以不填" />
      <el-button class="gap" type="primary" :disabled="!canSubmit" :loading="submitting" @click="submit">
        {{ selectedSlot ? `预约 ${hm(selectedSlot.startTime)}` : '请选择号源' }}
      </el-button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'
import { addDays, hm, money, todayStr, weekdayLabel, weekdayOf } from '../../utils/datetime'
import { BOOKING_RULE } from '../../utils/dict'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const submitting = ref(false)
const doctor = ref(null)
const fee = ref(0)
const visitors = ref([])
const schedules = ref([])
const selectedDate = ref(todayStr())
const selectedId = ref(null)
const visitorId = ref(null)
const symptom = ref(String(route.query.symptom || ''))

const days = computed(() => {
  const start = todayStr()
  return Array.from({ length: 7 }, (_, index) => {
    const date = addDays(start, index)
    return {
      date,
      mark: index === 0 ? '今天' : index === 1 ? '明天' : date.slice(8),
      week: weekdayLabel(weekdayOf(date))
    }
  })
})

const groups = computed(() => {
  return schedules.value
    .filter((item) => item.workDate === selectedDate.value)
    .map((item) => ({ period: item.period, periodLabel: item.periodLabel, slots: item.slots || [] }))
})

const selectedSlot = computed(() => {
  for (const group of groups.value) {
    const found = group.slots.find((item) => item.id === selectedId.value)
    if (found) return found
  }
  return null
})

const blocked = computed(() => {
  const visitor = visitors.value.find((item) => item.id === visitorId.value)
  return !!visitor && visitor.noShowCount >= BOOKING_RULE.noshowLimit
})

const canSubmit = computed(() => selectedSlot.value && visitorId.value && !blocked.value && !submitting.value)

function stateOf(slot) {
  if (slot.expired) return 'expired'
  if (slot.remaining <= 0) return 'full'
  return 'open'
}

function textOf(slot) {
  const state = stateOf(slot)
  if (state === 'expired') return '已过期'
  if (state === 'full') return '已满'
  return `余 ${slot.remaining}`
}

function visitorLabel(item) {
  const chronic = item.chronicFlag ? ' · 慢病' : ''
  const risk = item.noShowCount ? ` · 爽约${item.noShowCount}次` : ''
  return `${item.name}（${item.relationship}）${chronic}${risk}`
}

function pickDate(date) {
  selectedDate.value = date
  selectedId.value = null
}

function firstOpenDate() {
  const open = schedules.value.find((item) => (item.slots || []).some((slot) => !slot.expired && slot.remaining > 0))
  return open?.workDate || todayStr()
}

async function submit() {
  const visitor = visitors.value.find((item) => item.id === visitorId.value)
  if (symptom.value.trim()) {
    try {
      const judged = await http.post('/patient/triage', {
        symptomText: symptom.value,
        tags: [],
        age: visitor?.age,
        sex: visitor?.sex
      })
      if (judged.data?.redFlag) {
        await ElMessageBox.confirm(`${judged.data.advice} 仍要继续挂普通号吗？`, '急症提示', {
          type: 'warning',
          confirmButtonText: '继续预约',
          cancelButtonText: '先不去'
        })
      }
    } catch (error) {
      if (error === 'cancel' || error === 'close') return
    }
  }
  submitting.value = true
  try {
    const res = await http.post('/patient/appointments', {
      slotId: selectedId.value,
      visitorId: visitorId.value,
      symptomText: symptom.value,
      tags: []
    })
    ElMessage.success('已占号，请在倒计时内完成支付')
    router.push(`/patient/pay/${res.data.id}`)
  } catch {
    // 拦截器已经提示
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  loading.value = true
  const from = todayStr()
  const to = addDays(from, 6)
  try {
    const [doctorRes, deptRes, scheduleRes, visitorRes] = await Promise.all([
      http.get(`/catalog/doctors/${route.params.id}`),
      http.get('/catalog/departments'),
      http.get(`/catalog/doctors/${route.params.id}/schedules`, { params: { from, to } }),
      http.get('/patient/visitors')
    ])
    doctor.value = doctorRes.data
    const matched = (deptRes.data || []).find((item) => item.id === doctor.value?.departmentId)
    fee.value = matched?.regFee || 0
    schedules.value = scheduleRes.data || []
    visitors.value = visitorRes.data || []
    visitorId.value = visitors.value.find((item) => item.relationship === '本人')?.id || visitors.value[0]?.id || null
    selectedDate.value = firstOpenDate()
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.page {
  display: grid;
  grid-template-columns: minmax(0, 1.65fr) 340px;
  gap: 20px;
  align-items: start;
  padding-bottom: 24px;
}
.schedule-main { min-width: 0; }
.doctor { background: #fff; border-radius: 16px; padding: 18px; border: 1px solid var(--line); }
.doctor h2 { font-size: 22px; }
.fee { margin-top: 6px; color: var(--brand-dark); font-weight: 650; }
.dates { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 8px; margin: 14px 0; }
.dates button {
  border: 1px solid var(--line);
  background: #fff;
  border-radius: 12px;
  padding: 10px 4px;
  cursor: pointer;
}
.dates button.on { background: var(--brand); color: #fff; border-color: var(--brand); }
.dates b, .dates span { display: block; }
.dates span { font-size: 12px; }
.period { margin-bottom: 14px; }
.period h3 { font-size: 15px; margin: 8px 0; }
.slots { display: grid; grid-template-columns: repeat(auto-fill, minmax(148px, 1fr)); gap: 10px; }
.slots button {
  border: 1px solid #cfe3df;
  background: #fff;
  border-radius: 12px;
  padding: 12px 8px;
  min-height: 64px;
  cursor: pointer;
}
.slots b, .slots span { display: block; }
.slots span { margin-top: 4px; color: var(--brand-dark); font-size: 13px; }
.slots button.on { border-color: var(--brand); background: var(--brand-soft); }
.slots button.full, .slots button.expired {
  background: #eef1f0;
  color: #9aa8a6;
  border-color: #e4e8e7;
  cursor: not-allowed;
}
.slots button.full span, .slots button.expired span { color: #9aa8a6; }
.book {
  position: sticky;
  top: 84px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 16px;
  padding: 18px;
  box-shadow: 0 4px 16px rgba(10, 79, 74, 0.06);
}
.book-title { font-size: 16px; margin-bottom: 12px; }
.gap { margin-top: 10px; width: 100%; }

@media (max-width: 859px) {
  .page { display: block; padding-bottom: 188px; }
  .doctor { padding: 14px; }
  .dates { display: flex; overflow-x: auto; padding-bottom: 4px; }
  .dates button { flex: none; width: 64px; padding: 8px 0; }
  .slots { grid-template-columns: 1fr 1fr; gap: 8px; }
  .book-title { display: none; }
  .book {
    position: fixed;
    left: 0;
    right: 0;
    width: 100%;
    top: auto;
    bottom: calc(56px + env(safe-area-inset-bottom));
    border-radius: 0;
    border-left: 0;
    border-right: 0;
    border-bottom: 0;
    box-shadow: none;
    padding: 10px 14px 12px;
    z-index: 15;
  }
  .gap { margin-top: 8px; }
}
</style>
