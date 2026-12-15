<template>
  <div v-loading="loading">
    <div class="page-head">
      <div>
        <h2>我的排班</h2>
        <p>含未发布排班，号源余量按实时占用计算。</p>
      </div>
    </div>
    <el-table :data="list" border>
      <el-table-column prop="workDate" label="日期" width="120" />
      <el-table-column prop="periodLabel" label="午别" width="80" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">{{ row.status === 'PUBLISHED' ? '已发布' : '未发布' }}</template>
      </el-table-column>
      <el-table-column label="号源">
        <template #default="{ row }">
          <span v-for="slot in row.slots" :key="slot.id" class="pill" :class="{ off: slot.expired || slot.remaining === 0 }">
            {{ hm(slot.startTime) }} {{ slot.bookedCount }}/{{ slot.capacity }}
          </span>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http from '../../api/http'
import { addDays, hm, todayStr } from '../../utils/datetime'

const loading = ref(false)
const list = ref([])

onMounted(async () => {
  loading.value = true
  try {
    const res = await http.get('/doctor/schedules', { params: { from: todayStr(), to: addDays(todayStr(), 13) } })
    list.value = res.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.pill { display: inline-block; margin: 2px 4px 2px 0; padding: 2px 8px; border-radius: 999px; background: #e7f5f3; font-size: 12px; }
.pill.off { background: #eef1f0; color: #8b9896; }
</style>
