<template>
  <el-card>
    <template #header>文档上传</template>
    <el-upload
      drag
      :before-upload="beforeUpload"
      :http-request="fakeUpload"
    >
      <el-icon class="el-icon--upload"><upload-filled /></el-icon>
      <div>拖拽或 <em>点击上传</em></div>
      <template #tip>
        <div>支持 pdf/doc/jpg/png，最大 5 MB</div>
      </template>
    </el-upload>

    <el-divider />

    <el-table :data="tasks" size="small">
      <el-table-column prop="name" label="文件名"/>
      <el-table-column prop="status" label="状态"/>
      <el-table-column prop="time" label="上传时间"/>
    </el-table>
  </el-card>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { tasks } from '../mock/index.js'
import api from '../utils/api.js'

const beforeUpload = raw => {
  if (raw.size / 1024 / 1024 > 5) {
    ElMessage.error('文件过大')
    return false
  }
  return true
}
const fakeUpload = async arg => {
  try {
    // 创建FormData对象用于文件上传
    const formData = new FormData()
    formData.append('file', arg.file)
    
    // 调用后端上传接口
    await api.post('/upload', formData, {
      headers: {
        'Content-Type': 'multipart/form-data'
      }
    })
    
    // 添加到本地任务列表
    tasks.push({
      name: arg.file.name,
      status: '解析完成',
      time: new Date().toLocaleString()
    })
    
    ElMessage.success('上传成功')
    return Promise.resolve()
  } catch (error) {
    console.error('上传失败:', error)
    ElMessage.error('上传失败，请重试')
    return Promise.reject()
  }
}
</script>