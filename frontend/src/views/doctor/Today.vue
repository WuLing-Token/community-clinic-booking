<template>
  <div v-loading="loading">
    <div class="page-head">
      <div>
        <h2>当日接诊</h2>
        <p>{{ board.date }} · {{ board.doctorName }} · {{ board.departmentName }}</p>
      </div>
      <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" :clearable="false" @change="load" />
    </div>
    <div class="stat-row">
      <div class="stat"><span>候诊</span><b>{{ board.waitingCount || 0 }}</b></div>
      <div class="stat"><span>已预约未签到</span><b>{{ board.bookedCount || 0 }}</b></div>
      <div class="stat"><span>已完成</span><b>{{ board.completedCount || 0 }}</b></div>
      <div class="stat"><span>爽约</span><b>{{ board.noShowCount || 0 }}</b></div>
    </div>

    <section v-if="board.inVisit" class="current">
      <div class="top">
        <h3>正在就诊 {{ board.inVisit.queueNo }} 号 {{ board.inVisit.visitorName }}</h3>
        <StatusTag :status="board.inVisit.status" :chronic="board.inVisit.chronicRevisit" />
      </div>
      <p>{{ hm(board.inVisit.visitTime) }}-{{ hm(board.inVisit.visitEndTime) }} · {{ board.inVisit.visitorSex }} · {{ board.inVisit.visitorAge }} 岁</p>
      <p v-if="board.inVisit.symptomText">主诉：{{ board.inVisit.symptomText }}</p>
      <el-input v-model="diagnosis" type="textarea" :rows="2" maxlength="200" show-word-limit placeholder="诊断备注，完成就诊时必填" />
      <el-date-picker v-model="followUpDate" class="gap" type="date" value-format="YYYY-MM-DD" placeholder="慢病复诊日，不填则默认 30 天后" />
    </section>

    <div class="toolbar">
      <el-tooltip :disabled="canCall" :content="callTip">
        <span class="tip"><el-button type="primary" :disabled="!canCall || busy" @click="run('call-next')">叫号 / 开始就诊</el-button></span>
      </el-tooltip>
      <el-tooltip :disabled="!!board.inVisit && isToday" content="当前没有就诊中的患者">
        <span class="tip"><el-button :disabled="!board.inVisit || !isToday || busy" @click="run('recall')">重呼</el-button></span>
      </el-tooltip>
      <el-tooltip :disabled="!!board.inVisit && isToday" content="当前没有就诊中的患者">
        <span class="tip"><el-button :disabled="!board.inVisit || !isToday || busy" @click="run('skip')">过号</el-button></span>
      </el-tooltip>
      <el-tooltip :disabled="canComplete" :content="completeTip">
        <span class="tip"><el-button type="success" :disabled="!canComplete || busy" @click="finish">完成就诊</el-button></span>
      </el-tooltip>
    </div>

    <el-table :data="board.items || []" border>
      <el-table-column label="排队号" width="90">
        <template #default="{ row }">{{ row.queueNo ?? '未签到' }}</template>
      </el-table-column>
      <el-table-column prop="visitorName" label="患者" width="120" />
      <el-table-column label="时段" min-width="150">
        <template #default="{ row }">{{ row.periodLabel }} {{ hm(row.visitTime) }}-{{ hm(row.visitEndTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" min-width="180">
        <template #default="{ row }"><StatusTag :status="row.status" :passed="row.passed" :chronic="row.chronicRevisit" /></template>
      </el-table-column>
      <el-table-column prop="symptomText" label="主诉" min-width="140" />
      <el-table-column label="操作" width="190">
        <template #default="{ row }">
          <el-button link type="primary" :disabled="!isNext(row) || busy" @click="run('call-next')">开始就诊</el-button>
          <el-button link type="danger" :disabled="row.status !== 'BOOKED' || busy" @click="markNoShow(row)">标记爽约</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'
import StatusTag from '../../components/StatusTag.vue'
import { hm, todayStr } from '../../utils/datetime'
import { onClinic } from '../../composables/useClinicEvents'

const loading = ref(false)
const busy = ref(false)
const date = ref(todayStr())
const diagnosis = ref('')
const followUpDate = ref('')
const board = ref({ items: [], inVisit: null })
const isToday = computed(() => date.value === todayStr())
const nextWaiting = computed(() => {
  const list = (board.value.items || []).filter((item) => item.status === 'CHECKED_IN')
  return [...list].sort((a, b) => {
    const period = (a.period === 'AM' ? 0 : 1) - (b.period === 'AM' ? 0 : 1)
    if (period) return period
    if (!!a.passed !== !!b.passed) return a.passed ? 1 : -1
    return (a.queueNo || 999999) - (b.queueNo || 999999)
  })[0]
})
const canCall = computed(() => isToday.value && !board.value.inVisit && !!nextWaiting.value)
const callTip = computed(() => {
  if (!isToday.value) return '只能对今日队列叫号'
  if (board.value.inVisit) return '请先完成或过号当前患者'
  return '当前没有候诊患者'
})
const canComplete = computed(() => isToday.value && board.value.inVisit && diagnosis.value.trim())
const completeTip = computed(() => {
  if (!board.value.inVisit) return '请先叫号开始就诊'
  if (!diagnosis.value.trim()) return '请填写诊断'
  return '只能完成今日正在就诊的患者'
})

function isNext(row) {
  return canCall.value && nextWaiting.value?.id === row.id
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/doctor/today', { params: { date: date.value } })
    board.value = res.data || { items: [], inVisit: null }
    if (!board.value.inVisit) {
      diagnosis.value = ''
      followUpDate.value = ''
    }
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

async function run(action) {
  busy.value = true
  try {
    await http.post(`/doctor/${action}`)
    ElMessage.success(action === 'call-next' ? '已叫号' : action === 'recall' ? '已重呼' : '已过号')
    await load()
  } catch {
    // 拦截器已经提示
  } finally {
    busy.value = false
  }
}

async function finish() {
  busy.value = true
  try {
    const body = { appointmentId: board.value.inVisit.id, diagnosis: diagnosis.value.trim() }
    if (followUpDate.value) body.followUpDate = followUpDate.value
    await http.post('/doctor/complete', body)
    ElMessage.success('就诊已完成')
    await load()
  } catch {
    // 拦截器已经提示
  } finally {
    busy.value = false
  }
}

async function markNoShow(row) {
  try {
    await ElMessageBox.confirm(`将 ${row.visitorName} 标记为爽约？号源不会释放。`, '标记爽约', { type: 'warning' })
    await http.post('/doctor/no-show', { appointmentId: row.id })
    ElMessage.success('已标记爽约')
    await load()
  } catch {
    // 取消或接口错误
  }
}

onClinic('clinic-queue', () => { if (isToday.value) load() })
onMounted(load)
</script>

<style scoped>
.current { background: #fff; border: 1px solid #b7ddd8; border-left: 4px solid var(--brand); border-radius: 12px; padding: 14px; margin-bottom: 14px; }
.top { display: flex; justify-content: space-between; gap: 12px; align-items: center; flex-wrap: wrap; }
.gap { margin-top: 8px; max-width: 100%; }
.toolbar { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 14px; }
@media (max-width: 859px) {
  .current { padding: 12px; }
  .top h3 { font-size: 16px; }
}
</style>
