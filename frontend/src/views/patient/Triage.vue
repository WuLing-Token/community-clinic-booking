<template>
  <div>
    <el-input v-model="text" type="textarea" :rows="4" placeholder="描述症状，例如头晕、咳嗽" />
    <div class="tags">
      <button v-for="item in SYMPTOM_TAGS" :key="item" type="button" :class="{ on: tags.includes(item) }" @click="toggle(item)">{{ item }}</button>
    </div>
    <el-button type="primary" :loading="loading" @click="ask">开始分诊</el-button>
    <section v-if="result" class="result">
      <el-alert :type="result.redFlag ? 'error' : 'success'" :closable="false" :title="result.urgencyLabel" :description="result.advice" />
      <button v-for="item in result.recommendations" :key="item.departmentId" class="rec" type="button" @click="go(item)">
        <strong>{{ item.departmentName }}</strong>
        <span>{{ item.reason }} · 匹配度 {{ item.confidence }}</span>
      </button>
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
.tags { display: flex; flex-wrap: wrap; gap: 8px; margin: 12px 0; }
.tags button { border: 1px solid var(--line); background: #fff; border-radius: 999px; padding: 6px 12px; }
.tags button.on { background: var(--brand); color: #fff; }
.result { margin-top: 14px; display: grid; gap: 8px; }
.rec { text-align: left; background: #fff; border: 1px solid var(--line); border-radius: 14px; padding: 12px; }
.rec span { display: block; color: var(--muted); font-size: 12px; margin-top: 4px; }
</style>
