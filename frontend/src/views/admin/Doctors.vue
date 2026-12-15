<template>
  <div v-loading="loading">
    <div class="page-head">
      <h2>医生管理</h2>
      <el-button type="primary" @click="open()">新增医生</el-button>
    </div>
    <el-table :data="list" border>
      <el-table-column prop="realName" label="姓名" width="100" />
      <el-table-column prop="username" label="账号" width="140" />
      <el-table-column prop="departmentName" label="科室" width="100" />
      <el-table-column prop="title" label="职称" width="120" />
      <el-table-column prop="specialty" label="专长" />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">{{ row.enabled ? '在岗' : '停用' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="160">
        <template #default="{ row }">
          <el-button link @click="open(row)">编辑</el-button>
          <el-button link type="danger" :disabled="!row.enabled" @click="disable(row)">停用</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="visible" :title="form.id ? '编辑医生' : '新增医生'" width="520px">
      <el-form label-width="72px">
        <el-form-item v-if="!form.id" label="账号"><el-input v-model="form.username" /></el-form-item>
        <el-form-item v-if="!form.id" label="密码"><el-input v-model="form.password" placeholder="至少 6 位" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="手机"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="科室">
          <el-select v-model="form.departmentId" style="width: 100%">
            <el-option v-for="item in departments" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="职称"><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="专长"><el-input v-model="form.specialty" /></el-form-item>
        <el-form-item label="简介"><el-input v-model="form.introduction" type="textarea" /></el-form-item>
        <el-form-item v-if="form.id" label="在岗"><el-switch v-model="form.enabled" /></el-form-item>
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
const departments = ref([])
const form = reactive({ id: null, username: '', password: 'doctor123', realName: '', phone: '', departmentId: null, title: '医师', specialty: '', introduction: '', enabled: true })

function open(row) {
  Object.assign(form, row || { id: null, username: '', password: 'doctor123', realName: '', phone: '', departmentId: departments.value[0]?.id, title: '医师', specialty: '', introduction: '', enabled: true })
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    const [docRes, deptRes] = await Promise.all([http.get('/admin/doctors'), http.get('/admin/departments')])
    list.value = docRes.data || []
    departments.value = (deptRes.data || []).filter((item) => item.enabled)
  } finally { loading.value = false }
}

async function save() {
  try {
    if (form.id) {
      await http.put(`/admin/doctors/${form.id}`, {
        realName: form.realName, phone: form.phone, departmentId: form.departmentId,
        title: form.title, specialty: form.specialty, introduction: form.introduction, enabled: form.enabled
      })
    } else {
      await http.post('/admin/doctors', {
        username: form.username, password: form.password, realName: form.realName, phone: form.phone,
        departmentId: form.departmentId, title: form.title, specialty: form.specialty, introduction: form.introduction
      })
    }
    visible.value = false
    ElMessage.success('已保存')
    await load()
  } catch { /* 已提示 */ }
}

async function disable(row) {
  try { await http.delete(`/admin/doctors/${row.id}`); await load() } catch { /* 已提示 */ }
}

onMounted(load)
</script>
