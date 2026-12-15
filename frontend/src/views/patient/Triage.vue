<template>
  <div class="triage-grid">
    <section class="panel">
      <el-input v-model="text" type="textarea" :rows="5" placeholder="描述症状，例如头晕、咳嗽" />
      <div class="tags">
        <button v-for="item in SYMPTOM_TAGS" :key="item" type="button" :class="{ on: tags.includes(item) }" @click="toggle(item)">{{ item }}</button>
      </div>
      <el-button type="primary" :loading="loading" @click="ask">开始分诊</el-button>
    </section>
    <section v-if="result" class="result panel">
      <el-alert :type="result.redFlag ? 'error' : 'success'" :closable="false" :title="result.urgencyLabel" :description="result.advice" />
      <button v-for="item in result.recommendations" :key="item.departmentId" class="rec" type="button" @click="go(item)">
        <strong>{{ item.departmentName }}</strong>
        <span>{{ item.reason }} · 匹配度 {{ item.confidence }}</span>
      </button>
    </section>
    <section v-else class="panel result-placeholder">
      <p class="empty-copy">在左侧输入症状或点选标签后，这里会给出分诊建议和推荐科室。</p>
    </section>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api/http'
import { SYMPTOM_TAGS } from '../../utils/dict'
import { useSessionStore } from '../../stores/session'

const router = useRouter()
const session = useSessionStore()
const text = ref('')
const tags = ref([])
const loading = ref(false)
const result = ref(null)

function toggle(item) {
  tags.value = tags.value.includes(item) ? tags.value.filter((row) => row !== item) : [...tags.value, item]
}

async function ask() {
  loading.value = true
  try {
    const res = await http.post('/patient/triage', { symptomText: text.value, tags: tags.value, age: session.user?.age, sex: session.user?.sex })
    result.value = res.data
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

function go(item) {
  if (item.departmentName === '急诊科') return
  router.push({ path: `/patient/departments/${item.departmentId}`, query: { symptom: text.value } })
}
</script>

<style scoped>
.triage-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}
.tags { display: flex; flex-wrap: wrap; gap: 8px; margin: 14px 0; }
.tags button { border: 1px solid var(--line); background: #fff; border-radius: 999px; padding: 6px 12px; cursor: pointer; }
.tags button.on { background: var(--brand); color: #fff; border-color: var(--brand); }
.result { display: grid; gap: 10px; }
.rec { text-align: left; background: #fff; border: 1px solid var(--line); border-radius: 14px; padding: 12px; cursor: pointer; }
.rec:hover { border-color: var(--brand); }
.rec span { display: block; color: var(--muted); font-size: 12px; margin-top: 4px; }
@media (max-width: 859px) {
  .triage-grid { grid-template-columns: 1fr; gap: 14px; }
  .result-placeholder { display: none; }
}
</style>
