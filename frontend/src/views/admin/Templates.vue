<template>
  <div v-loading="loading">
    <div class="page-head">
      <div>
        <h2>周模板排班</h2>
        <p>医生 × 星期 × 上午/下午。点单元格编辑时段和号源数。</p>
      </div>
      <el-select v-model="departmentId" clearable placeholder="全部科室" class="dept-filter" @change="load">
        <el-option v-for="item in departments" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
    </div>
    <el-table :data="rows" border height="640">
      <el-table-column label="医生" width="140" fixed>
        <template #default="{ row }">
          <b>{{ row.realName }}</b>
          <div class="muted">{{ row.departmentName }}</div>
        </template>
      </el-table-column>
      <el-table-column v-for="day in 7" :key="day" :label="weekdayLabel(day)" min-width="150">
        <template #default="{ row }">
          <button v-for="period in ['AM', 'PM']" :key="period" type="button" class="cell" :class="{ off: cell(row, day, period) && !cell(row, day, period).enabled }" @click="edit(row, day, period)">
            <template v-if="cell(row, day, period)">
              <b>{{ period === 'AM' ? '上午' : '下午' }} {{ hm(cell(row, day, period).startTime) }}-{{ hm(cell(row, day, period).endTime) }}</b>
              <span>{{ cell(row, day, period).slotMinutes }} 分钟 · {{ cell(row, day, period).capacity }} 号</span>
            </template>
            <span v-else>添加{{ period === 'AM' ? '上午' : '下午' }}</span>
          </button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="visible" :title="form.id ? '编辑模板' : '新增模板'" width="460px">
      <el-form label-width="88px">
        <el-form-item label="开始"><el-time-select v-model="form.start" start="07:00" step="00:30" end="20:00" /></el-form-item>
        <el-form-item label="结束"><el-time-select v-model="form.end" start="07:30" step="00:30" end="21:00" /></el-form-item>
        <el-form-item label="时段长度"><el-input-number v-model="form.slotMinutes" :min="10" :max="120" :step="5" /></el-form-item>
        <el-form-item label="号源数"><el-input-number v-model="form.capacity" :min="1" :max="20" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button v-if="form.id" type="danger" plain @click="remove">删除模板</el-button>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'
import { hm, weekdayLabel } from '../../utils/datetime'

const loading = ref(false)
const saving = ref(false)
const visible = ref(false)
const departmentId = ref()
const departments = ref([])
const doctors = ref([])
const templates = ref([])
const form = reactive({ id: null, doctorId: null, weekday: 1, period: 'AM', start: '08:00', end: '11:30', slotMinutes: 30, capacity: 2, enabled: true })
const rows = computed(() => doctors.value.filter((item) => !departmentId.value || item.departmentId === departmentId.value))

function cell(row, day, period) {
  return templates.value.find((item) => item.doctorId === row.id && item.weekday === day && item.period === period)
}

function edit(row, day, period) {
  const current = cell(row, day, period)
  Object.assign(form, current ? {
    id: current.id,
    doctorId: row.id,
    weekday: day,
    period,
    start: hm(current.startTime),
    end: hm(current.endTime),
    slotMinutes: current.slotMinutes,
    capacity: current.capacity,
    enabled: current.enabled
  } : {
    id: null,
    doctorId: row.id,
    weekday: day,
    period,
    start: period === 'AM' ? '08:00' : '14:00',
    end: period === 'AM' ? '11:30' : '17:00',
    slotMinutes: 30,
    capacity: 2,
    enabled: true
  })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    const [deptRes, doctorRes, tplRes] = await Promise.all([
      http.get('/admin/departments'),
      http.get('/admin/doctors'),
      http.get('/admin/templates')
    ])
    departments.value = deptRes.data || []
    doctors.value = doctorRes.data || []
    templates.value = tplRes.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

function payload() {
  return {
    doctorId: form.doctorId,
    weekday: form.weekday,
    period: form.period,
    startTime: form.start.length === 5 ? `${form.start}:00` : form.start,
    endTime: form.end.length === 5 ? `${form.end}:00` : form.end,
    slotMinutes: form.slotMinutes,
    capacity: form.capacity,
    enabled: form.enabled
  }
}

async function save() {
  saving.value = true
  try {
    if (form.id) await http.put(`/admin/templates/${form.id}`, payload())
    else await http.post('/admin/templates', payload())
    visible.value = false
    ElMessage.success('模板已保存')
    await load()
  } catch {
    // 拦截器已经提示
  } finally {
    saving.value = false
  }
}

async function remove() {
  try {
    await ElMessageBox.confirm('删除模板不会改已生成的排班。', '删除模板', { type: 'warning' })
    await http.delete(`/admin/templates/${form.id}`)
    visible.value = false
    await load()
  } catch {
    // 取消或接口错误
  }
}

onMounted(load)
</script>

<style scoped>
.dept-filter { width: 180px; }
.cell { display: block; width: 100%; text-align: left; border: 1px dashed #c5ddd9; background: #f8fbfa; border-radius: 8px; margin: 4px 0; padding: 6px; cursor: pointer; }
.cell b, .cell span { display: block; font-size: 12px; }
.cell.off { opacity: 0.55; }
@media (max-width: 859px) {
  .dept-filter { width: 100%; }
}
</style>
