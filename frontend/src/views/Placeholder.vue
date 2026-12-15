<template>
  <div class="placeholder">
    <h2>{{ title }}</h2>
    <p>页面骨架已留好。业务页面按 <code>docs/api.md</code> 在本路由下实现。</p>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => route.meta.title || '待实现')
</script>
