<template>
  <div class="file-item-row">
    <div class="col-name" :title="source.name">
      <el-icon style="margin-right: 4px; vertical-align: middle;"><Document /></el-icon>
      {{ source.name }}
    </div>
    
    <div class="col-chunking">
        <el-tag 
          :type="getChunkingMethodType(source.chunkingMethod)" 
          size="small"
          effect="light"
        >
          {{ getChunkingMethodLabel(source.chunkingMethod) }}
        </el-tag>
    </div>
    
    <div class="col-status">
        <el-tag 
          :type="getStatusType(source.status)" 
          size="small"
          :effect="source.status === '上传中' ? 'dark' : 'light'"
        >
          {{ source.status }}
          <el-icon v-if="['上传中', '处理中'].includes(source.status)" class="is-loading" style="margin-left: 4px;">
            <Loading />
          </el-icon>
        </el-tag>
    </div>
    
    <div class="col-time">{{ source.time }}</div>
    
    <div class="col-actions">
      <el-button link type="primary" size="small" @click.stop="onPreview">预览</el-button>
      <el-button link type="primary" size="small" @click.stop="onViewSegments">查看分段</el-button>
      <el-button link type="primary" size="small" @click.stop="onRename">重命名</el-button>
      <el-popconfirm title="确定删除？" @confirm="onRemove">
        <template #reference>
          <el-button link type="danger" size="small">删除</el-button>
        </template>
      </el-popconfirm>
    </div>
  </div>
</template>

<script setup>
import { defineProps } from 'vue'
import { Document, Loading } from '@element-plus/icons-vue'

const props = defineProps({
  source: {
    type: Object,
    default: () => ({})
  },
  index: {
    type: Number
  },
  handlePreview: {
    type: Function
  },
  handleViewSegments: {
    type: Function
  },
  handleRename: {
    type: Function
  },
  handleRemove: {
    type: Function
  }
})

const onPreview = () => { if (props.handlePreview) props.handlePreview(props.source) }
const onViewSegments = () => { if (props.handleViewSegments) props.handleViewSegments(props.source) }
const onRename = () => { if (props.handleRename) props.handleRename(props.source) }
const onRemove = () => { if (props.handleRemove) props.handleRemove(props.source.id) }

const getChunkingMethodLabel = (method) => {
  const map = {
    'RECURSIVE': '递归字符',
    'PARENT_CHILD': '父子模式',
    'AI': 'AI智能'
  }
  return map[method] || method
}

const getChunkingMethodType = (method) => {
  const map = {
    'RECURSIVE': 'info',
    'PARENT_CHILD': 'success',
    'AI': 'warning'
  }
  return map[method] || 'info'
}

const getStatusType = (status) => {
  const map = {
    '上传中': 'primary',
    '处理中': 'warning',
    '处理成功': 'success',
    '处理失败': 'danger',
    '已上传': 'info',
    '已完成': 'success',
    '失败': 'danger'
  }
  return map[status] || 'info'
}

</script>

<style scoped>
.file-item-row {
  display: flex;
  align-items: center;
  border-bottom: 1px solid #ebeef5;
  padding: 8px 0;
  font-size: 14px;
  color: #606266;
  background-color: #fff;
  transition: background-color 0.2s;
}

.file-item-row:hover {
  background-color: #f5f7fa;
}

.col-name {
  flex: 1;
  padding: 0 10px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  display: flex;
  align-items: center;
}

.col-chunking {
  width: 130px;
  padding: 0 10px;
}

.col-status {
  width: 120px;
  padding: 0 10px;
}

.col-time {
  width: 160px;
  padding: 0 10px;
  font-size: 12px;
  color: #909399;
}

.col-actions {
  width: 280px;
  padding: 0 10px;
  display: flex;
  gap: 5px;
  justify-content: flex-start;
}
</style>
