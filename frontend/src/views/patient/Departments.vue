<template>
  <div v-loading="loading">
    <p class="lead">先选科室，再选医生和时段。</p>
    <div class="dept-grid">
      <button v-for="item in list" :key="item.id" class="dept" type="button" @click="open(item)">
        <div>
          <strong>{{ item.name }}</strong>
          <span>{{ item.location }}</span>
          <em>{{ item.description }}</em>
        </div>
        <div class="side">
          <b>{{ money(item.regFee) }}</b>
          <span>{{ item.doctorCount }} 位医生</span>
        </div>
      </button>
    </div>
    <p v-if="!loading && !list.length" class="empty-copy">暂无开诊科室</p>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../../api/http'
import { money } from '../../utils/datetime'

const router = useRouter()
const loading = ref(false)
const list = ref([])

function open(item) {
  if (item.name === '急诊科') {
    ElMessage.warning('急诊请直接到急诊门口就诊，线上不放号')
    return
  }
  router.push(`/patient/departments/${item.id}`)
}

onMounted(async () => {
  loading.value = true
  try {
    const res = await http.get('/catalog/departments')
    list.value = res.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.lead { color: var(--muted); margin-bottom: 14px; }
.dept-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 14px;
}
.dept {
  width: 100%;
  display: flex;
  justify-content: space-between;
  gap: 12px;
  text-align: left;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 16px;
  padding: 16px;
  cursor: pointer;
  transition: border-color 0.15s ease;
}
.dept:hover { border-color: var(--brand); }
.dept strong { display: block; font-size: 18px; }
.dept span, .dept em { display: block; color: var(--muted); font-size: 12px; font-style: normal; margin-top: 4px; }
.side { text-align: right; flex: none; }
.side b { color: var(--brand-dark); }
@media (max-width: 859px) {
  .dept-grid { grid-template-columns: 1fr; gap: 10px; }
  .dept { padding: 14px; }
}
</style>
