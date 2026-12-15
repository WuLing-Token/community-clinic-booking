<template>
  <div>
    <div class="page-head">
      <div>
        <h2>统计看板</h2>
        <p>{{ stats.from }} 至 {{ stats.to }}</p>
      </div>
      <div class="filters">
        <el-date-picker v-model="dates" type="daterange" value-format="YYYY-MM-DD" @change="load" />
        <el-select v-model="departmentId" clearable placeholder="科室" style="width: 140px" @change="load">
          <el-option v-for="item in departments" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
        <el-select v-model="doctorId" clearable placeholder="医生" style="width: 140px" @change="load">
          <el-option v-for="item in doctorOptions" :key="item.id" :label="item.name" :value="item.id" />
        </el-select>
      </div>
    </div>
    <div class="stat-row">
      <div class="stat"><span>号源使用率</span><b>{{ stats.slotUsageRate ?? 0 }}%</b></div>
      <div class="stat"><span>就诊量</span><b>{{ stats.visitCount ?? 0 }}</b></div>
      <div class="stat"><span>预约量</span><b>{{ stats.bookingCount ?? 0 }}</b></div>
      <div class="stat"><span>爽约率</span><b>{{ stats.noShowRate ?? 0 }}%</b></div>
    </div>
    <div class="charts" v-loading="loading">
      <div ref="trendRef" class="chart" />
      <div ref="usageRef" class="chart" />
      <div ref="deptRef" class="chart" />
      <div ref="doctorRef" class="chart" />
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
import http from '../../api/http'
import { addDays, todayStr } from '../../utils/datetime'

const loading = ref(false)
const dates = ref([addDays(todayStr(), -6), todayStr()])
const departmentId = ref()
const doctorId = ref()
const departments = ref([])
const stats = ref({})
const trendRef = ref()
const usageRef = ref()
const deptRef = ref()
const doctorRef = ref()
const charts = shallowRef([])
const doctorOptions = computed(() => stats.value.byDoctor || [])
let echarts

function option(title, names, series) {
  return {
    title: { text: title, left: 8, textStyle: { fontSize: 14 } },
    color: ['#0e7c74', '#3d8bfd', '#e6a23c', '#f56c6c'],
    tooltip: { trigger: 'axis' },
    legend: { top: 28 },
    grid: { left: 48, right: 16, top: 64, bottom: 32 },
    xAxis: { type: 'category', data: names },
    yAxis: { type: 'value' },
    series
  }
}

async function render() {
  if (!echarts) echarts = await import('echarts')
  const nodes = [trendRef.value, usageRef.value, deptRef.value, doctorRef.value]
  if (charts.value.length !== 4) {
    charts.value.forEach((chart) => chart.dispose())
    charts.value = nodes.map((node) => echarts.init(node))
  }
  const daily = stats.value.daily || []
  charts.value[0].setOption(option('就诊量趋势', daily.map((item) => item.date.slice(5)), [
    { name: '预约', type: 'line', data: daily.map((item) => item.bookings) },
    { name: '就诊', type: 'line', data: daily.map((item) => item.visits) },
    { name: '爽约', type: 'line', data: daily.map((item) => item.noShow) }
  ]), true)
  charts.value[1].setOption(option('号源使用率（按日期）', daily.map((item) => item.date.slice(5)), [
    { name: '使用率%', type: 'line', data: daily.map((item) => item.usageRate) }
  ]), true)
  const depts = stats.value.byDepartment || []
  charts.value[2].setOption(option('号源使用率（按科室）', depts.map((item) => item.name), [
    { name: '使用率%', type: 'bar', data: depts.map((item) => item.usageRate) }
  ]), true)
  const doctors = stats.value.byDoctor || []
  charts.value[3].setOption(option('爽约率（按医生）', doctors.map((item) => item.name), [
    {
      name: '爽约率%',
      type: 'bar',
      data: doctors.map((item) => item.noShowRate ?? (item.bookings ? Math.round((item.noShow / item.bookings) * 1000) / 10 : 0))
    }
  ]), true)
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/admin/stats', {
      params: {
        from: dates.value?.[0],
        to: dates.value?.[1],
        departmentId: departmentId.value || undefined,
        doctorId: doctorId.value || undefined
      }
    })
    stats.value = res.data || {}
    await render()
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

function resize() { charts.value.forEach((chart) => chart.resize()) }

onMounted(async () => {
  const res = await http.get('/admin/departments')
  departments.value = res.data || []
  await load()
  window.addEventListener('resize', resize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  charts.value.forEach((chart) => chart.dispose())
})
</script>

<style scoped>
.filters { display: flex; gap: 8px; flex-wrap: wrap; }
.charts { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.chart { height: 320px; background: #fff; border: 1px solid var(--line); border-radius: 12px; }
@media (max-width: 1100px) { .charts { grid-template-columns: 1fr; } }
@media (max-width: 859px) {
  .filters .el-select { width: 100% !important; }
  .chart { height: 260px; }
}
</style>
