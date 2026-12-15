<template>
  <div v-loading="loading">
    <div class="page-head">
      <h2>用户</h2>
      <div class="filters">
        <el-select v-model="role" clearable placeholder="角色" class="role-select" @change="load">
          <el-option label="患者" value="PATIENT" /><el-option label="医生" value="DOCTOR" /><el-option label="管理员" value="ADMIN" />
        </el-select>
        <el-input v-model="keyword" placeholder="姓名或账号" class="keyword-input" @keyup.enter="load" />
      </div>
    </div>
    <el-table :data="list" border>
      <el-table-column prop="username" label="账号" />
      <el-table-column prop="realName" label="姓名" />
      <el-table-column label="角色" width="90"><template #default="{ row }">{{ ROLE_LABEL[row.role] }}</template></el-table-column>
      <el-table-column prop="phone" label="手机" />
      <el-table-column prop="noShowCount" label="近90天爽约" width="120" />
      <el-table-column label="状态" width="140">
        <template #default="{ row }">
          <el-switch :model-value="row.status === 'ACTIVE'" :disabled="row.id === session.user?.userId" @change="(value) => toggle(row, value)" />
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http from '../../api/http'
import { ROLE_LABEL } from '../../utils/dict'
import { useSessionStore } from '../../stores/session'

const session = useSessionStore()
const loading = ref(false)
const list = ref([])
const role = ref('')
const keyword = ref('')

async function load() {
  loading.value = true
  try {
    const res = await http.get('/admin/users', { params: { role: role.value || undefined, keyword: keyword.value || undefined } })
    list.value = res.data || []
  } finally { loading.value = false }
}
async function toggle(row, active) {
  try {
    await http.put(`/admin/users/${row.id}/status`, { status: active ? 'ACTIVE' : 'DISABLED' })
    await load()
  } catch { /* 已提示 */ }
}
onMounted(load)
</script>

<style scoped>
.filters { display: flex; gap: 8px; flex-wrap: wrap; }
.role-select { width: 120px; }
.keyword-input { width: 180px; }
@media (max-width: 859px) {
  .role-select, .keyword-input { width: 100%; }
}
</style>
