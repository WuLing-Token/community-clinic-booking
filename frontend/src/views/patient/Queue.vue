<template>
  <div v-loading="loading">
    <section v-if="queue" class="board">
      <p>{{ queue.departmentName }} · {{ queue.doctorName }}</p>
      <p class="place">{{ queue.location }}</p>
      <div class="queue-grid">
        <div class="mine">
          <span>我的排队号</span>
          <strong>{{ queue.queueNo }}</strong>
        </div>
        <div class="now">
          <span>当前叫号</span>
          <strong>{{ queue.currentQueueNo ?? '尚未叫号' }}</strong>
          <em v-if="queue.currentVisitorName">{{ queue.currentVisitorName }}</em>
        </div>
      </div>
      <p v-if="queue.status === 'CHECKED_IN'" class="ahead">前面还有 <b>{{ queue.aheadCount ?? 0 }}</b> 人</p>
      <p v-else-if="queue.status === 'IN_VISIT'" class="ahead">正在就诊，请进入诊室</p>
      <p v-else-if="queue.status === 'COMPLETED'" class="ahead">就诊已完成</p>
      <el-alert v-if="queue.passed" type="warning" :closable="false" show-icon title="您已过号，请联系分诊台或等待重呼" />
      <StatusTag class="gap" :status="queue.status" :passed="queue.passed" />
      <p class="muted gap">进度每 5 秒刷新，叫号后也会立刻更新。</p>
    </section>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import http from '../../api/http'
import StatusTag from '../../components/StatusTag.vue'
import { onClinic } from '../../composables/useClinicEvents'

const route = useRoute()
const loading = ref(false)
const queue = ref(null)
let timer = 0

async function load(silent) {
  if (!silent) loading.value = true
  try {
    const res = await http.get(`/patient/appointments/${route.params.id}/queue`)
    queue.value = res.data
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

onClinic('clinic-queue', () => load(true))
onMounted(() => {
  load(false)
  timer = window.setInterval(() => load(true), 5000)
})
onUnmounted(() => window.clearInterval(timer))
</script>

<style scoped>
.board {
  background: #fff;
  border-radius: 18px;
  padding: 28px 32px;
  max-width: 760px;
  margin: 16px auto;
  border: 1px solid var(--line);
  text-align: center;
}
.place { color: var(--muted); margin-top: 4px; }
.queue-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-top: 18px;
}
.mine, .now {
  background: var(--brand-soft);
  border-radius: 16px;
  padding: 18px 14px;
}
.now { background: #fff8ee; }
.mine span, .now span, .now em { display: block; color: var(--muted); font-style: normal; }
.mine strong, .now strong { display: block; font-size: 56px; line-height: 1.1; color: var(--brand-dark); }
.ahead { margin: 18px 0; font-size: 18px; }
.ahead b { font-size: 28px; color: var(--brand-dark); }
.gap { margin-top: 12px; }
@media (max-width: 859px) {
  .board { max-width: none; margin: 0; padding: 18px; }
  .queue-grid { grid-template-columns: 1fr; gap: 12px; margin-top: 14px; }
  .mine, .now { padding: 14px; }
}
</style>
