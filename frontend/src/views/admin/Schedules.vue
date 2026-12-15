<template>
  <div v-loading="loading">
    <div class="page-head">
      <div>
        <h2>排班与号源</h2>
        <p>按周模板批量生成，发布后患者才能看到。展开行查看每个时段的占用。</p>
      </div>
    </div>
    <el-form inline class="filter-bar">
      <el-form-item label="日期">
        <el-date-picker v-model="gen.dates" type="daterange" value-format="YYYY-MM-DD" />
      </el-form-item>
      <el-form-item label="医生">
        <el-select v-model="gen.doctorIds" multiple clearable collapse-tags placeholder="全部启用医生" style="width: 220px">
          <el-option v-for="item in doctors" :key="item.id" :label="item.realName" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="直接发布"><el-switch v-model="gen.publish" /></el-form-item>
      <el-button type="primary" :loading="generating" @click="generate">批量生成</el-button>
    </el-form>
    <el-form inline class="filter-bar">
      <el-date-picker v-model="query.dates" type="daterange" value-format="YYYY-MM-DD" @change="load" />
      <el-select v-model="query.departmentId" clearable placeholder="科室" style="width: 140px" @change="load">
        <el-option v-for="item in departments" :key="item.id" :label="item.name" :value="item.id" />
      </el-select>
      <el-select v-model="query.doctorId" clearable placeholder="医生" style="width: 140px" @change="load">
        <el-option v-for="item in doctors" :key="item.id" :label="item.realName" :value="item.id" />
      </el-select>
    </el-form>
    <el-table :data="list" border>
      <el-table-column type="expand">
        <template #default="{ row }">
          <span v-for="slot in row.slots" :key="slot.id" class="pill" :class="{ off: slot.remaining === 0 || slot.expired }">
            {{ hm(slot.startTime) }}-{{ hm(slot.endTime) }} {{ slot.bookedCount }}/{{ slot.capacity }} {{ slot.expired ? '过期' : slot.remaining ? `余${slot.remaining}` : '已满' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="workDate" label="日期" width="120" />
      <el-table-column prop="doctorName" label="医生" width="100" />
      <el-table-column prop="departmentName" label="科室" width="100" />
      <el-table-column prop="periodLabel" label="午别" width="80" />
      <el-table-column label="使用" min-width="180">
        <template #default="{ row }">
          <div class="bar"><i :style="{ width: percent(row) + '%' }" /></div>
          <span>{{ used(row) }}/{{ capacity(row) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">{{ row.status === 'PUBLISHED' ? '已发布' : '未发布' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <el-button v-if="row.status !== 'PUBLISHED'" link type="primary" @click="act(row, 'publish')">发布</el-button>
          <el-button v-else link @click="act(row, 'unpublish')">取消发布</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'
import { addDays, hm, todayStr } from '../../utils/datetime'

const loading = ref(false)
const generating = ref(false)
const departments = ref([])
const doctors = ref([])
const list = ref([])
const today = todayStr()
const gen = reactive({ dates: [today, addDays(today, 6)], doctorIds: [], publish: true })
const query = reactive({ dates: [today, addDays(today, 6)], departmentId: null, doctorId: null })

function used(row) { return (row.slots || []).reduce((sum, slot) => sum + slot.bookedCount, 0) }
function capacity(row) { return (row.slots || []).reduce((sum, slot) => sum + slot.capacity, 0) }
function percent(row) { const cap = capacity(row); return cap ? Math.round(used(row) / cap * 100) : 0 }

async function load() {
  loading.value = true
  try {
    const res = await http.get('/admin/schedules', {
      params: {
        from: query.dates?.[0],
        to: query.dates?.[1],
        departmentId: query.departmentId || undefined,
        doctorId: query.doctorId || undefined
      }
    })
    list.value = res.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

async function generate() {
  generating.value = true
  try {
    const res = await http.post('/admin/schedules/generate', {
      doctorIds: gen.doctorIds,
      startDate: gen.dates[0],
      endDate: gen.dates[1],
      publish: gen.publish
    })
    ElMessage.success(`生成排班 ${res.data.createdSchedules}，号源 ${res.data.createdSlots}，跳过 ${res.data.skipped}`)
    query.dates = [...gen.dates]
    await load()
  } catch {
    // 拦截器已经提示
  } finally {
    generating.value = false
  }
}

async function act(row, action) {
  try {
    await http.post(`/admin/schedules/${row.id}/${action}`)
    await load()
  } catch {
    // 拦截器已经提示
  }
}

async function remove(row) {
  try {
    await ElMessageBox.confirm('仅没有挂号且号源未被占用的排班可以删除。', '删除排班', { type: 'warning' })
    await http.delete(`/admin/schedules/${row.id}`)
    await load()
  } catch {
    // 取消或接口错误
  }
}

onMounted(async () => {
  const [deptRes, doctorRes] = await Promise.all([http.get('/admin/departments'), http.get('/admin/doctors')])
  departments.value = deptRes.data || []
  doctors.value = doctorRes.data || []
  await load()
})
</script>

<style scoped>
.filter-bar { margin-bottom: 10px; }
.bar { height: 8px; background: #e7eeec; border-radius: 99px; overflow: hidden; width: 120px; display: inline-block; margin-right: 8px; vertical-align: middle; }
.bar i { display: block; height: 100%; background: var(--brand); }
.pill { display: inline-block; margin: 4px; padding: 4px 8px; border-radius: 8px; background: #e7f5f3; font-size: 12px; }
.pill.off { background: #eef1f0; color: #8b9896; }
@media (max-width: 859px) {
  .filter-bar .el-select { width: 100% !important; }
}
</style>
