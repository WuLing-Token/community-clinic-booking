<template>
  <div class="msg-wrap" v-loading="loading">
    <div class="filters">
      <button type="button" :class="{ on: onlyUnread === false }" @click="onlyUnread = false">全部</button>
      <button type="button" :class="{ on: onlyUnread === true }" @click="onlyUnread = true">未读 {{ session.unread || '' }}</button>
    </div>
    <article
      v-for="item in shown"
      :key="item.id"
      class="msg"
      :class="{ unread: !item.readFlag && item.status === 'SENT' }"
      @click="read(item)"
    >
      <header>
        <b>{{ item.title }}</b>
        <el-tag size="small" effect="plain">{{ item.typeLabel }}</el-tag>
      </header>
      <p>{{ item.content }}</p>
      <small>{{ item.sentTime || item.planTime }} · {{ item.status === 'PENDING' ? '待发送' : item.readFlag ? '已读' : '未读' }}</small>
    </article>
    <p v-if="!loading && !shown.length" class="empty-copy">没有消息</p>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http from '../../api/http'
import { onClinic } from '../../composables/useClinicEvents'
import { useSessionStore } from '../../stores/session'

const session = useSessionStore()
const loading = ref(false)
const list = ref([])
const onlyUnread = ref(false)
const shown = computed(() => list.value.filter((item) => !onlyUnread.value || (item.status === 'SENT' && !item.readFlag)))

async function refreshUnread() {
  try {
    const res = await http.get('/patient/messages/unread-count')
    session.setUnread(res.data?.count || 0)
  } catch {
    // 拦截器已经提示
  }
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/patient/messages')
    list.value = res.data || []
    await refreshUnread()
  } catch {
    // 拦截器已经提示
  } finally {
    loading.value = false
  }
}

async function read(item) {
  if (item.readFlag || item.status !== 'SENT') return
  try {
    await http.post(`/patient/messages/${item.id}/read`)
    item.readFlag = true
    await refreshUnread()
  } catch {
    // 拦截器已经提示
  }
}

onClinic('clinic-push', load)
onMounted(load)
</script>

<style scoped>
.msg-wrap { max-width: 880px; }
.filters { display: flex; gap: 8px; margin-bottom: 14px; }
.filters button { border: 1px solid var(--line); background: #fff; border-radius: 999px; padding: 6px 14px; cursor: pointer; }
.filters button.on { background: var(--brand); color: #fff; border-color: var(--brand); }
.msg { background: #fff; border: 1px solid var(--line); border-radius: 14px; padding: 14px 16px; margin-bottom: 10px; cursor: pointer; }
.msg.unread { border-color: #9dcec8; background: #f4fbfa; }
.msg header { display: flex; justify-content: space-between; gap: 8px; align-items: center; }
.msg p { margin: 8px 0; line-height: 1.5; }
.msg small { color: var(--muted); }
</style>
