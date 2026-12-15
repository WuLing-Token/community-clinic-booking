<template>
  <div v-loading="loading">
    <div class="page-head">
      <h2>科室管理</h2>
      <el-button type="primary" @click="open()">新增科室</el-button>
    </div>
    <el-table :data="list" border>
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="code" label="编码" width="90" />
      <el-table-column prop="location" label="位置" />
      <el-table-column prop="regFee" label="挂号费" width="90" />
      <el-table-column prop="doctorCount" label="医生" width="80" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">{{ row.enabled ? '启用' : '停用' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160">
        <template #default="{ row }">
          <el-button link type="primary" @click="open(row)">编辑</el-button>
          <el-button link type="danger" :disabled="!row.enabled" @click="disable(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="visible" :title="form.id ? '编辑科室' : '新增科室'" width="480px">
      <el-form label-width="72px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="编码"><el-input v-model="form.code" /></el-form-item>
        <el-form-item label="位置"><el-input v-model="form.location" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="form.description" /></el-form-item>
        <el-form-item label="挂号费"><el-input-number v-model="form.regFee" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.sortOrder" :min="1" /></el-form-item>
        <el-form-item label="启用"><el-switch v-model="form.enabled" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../../api/http'

const loading = ref(false)
const visible = ref(false)
const list = ref([])
const form = reactive({ id: null, name: '', code: '', description: '', location: '', regFee: 10, sortOrder: 1, enabled: true })

function open(row) {
  Object.assign(form, row || { id: null, name: '', code: '', description: '', location: '', regFee: 10, sortOrder: list.value.length + 1, enabled: true })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/admin/departments')
    list.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function save() {
  const body = { ...form }
  delete body.id
  delete body.doctorCount
  try {
    if (form.id) await http.put(`/admin/departments/${form.id}`, body)
    else await http.post('/admin/departments', body)
    visible.value = false
    ElMessage.success('已保存')
    await load()
  } catch { /* 已提示 */ }
}

async function disable(row) {
  try {
    await http.delete(`/admin/departments/${row.id}`)
    await load()
  } catch { /* 已提示 */ }
}

onMounted(load)
</script>
