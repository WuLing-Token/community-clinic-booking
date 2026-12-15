<template>
  <div v-loading="loading">
    <div class="head-bar">
      <el-button type="primary" @click="open()">新增就诊人</el-button>
    </div>
    <div class="card-grid">
      <article v-for="item in list" :key="item.id" class="card">
        <div class="top">
          <strong>{{ item.name }}</strong>
          <span class="chronic" v-if="item.chronicFlag">慢病</span>
        </div>
        <p>{{ item.relationship }} · {{ item.sex || '未填性别' }} · {{ item.age ?? '-' }} 岁</p>
        <p class="muted">{{ item.phone || '未留手机' }}</p>
        <p v-if="item.chronicTags?.length">{{ item.chronicTags.join('、') }}</p>
        <p :class="item.noShowCount >= 3 ? 'danger' : 'muted'">近 90 天爽约 {{ item.noShowCount }} 次，满 3 次将不能预约</p>
        <div class="actions">
          <el-button size="small" @click="open(item)">编辑</el-button>
          <el-button size="small" @click="remove(item)">删除</el-button>
        </div>
      </article>
    </div>

    <el-dialog v-model="visible" :title="form.id ? '编辑就诊人' : '新增就诊人'" width="min(520px, 92vw)">
      <el-form label-position="top">
        <el-form-item label="姓名"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="关系">
          <el-select v-model="form.relationship" style="width: 100%">
            <el-option v-for="item in RELATIONSHIPS" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item label="性别">
          <el-select v-model="form.sex" style="width: 100%">
            <el-option label="男" value="男" />
            <el-option label="女" value="女" />
          </el-select>
        </el-form-item>
        <el-form-item label="年龄"><el-input-number v-model="form.age" :min="0" :max="120" /></el-form-item>
        <el-form-item label="手机"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="慢病">
          <el-switch v-model="form.chronicFlag" />
        </el-form-item>
        <el-form-item v-if="form.chronicFlag" label="慢病标记">
          <el-select v-model="form.chronicTags" multiple style="width: 100%">
            <el-option v-for="item in CHRONIC_TAGS" :key="item" :label="item" :value="item" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.chronicFlag" label="备注"><el-input v-model="form.chronicNote" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../../api/http'
import { CHRONIC_TAGS, RELATIONSHIPS } from '../../utils/dict'

const loading = ref(false)
const saving = ref(false)
const visible = ref(false)
const list = ref([])
const form = reactive(blank())

function blank() {
  return { id: null, name: '', relationship: '本人', sex: '男', age: 30, phone: '', chronicFlag: false, chronicTags: [], chronicNote: '' }
}

function open(item) {
  Object.assign(form, item ? { ...item, chronicTags: [...(item.chronicTags || [])] } : blank())
  visible.value = true
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/patient/visitors')
    list.value = res.data || []
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

async function save() {
  saving.value = true
  const body = { ...form }
  delete body.id
  delete body.noShowCount
  try {
    if (form.id) await http.put(`/patient/visitors/${form.id}`, body)
    else await http.post('/patient/visitors', body)
    visible.value = false
    ElMessage.success('已保存')
    await load()
  } catch {
    // 拦截器已经提示
  } finally {
    saving.value = false
  }
}

async function remove(item) {
  try {
    await ElMessageBox.confirm(`删除就诊人 ${item.name}？`, '删除', { type: 'warning' })
    await http.delete(`/patient/visitors/${item.id}`)
    ElMessage.success('已删除')
    await load()
  } catch {
    // 取消或接口错误
  }
}

onMounted(load)
</script>

<style scoped>
.head-bar { margin-bottom: 14px; }
.card-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}
.card { background: #fff; border: 1px solid var(--line); border-radius: 16px; padding: 16px; }
.top { display: flex; justify-content: space-between; align-items: center; }
.muted { color: var(--muted); }
.danger { color: #c45656; }
.actions { display: flex; gap: 8px; margin-top: 10px; }
@media (max-width: 859px) {
  .card-grid { grid-template-columns: 1fr; gap: 10px; }
  .card { padding: 14px; }
}
</style>
