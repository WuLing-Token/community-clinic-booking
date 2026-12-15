<template>
  <div v-loading="loading">
    <el-alert
      v-if="isEmergency"
      type="warning"
      :closable="false"
      show-icon
      title="急诊科线上不放号"
      description="请直接到急诊门口就诊，不要在线上等待。"
    />
    <p v-else-if="dept" class="lead">{{ dept.location }} · 挂号费 {{ money(dept.regFee) }}</p>
    <button v-for="item in doctors" :key="item.id" class="doc" type="button" @click="go(item)">
      <div>
        <strong>{{ item.realName }}</strong>
        <span>{{ item.title }}</span>
        <em>{{ item.specialty }}</em>
      </div>
      <span class="go">选号</span>
    </button>
    <p v-if="!loading && !doctors.length && !isEmergency" class="empty-copy">本科室暂无出诊医生</p>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '../../api/http'
import { money } from '../../utils/datetime'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const dept = ref(null)
const doctors = ref([])
const isEmergency = computed(() => dept.value?.name === '急诊科')

function go(item) {
  router.push(`/patient/doctors/${item.id}`)
}

onMounted(async () => {
  loading.value = true
  try {
    const [deptRes, doctorRes] = await Promise.all([
      http.get('/catalog/departments'),
      http.get(`/catalog/departments/${route.params.id}/doctors`)
    ])
    dept.value = (deptRes.data || []).find((item) => String(item.id) === String(route.params.id)) || null
    doctors.value = doctorRes.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.lead { color: var(--muted); margin-bottom: 12px; }
.doc {
  width: 100%;
  display: flex;
  justify-content: space-between;
  align-items: center;
  text-align: left;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 16px;
  padding: 14px;
  margin-bottom: 10px;
}
.doc strong { display: block; font-size: 18px; }
.doc span, .doc em { display: block; color: var(--muted); font-size: 12px; font-style: normal; margin-top: 3px; }
.go { color: var(--brand); font-weight: 650; }
</style>
