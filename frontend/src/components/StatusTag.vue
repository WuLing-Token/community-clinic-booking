<template>
  <span class="tags">
    <el-tag
      v-for="tag in tags"
      :key="tag.label"
      :type="tag.type || undefined"
      effect="light"
      size="small"
      round
    >{{ tag.label }}</el-tag>
    <el-tag v-if="passed" type="info" effect="plain" size="small" round>已过号</el-tag>
    <span v-if="chronic" class="chronic">慢病复诊</span>
  </span>
</template>

<script setup>
import { computed } from 'vue'
import { statusTags } from '../utils/dict'

const props = defineProps({
  status: { type: String, default: '' },
  passed: { type: Boolean, default: false },
  chronic: { type: Boolean, default: false }
})

const tags = computed(() => statusTags(props.status))
</script>
