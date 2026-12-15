<template>
  <div v-loading="loading">
    <div class="page-head"><h2>分诊规则</h2><el-button type="primary" @click="open()">新增</el-button></div>
    <el-table :data="list" border>
      <el-table-column prop="keyword" label="关键词" />
      <el-table-column label="科室"><template #default="{ row }">{{ nameOf(row.departmentId) }}</template></el-table-column>
      <el-table-column prop="weight" label="权重" width="80" />
      <el-table-column prop="urgency" label="紧急" width="110" />
      <el-table-column label="急症" width="70"><template #default="{ row }">{{ row.redFlag ? '是' : '否' }}</template></el-table-column>
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button link @click="open(row)">编辑</el-button>
          <el-button link type="danger" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="visible" title="分诊规则" width="480px">
      <el-form label-width="72px">
        <el-form-item label="关键词"><el-input v-model="form.keyword" /></el-form-item>
        <el-form-item label="科室">
          <el-select v-model="form.departmentId" style="width: 100%">
            <el-option v-for="item in departments" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="权重"><el-input-number v-model="form.weight" :min="1" :max="100" /></el-form-item>
        <el-form-item label="紧急">
          <el-select v-model="form.urgency"><el-option label="一般" value="NORMAL" /><el-option label="优先" value="PRIORITY" /><el-option label="急症" value="EMERGENCY" /></el-select>
        </el-form-item>
        <el-form-item label="红标"><el-switch v-model="form.redFlag" /></el-form-item>
        <el-form-item label="建议"><el-input v-model="form.advice" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" /></el-form-item>
      </el-form>
      <template #footer><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http from '../../api/http'

const loading = ref(false)
const visible = ref(false)
const list = ref([])
const departments = ref([])
const form = reactive({ id: null, keyword: '', departmentId: null, weight: 20, urgency: 'NORMAL', redFlag: false, advice: '', enabled: true, sex: null, minAge: null, maxAge: null })

function nameOf(id) { return departments.value.find((item) => item.id === id)?.name || id }
function open(row) { Object.assign(form, row || { id: null, keyword: '', departmentId: departments.value[0]?.id, weight: 20, urgency: 'NORMAL', redFlag: false, advice: '', enabled: true, sex: null, minAge: null, maxAge: null }); visible.value = true }
async function load() {
  loading.value = true
  try {
    const [ruleRes, deptRes] = await Promise.all([http.get('/admin/triage-rules'), http.get('/admin/departments')])
    list.value = ruleRes.data || []
    departments.value = deptRes.data || []
  } finally { loading.value = false }
}
async function save() {
  const body = { ...form }
  delete body.id
  try {
    if (form.id) await http.put(`/admin/triage-rules/${form.id}`, body)
    else await http.post('/admin/triage-rules', body)
    visible.value = false
    await load()
  } catch { /* 已提示 */ }
}
async function remove(row) { try { await http.delete(`/admin/triage-rules/${row.id}`); await load() } catch { /* 已提示 */ } }
onMounted(load)
</script>
