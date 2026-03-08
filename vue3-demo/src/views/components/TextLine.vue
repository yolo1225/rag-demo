<template>
  <div class="text-line-row">
    <div class="line-number">{{ index + 1 }}</div>
    <div class="line-content">{{ source.text }}</div>
  </div>
</template>

<script setup>
import { defineProps } from 'vue'

const props = defineProps({
  source: {
    type: Object,
    default: () => ({ id: 0, text: '' })
  },
  index: {
    type: Number
  }
})
</script>

<style scoped>
.text-line-row {
  display: flex;
  font-family: Consolas, Monaco, 'Andale Mono', 'Ubuntu Mono', monospace;
  font-size: 14px;
  line-height: 1.5;
  white-space: pre-wrap;
  word-break: break-all;
}

.text-line-row:hover {
  background-color: #f5f7fa;
}

.line-number {
  width: 50px;
  text-align: right;
  padding-right: 15px;
  color: #909399;
  user-select: none;
  background-color: #fafafa;
  border-right: 1px solid #ebeef5;
  margin-right: 10px;
}

.line-content {
  flex: 1;
  color: #303133;
}
</style>
