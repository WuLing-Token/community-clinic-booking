<template>
  <div v-loading="loading">
    <div class="page-head"><h2>挂号与爽约</h2></div>
    <el-tabs v-model="tab">
      <el-tab-pane label="挂号记录" name="appts">
        <el-form inline>
          <el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" placeholder="就诊日" @change="loadAppts" />
          <el-select v-model="status" clearable placeholder="状态" style="width: 140px" @change="loadAppts">
            <el-option v-for="item in APPOINTMENT_FILTERS.filter((row) => row.value)" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </el-form>
        <el-table :data="appointments" border>
          <el-table-column prop="appointmentNo" label="单号" width="160" />
          <el-table-column prop="visitorName" label="就诊人" />
          <el-table-column prop="doctorName" label="医生" />
          <el-table-column prop="workDate" label="日期" width="120" />
          <el-table-column label="状态"><template #default="{ row }"><StatusTag :status="row.status" :chronic="row.chronicRevisit" /></template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="爽约记录" name="noshow">
        <el-table :data="noshows" border>
          <el-table-column prop="appointmentNo" label="单号" />
          <el-table-column prop="visitorName" label="就诊人" />
          <el-table-column prop="doctorName" label="医生" />
          <el-table-column prop="departmentName" label="科室" />
          <el-table-column prop="workDate" label="就诊日" />
          <el-table-column prop="reason" label="原因" />
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import http from '../../api/http'
import StatusTag from '../../components/StatusTag.vue'
import { APPOINTMENT_FILTERS } from '../../utils/dict'

const loading = ref(false)
const tab = ref('appts')
const date = ref('')
const status = ref('')
const appointments = ref([])
const noshows = ref([])

async function loadAppts() {
  loading.value = true
  try {
    const res = await http.get('/admin/appointments', { params: { date: date.value || undefined, status: status.value || undefined } })
    appointments.value = res.data || []
  } finally { loading.value = false }
}
async function loadNoshow() {
  const res = await http.get('/admin/noshows')
  noshows.value = res.data || []
}
watch(tab, (value) => { if (value === 'noshow' && !noshows.value.length) loadNoshow() })
onMounted(loadAppts)
</script>
