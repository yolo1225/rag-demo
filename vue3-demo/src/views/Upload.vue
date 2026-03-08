<template>
  <el-card>
    <template #header>
      <div style="display: flex; align-items: center;">
    <!-- 返回图标 -->
        <el-button link @click="goBack">
          <el-icon size="18"><ArrowLeft /></el-icon>
        </el-button>
        <span style="margin-left: 8px;">文档管理 - {{ kbName }}</span>
        <el-tag 
          :type="socketConnected ? 'success' : 'danger'" 
          style="margin-left: auto;"
          size="small"
        >
          {{ socketConnected ? 'WebSocket已连接' : 'WebSocket未连接' }}
        </el-tag>
     </div>
    </template>

    <!-- 上传区域 -->
    <div class="upload-section">
      <!-- 分块策略选择器 - 集成在上传组件上方 -->
      <div class="chunking-selector-wrapper">
        <div class="chunking-selector-header">
          <el-icon><Setting /></el-icon>
          <span>分块策略设置</span>
          <el-tooltip 
            content="不同的分块策略会影响文档的解析和检索效果，选择最适合您文档类型的策略"
            placement="top"
            effect="dark"
          >
            <el-icon style="margin-left: 8px; cursor: help;"><QuestionFilled /></el-icon>
          </el-tooltip>
        </div>
        <div class="chunking-selector-content">
          <el-select 
            v-model="selectedChunkingMethod" 
            placeholder="选择分块策略"
            size="large"
            style="width: 300px;"
            :disabled="!socketConnected"
          >
            <el-option 
              v-for="method in chunkingMethods" 
              :key="method.value" 
              :label="method.label" 
              :value="method.value"
            >
              <div class="strategy-option-custom">
                <div class="strategy-title">{{ method.label }}</div>
                <div class="strategy-desc">{{ method.description }}</div>
              </div>
            </el-option>
          </el-select>
          <div class="strategy-detail" v-if="selectedStrategy">
            <el-alert
              :title="selectedStrategy.label"
              :description="selectedStrategy.description"
              :type="getAlertType(selectedStrategy.value)"
              :closable="false"
              show-icon
            />
          </div>
        </div>
      </div>

      <!-- 上传组件 -->
      <el-upload
        class="upload-component"
        drag
        :before-upload="beforeUpload"
        :http-request="handleUpload"
        action="#"
        :show-file-list="false"
        :disabled="!socketConnected || !selectedChunkingMethod"
      >
        <el-icon class="el-icon--upload"><upload-filled /></el-icon>
        <div class="upload-text">
          <div class="upload-main-text">拖拽文件到此处或 <em>点击上传</em></div>
          <div class="upload-sub-text" v-if="selectedStrategy">
            将使用 {{ selectedStrategy.label }} 策略处理文档
          </div>
        </div>
        <template #tip>
          <div class="upload-tips">
            <div class="file-support">支持 PDF、Word、图片等格式，最大 1GB</div>
            <el-alert
              v-if="!socketConnected"
              title="WebSocket未连接"
              description="无法上传文件，请检查网络连接"
              type="error"
              :closable="false"
              style="margin-top: 10px;"
            />
            <el-alert
              v-else-if="!selectedChunkingMethod"
              title="请选择分块策略"
              description="上传前请先选择适合的分块策略"
              type="warning"
              :closable="false"
              style="margin-top: 10px;"
            />
          </div>
        </template>
      </el-upload>
    </div>

    <!-- 分块策略选择
    <div class="chunking-method-selector">
      <el-row :gutter="20">
        <el-col :span="12">
          <el-form-item label="分块策略">
            <el-select 
              v-model="selectedChunkingMethod" 
              placeholder="请选择分块策略"
              size="default"
              style="width: 100%;"
            >
              <el-option 
                v-for="method in chunkingMethods" 
                :key="method.value" 
                :label="method.label" 
                :value="method.value"
              >
                <div class="strategy-option">
                  <div class="strategy-label">{{ method.label }}</div>
                  <div class="strategy-description">{{ method.description }}</div>
                </div>
              </el-option>
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <div class="chunking-method-tips">
            <el-icon><InfoFilled /></el-icon>
            选择合适的分块策略可以提高检索效果
          </div>
        </el-col>
      </el-row>
    </div> -->

    <hr style="margin: 30px 0;" />
    
    <!-- 搜索和筛选区域 -->
    <el-row :gutter="20" style="margin-bottom: 20px;">
      <el-col :span="8">
        <el-input
          v-model="searchText"
          placeholder="搜索文件名"
          clearable
          @input="filterFiles"
          size="small"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>
      </el-col>
      <el-col :span="6">
        <el-select
          v-model="statusFilter"
          placeholder="选择状态"
          clearable
          @change="filterFiles"
          size="small"
          style="width: 100%;"
        >
          <el-option label="全部状态" value="" />
          <el-option label="上传中" value="上传中" />
          <el-option label="处理中" value="处理中" />
          <el-option label="处理成功" value="处理成功" />
          <el-option label="处理失败" value="处理失败" />
          <el-option label="已上传" value="已上传" />
          <el-option label="已完成" value="已完成" />
          <el-option label="失败" value="失败" />
        </el-select>
      </el-col>
      <el-col :span="6">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          size="small"
          @change="filterFiles"
          style="width: 100%;"
        />
      </el-col>
      <el-col :span="4">
        <el-button @click="resetFilters" size="small">重置筛选</el-button>
      </el-col>
    </el-row>



    <el-divider />

    <!-- 列表头 -->
    <div class="file-list-header">
      <div class="col-name">文件名</div>
      <div class="col-chunking">分块策略</div>
      <div class="col-status">状态</div>
      <div class="col-time">上传时间</div>
      <div class="col-actions">操作</div>
    </div>

    <!-- 虚拟列表 -->
    <div class="file-list-container" v-loading="loading">
      <virtual-list
        v-if="filteredTasks.length > 0"
        class="virtual-list-scroll"
        :data-key="'id'"
        :data-sources="filteredTasks"
        :data-component="FileItem"
        :estimate-size="50"
        :extra-props="{
          handlePreview,
          handleViewSegments: viewSegments,
          handleRename: rename,
          handleRemove: remove
        }"
      />
      <el-empty v-else description="暂无数据" />
    </div>
    <!-- 预览弹窗 -->
    <el-dialog
      v-model="previewVisible"
      :title="`预览 - ${currentPreviewFile.name}`"
      width="80%"
      top="5vh"
      custom-class="preview-dialog"
      :destroy-on-close="true"
    >
      <div class="preview-container" v-loading="previewLoading">
        <div v-if="previewType === 'text'" class="text-preview-wrapper">
          <virtual-list
            class="text-virtual-scroll"
            :data-key="'id'"
            :data-sources="previewContent"
            :data-component="TextLine"
            :estimate-size="24"
          />
        </div>
        <div v-else class="iframe-preview-wrapper">
          <iframe :src="previewUrl" width="100%" height="100%" frameborder="0"></iframe>
        </div>
      </div>
    </el-dialog>
  </el-card>
</template>



<script setup>
import { onMounted, ref, onUnmounted, watch, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { UploadFilled, ArrowLeft, Search, Loading, InfoFilled, Document, Grid, Cpu, QuestionFilled, Setting } from '@element-plus/icons-vue'
import { io } from 'socket.io-client'
import api from '@/utils/api'
import VirtualList from 'vue3-virtual-scroll-list'
import FileItem from './components/FileItem.vue'
import TextLine from './components/TextLine.vue'

const route = useRoute()
const router = useRouter()
const kbId = ref(route.params.kbId)
const kbName = ref(route.query.kbName || '未知库')

const tasks  = ref([])
<<<<<<< HEAD
=======
const filteredTasks = ref([])
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
const loading = ref(false)
const searchText = ref('')
const statusFilter = ref('')
const dateRange = ref([])
const socketConnected = ref(false)
const socket = ref(null)

<<<<<<< HEAD
// 计算属性：根据筛选条件过滤文件列表
const filteredTasks = computed(() => {
  let result = [...tasks.value]
  
  // 按文件名搜索
  if (searchText.value) {
    const searchLower = searchText.value.toLowerCase()
    result = result.filter(file => file.name.toLowerCase().includes(searchLower))
  }
  
  // 按状态筛选
  if (statusFilter.value) {
    result = result.filter(file => file.status === statusFilter.value)
  }
  
  // 按日期范围筛选
  if (dateRange.value && dateRange.value.length === 2) {
    const startDate = new Date(dateRange.value[0])
    const endDate = new Date(dateRange.value[1])
    endDate.setHours(23, 59, 59, 999) // 设置为当天结束时间
    
    result = result.filter(file => {
      const fileDate = new Date(file.time)
      return fileDate >= startDate && fileDate <= endDate
    })
  }
  
  return result
})

=======
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
// 预览相关
const previewVisible = ref(false)
const previewType = ref('other') // 'text' or 'other'
const previewUrl = ref('')
const previewObjectUrl = ref('')
const previewContent = ref([])
const previewLoading = ref(false)
const currentPreviewFile = ref({})

// 分块策略相关
const selectedChunkingMethod = ref('RECURSIVE')
const previousChunkingMethod = ref('RECURSIVE')
const chunkingMethods = ref([])

// 计算属性：获取当前选中的策略信息
const selectedStrategy = computed(() => {
  return chunkingMethods.value.find(method => method.value === selectedChunkingMethod.value)
})

<<<<<<< HEAD
// 轮询相关
const pollingIntervals = ref({})
const pollingEnabled = ref(false)

=======
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
// 监听策略变化
watch(selectedChunkingMethod, (newVal, oldVal) => {
  if (newVal !== oldVal && oldVal) {
    previousChunkingMethod.value = oldVal
    const newStrategy = chunkingMethods.value.find(m => m.value === newVal)
    const oldStrategy = chunkingMethods.value.find(m => m.value === oldVal)
    
    ElMessage({
      message: `分块策略已切换：${oldStrategy?.label} → ${newStrategy?.label}`,
      type: 'success',
      duration: 2000,
      grouping: true
    })
  }
})

// 获取警告框类型
const getAlertType = (method) => {
  const typeMap = {
    'RECURSIVE': 'info',
    'PARENT_CHILD': 'success',
    'AI': 'warning'
  }
  return typeMap[method] || 'info'
}

// 返回到知识库列表页面
const goBack = () => {
  router.push({ name: 'KbList' })
}

/* WebSocket连接管理 */
const connectWebSocket = () => {
<<<<<<< HEAD
  // 使用环境变量或默认值
  const wsUrl = import.meta.env.VITE_WS_URL || 'http://localhost:9092'

=======
  // 直接使用固定的WebSocket服务器地址，避免跨域问题
  const wsUrl = 'http://localhost:9092'  // Socket.IO服务器地址
  
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  socket.value = io(wsUrl, {
    transports: ['websocket', 'polling'],  // 添加polling作为备选
    query: { kbId: kbId.value }
  })

  socket.value.on('connect', () => {
    socketConnected.value = true
    console.log('WebSocket连接成功')
    // 连接成功后加入房间，确保能收到文件状态更新
    socket.value.emit('join-room', kbId.value)
    console.log('加入房间:', kbId.value)
  })

  socket.value.on('disconnect', () => {
    socketConnected.value = false
    console.log('WebSocket连接断开')
  })

  socket.value.on('connect_error', (error) => {
    console.error('WebSocket连接错误:', error)
    socketConnected.value = false
    ElMessage.error('WebSocket连接失败: ' + error.message)
  })

  socket.value.on('error', (error) => {
    console.error('WebSocket错误:', error)
    ElMessage.error('WebSocket错误: ' + error.message)
  })

  socket.value.on('file-status-update', (data) => {
    console.log('收到文件状态更新:', data)
    updateFileStatus(data.fileId, data.status, data.message)
  })

  socket.value.on('file-processing-progress', (data) => {
    console.log('文件处理进度:', data)
    updateFileProgress(data.fileId, data.progress, data.message)
  })
}

const disconnectWebSocket = () => {
  if (socket.value) {
    socket.value.disconnect()
    socket.value = null
    socketConnected.value = false
  }
}

const updateFileStatus = (fileId, status, message) => {
  const fileIndex = tasks.value.findIndex(file => file.id === fileId)
  if (fileIndex !== -1) {
<<<<<<< HEAD
    // 当收到"处理成功"或"已上传"时，显示为"已上传"，更符合用户理解
    if (status === '处理成功' || status === '已上传') {
      tasks.value[fileIndex].status = '已上传'
      tasks.value[fileIndex].message = '文件处理完成'
      // 处理成功后停止轮询
      stopPolling(fileId)
=======
    // 当收到"处理成功"时，直接显示为"已上传"，更符合用户理解
    if (status === '处理成功') {
      tasks.value[fileIndex].status = '已上传'
      tasks.value[fileIndex].message = '文件处理完成'
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    } else {
      tasks.value[fileIndex].status = status
      if (message) {
        tasks.value[fileIndex].message = message
      }
    }
<<<<<<< HEAD
    // 不需要调用filterFiles()，因为filteredTasks是计算属性，会自动更新
    
    // 如果文件处理成功或已上传，延迟1秒后自动刷新文件列表
    // 确保数据库状态与前端显示一致
    if (status === '处理成功' || status === '已上传') {
=======
    filterFiles() // 重新筛选
    
    // 如果文件处理成功，延迟1秒后自动刷新文件列表
    // 确保数据库状态与前端显示一致
    if (status === '处理成功') {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      setTimeout(() => {
        load()
      }, 1000)
    }
  }
}

const updateFileProgress = (fileId, progress, message) => {
  const fileIndex = tasks.value.findIndex(file => file.id === fileId)
  if (fileIndex !== -1) {
    tasks.value[fileIndex].progress = progress
    if (message) {
      tasks.value[fileIndex].message = message
    }
  }
}

const getStatusType = (status) => {
  const statusMap = {
    '处理中': 'info',     // 主要状态：处理中
    '处理成功': 'success', // WebSocket事件状态
    '已上传': 'success',   // 最终状态：已上传
    '处理失败': 'danger',
    '失败': 'danger'
  }
  return statusMap[status] || 'info'
}

/* 拉当前库文件列表 */
const load = async () => {
  loading.value = true
  try {
<<<<<<< HEAD
    console.log('开始加载文件列表，知识库ID:', kbId.value)
    // 构建查询参数
    const fileQueryParam = {}
    if (searchText.value) fileQueryParam.search = searchText.value
    if (statusFilter.value) fileQueryParam.status = statusFilter.value
    if (dateRange.value && dateRange.value.length === 2) {
      // 检查日期格式并转换为yyyy-MM-dd格式的字符串
      console.log('原始日期范围:', dateRange.value)
      // 转换日期格式为yyyy-MM-dd
      const startDate = new Date(dateRange.value[0])
      const endDate = new Date(dateRange.value[1])
      fileQueryParam.startDate = startDate.toISOString().split('T')[0]
      fileQueryParam.endDate = endDate.toISOString().split('T')[0]
      console.log('传递的日期参数:', fileQueryParam)
    }
    // 修改API路径以匹配后端控制器
    const response = await api.get(`/kb/${kbId.value}/files`, { params: fileQueryParam })
    console.log('文件列表API响应:', response)
    
    // 正确处理后端返回的Result格式
    if (response.data && response.data.code === 1) {
      tasks.value = response.data.data ?? []
      filteredTasks.value = tasks.value
      console.log('加载成功，文件数量:', tasks.value.length)
      ElMessage.success(`成功加载 ${tasks.value.length} 个文件`)
    } else {
      console.error('加载文件失败:', response.data?.msg)
      ElMessage.error('加载文件失败：' + (response.data?.msg || '未知错误'))
      tasks.value = []
      filteredTasks.value = []
    }
  } catch (e) {
    console.error('加载文件异常:', e)
    ElMessage.error('加载文件失败：' + (e.message || e))
=======
    // 修改API路径以匹配后端控制器
    tasks.value = (await api.get(`/knowledge-base/${kbId.value}/files`)).data ?? []
    filterFiles() // 初始化筛选
  } catch (e) {
    ElMessage.error('加载文件失败：' + e)
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    tasks.value = []
    filteredTasks.value = []
  } finally {
    loading.value = false
  }
}

// 文件筛选函数
const filterFiles = () => {
<<<<<<< HEAD
  // 不需要调用load()，因为filteredTasks是计算属性，会自动更新
  // 这里保留这个函数是为了向后兼容
=======
  let filtered = tasks.value

  // 按搜索文本筛选
  if (searchText.value) {
    const search = searchText.value.toLowerCase()
    filtered = filtered.filter(file => 
      file.name.toLowerCase().includes(search)
    )
  }

  // 按状态筛选
  if (statusFilter.value) {
    filtered = filtered.filter(file => file.status === statusFilter.value)
  }

  // 按日期范围筛选
  if (dateRange.value && dateRange.value.length === 2) {
    const [startDate, endDate] = dateRange.value
    const start = new Date(startDate).getTime()
    const end = new Date(endDate).getTime()
    
    filtered = filtered.filter(file => {
      const fileDate = new Date(file.time).getTime()
      return fileDate >= start && fileDate <= end
    })
  }

  filteredTasks.value = filtered
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
}

// 重置筛选条件
const resetFilters = () => {
  searchText.value = ''
  statusFilter.value = ''
  dateRange.value = []
<<<<<<< HEAD
  // 不需要调用filterFiles()，因为filteredTasks是计算属性，会自动更新
=======
  filterFiles()
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
}

/* 上传 */
const beforeUpload = raw => {
  if (raw.size / 1024 / 1024 > 1000) {
    ElMessage.error('文件过大')
    return false
  }
  return true
}

const handleUpload = async ({ file }) => {
  // 生成临时文件ID
  const tempFileId = `temp_${Date.now()}_${Math.random().toString(36).substr(2, 9)}`
  
  // 先添加文件到列表，状态为"处理中"（直接显示处理中，避免状态闪烁）
  const tempFile = {
    id: tempFileId,
    name: file.name,
    status: '处理中',
    time: new Date().toISOString(),
    progress: 0,
    message: '正在上传文件...'
  }
  
  tasks.value.unshift(tempFile)
<<<<<<< HEAD
  // 不需要调用filterFiles()，因为filteredTasks是计算属性，会自动更新
=======
  filterFiles()
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  
  const formData = new FormData()
  formData.append('file', file)
  formData.append('tempFileId', tempFileId) // 传递临时文件ID给后端
  formData.append('chunkingMethod', selectedChunkingMethod.value) // 传递选中的分块策略

  try {
<<<<<<< HEAD
    console.log('开始上传文件:', file.name)
    // 修改API路径以匹配后端控制器，为上传请求设置单独的超时时间（10分钟）
    const response = await api.post(`/kb/${kbId.value}/files`, formData, {
=======
    // 修改API路径以匹配后端控制器，为上传请求设置单独的超时时间（10分钟）
    const response = await api.post(`/knowledge-base/${kbId.value}/files`, formData, {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 600000 // 10分钟超时，专门针对大文件上传
    })
    
<<<<<<< HEAD
    console.log('文件上传响应:', response)
    
    // 上传成功，获取真实的文件ID
    if (response.data && response.data.code === 1) {
      const savedFile = response.data.data
      const realFileId = savedFile.id
      
      // 更新临时文件为真实文件ID，状态为"处理中"
      // 这样在WebSocket事件到达时，可以找到对应的文件
      const tempFileIndex = tasks.value.findIndex(file => file.id === tempFileId)
      if (tempFileIndex !== -1) {
        tasks.value[tempFileIndex].id = realFileId
        tasks.value[tempFileIndex].status = '处理中'
        tasks.value[tempFileIndex].message = '文件上传完成，正在处理中...'
        
        // 启动轮询，作为WebSocket的备选方案
        startPolling(realFileId)
      }
      
      ElMessage.success('文件上传成功，正在处理中...')
    } else {
      // 上传失败，更新状态为"处理失败"
      updateFileStatus(tempFileId, '处理失败', `上传失败：${response.data?.msg || '未知错误'}`)
      ElMessage.error('上传失败：' + (response.data?.msg || '未知错误'))
    }
  } catch (e) {
    // 上传失败，更新状态为"处理失败"
    console.error('文件上传异常:', e)
=======
    // 上传成功，获取真实的文件ID
    const savedFile = response.data
    const realFileId = savedFile.id
    
    // 更新临时文件为真实文件ID，状态为"处理中"
    // 这样在WebSocket事件到达时，可以找到对应的文件
    const tempFileIndex = tasks.value.findIndex(file => file.id === tempFileId)
    if (tempFileIndex !== -1) {
      tasks.value[tempFileIndex].id = realFileId
      tasks.value[tempFileIndex].status = '处理中'
      tasks.value[tempFileIndex].message = '文件上传完成，正在处理中...'
    }
    
    ElMessage.success('文件上传成功，正在处理中...')
    
  } catch (e) {
    // 上传失败，更新状态为"处理失败"
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    updateFileStatus(tempFileId, '处理失败', `上传失败：${e.message}`)
    ElMessage.error('上传失败：' + e)
  }
}

/* 查看分段 */
const viewSegments = (file) => {
  router.push({
    name: 'FileSegments',
    params: { kbId: kbId.value, fileId: file.id },
    query: { fileName: file.name }
  })
}

/* 重命名 */
const rename = async ({ id, name }) => {
  const { value } = await ElMessageBox.prompt('新文件名', '重命名', {
    inputValue: name,
    inputPattern: /\S+/,
    inputErrorMessage: '不能为空'
  })
  try {
<<<<<<< HEAD
    console.log('开始重命名文件:', id, '新名称:', value)
    // 修改API路径以匹配后端控制器
    const response = await api.put(`/kb/files/${id}/rename`, { newName: value })
    console.log('文件重命名响应:', response)
    
    if (response.data && response.data.code === 1) {
      ElMessage.success('已重命名')
      load()
    } else {
      ElMessage.error('重命名失败：' + (response.data?.msg || '未知错误'))
    }
  } catch (e) {
    console.error('重命名文件异常:', e)
=======
    // 修改API路径以匹配后端控制器
    await api.put(`/knowledge-base/${kbId.value}/files/${id}`, { name: value })
    ElMessage.success('已重命名')
    load()
  } catch (e) {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    ElMessage.error('重命名失败：' + e)
  }
}

/* 删除 */
const remove = async id => {
  try {
<<<<<<< HEAD
    console.log('开始删除文件:', id)
    // 修改API路径以匹配后端控制器
    const response = await api.delete(`/kb/files/${id}`)
    console.log('文件删除响应:', response)
    
    if (response.data && response.data.code === 1) {
      ElMessage.success('已删除')
      load()
    } else {
      ElMessage.error('删除失败：' + (response.data?.msg || '未知错误'))
    }
  } catch (e) {
    console.error('删除文件异常:', e)
=======
    // 修改API路径以匹配后端控制器
    await api.delete(`/knowledge-base/${kbId.value}/files/${id}`)
    ElMessage.success('已删除')
    load()
  } catch (e) {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    ElMessage.error('删除失败：' + e)
  }
}

/* 预览文件 */
const handlePreview = async (file) => {
  currentPreviewFile.value = file
<<<<<<< HEAD
  const textUrl = `/kb/preview/text/${kbId.value}/${file.id}`
=======
  const textUrl = `/preview/text/${kbId.value}/${file.id}`
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  
  const fileName = (file.name || '').toLowerCase()
  const isPureText = fileName.endsWith('.txt') || 
                     fileName.endsWith('.md') || 
                     fileName.endsWith('.java') || 
                     fileName.endsWith('.py') || 
                     fileName.endsWith('.js') || 
                     fileName.endsWith('.css') || 
                     fileName.endsWith('.html') || 
                     fileName.endsWith('.xml') || 
                     fileName.endsWith('.json') ||
                     fileName.endsWith('.log')
  const isPdfOrImage = fileName.endsWith('.pdf') ||
                       fileName.endsWith('.png') ||
                       fileName.endsWith('.jpg') ||
                       fileName.endsWith('.jpeg')

  previewVisible.value = true
  
  // 对于纯文本 + Office 等通用文档，统一走“文本预览”接口，避免浏览器下载
  if (isPureText || !isPdfOrImage) {
    previewType.value = 'text'
    previewLoading.value = true
    previewContent.value = []
    
    try {
      const response = await api.get(textUrl, { 
        responseType: 'text',
<<<<<<< HEAD
        transformResponse: [data => data],
        headers: {
            'Accept-Charset': 'utf-8'
        }
=======
        transformResponse: [data => data]
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      })
      
      const text = response.data || ''
      const lines = text.split(/\r\n|\r|\n/)
      previewContent.value = lines.map((line, index) => ({ id: index, text: line }))
    } catch (e) {
      ElMessage.error('获取文件内容失败：' + e)
      previewContent.value = [{ id: 0, text: '无法加载文件内容' }]
    } finally {
      previewLoading.value = false
    }
  } else {
    previewType.value = 'other'
    previewLoading.value = true
    previewUrl.value = ''
    try {
<<<<<<< HEAD
      const res = await api.get(`/kb/preview/${kbId.value}/${file.id}`, { responseType: 'blob' })
=======
      const res = await api.get(`/preview/${kbId.value}/${file.id}`, { responseType: 'blob' })
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      const blob = res.data
      if (previewObjectUrl.value) {
        URL.revokeObjectURL(previewObjectUrl.value)
        previewObjectUrl.value = ''
      }
      previewObjectUrl.value = URL.createObjectURL(blob)
      previewUrl.value = previewObjectUrl.value
    } catch (e) {
      ElMessage.error('预览失败：' + e)
    } finally {
      previewLoading.value = false
    }
  }
}

watch(previewVisible, (v) => {
  if (!v && previewObjectUrl.value) {
    URL.revokeObjectURL(previewObjectUrl.value)
    previewObjectUrl.value = ''
    previewUrl.value = ''
  }
})

// 加载分块策略列表
const loadChunkingMethods = async () => {
  try {
<<<<<<< HEAD
    const response = await api.get('/kb/chunking-methods')
    if (response.data && response.data.code === 1) {
      chunkingMethods.value = response.data.data || []
      if (chunkingMethods.value.length > 0 && !selectedChunkingMethod.value) {
        selectedChunkingMethod.value = chunkingMethods.value[0].value
      }
    }
  } catch (e) {
    console.error('加载分块策略失败:', e)
    // 如果加载失败，使用默认的分块策略
      console.error('加载分块策略失败:', e)
    // 使用默认策略
    chunkingMethods.value = [
      { value: 'RECURSIVE', label: '递归字符分块', description: '按字符长度递归分割文本' },
      { value: 'PARENT_CHILD', label: '父子模式分块', description: '保留父节点上下文的分块方式' },
      { value: 'AI', label: 'AI分块', description: '基于AI的语义分块' }
=======
    const response = await api.get('/chunking/strategies')
    chunkingMethods.value = response.data.map(strategy => ({
      value: strategy.code,
      label: strategy.description,
      description: strategy.strategyDescription || getDefaultDescription(strategy.code)
    }))
  } catch (e) {
    console.error('加载分块策略失败:', e)
    // 如果加载失败，使用默认的分块策略
    chunkingMethods.value = [
      {
        value: 'RECURSIVE',
        label: '递归字符分块',
        description: '基于字符长度递归分割，适合通用文本'
      },
      {
        value: 'PARENT_CHILD',
        label: '父子模式分块',
        description: '子块精确检索，父块提供上下文，适合长文档'
      },
      {
        value: 'AI',
        label: 'AI智能分块',
        description: '基于语义理解智能分割，适合专业文档'
      }
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    ]
  }
}

// 获取默认描述
const getDefaultDescription = (code) => {
  const descriptions = {
    'RECURSIVE': '基于字符长度递归分割，适合通用文本',
    'PARENT_CHILD': '子块精确检索，父块提供上下文，适合长文档',
    'AI': '基于语义理解智能分割，适合专业文档'
  }
  return descriptions[code] || '标准分块策略'
}

onMounted(() => {
  // 加载分块策略列表
  loadChunkingMethods()
  // 完全移除初始加载，只在用户选择知识库后才加载文件列表
  connectWebSocket()
  load()
<<<<<<< HEAD
  
=======
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
})

// 监听kbId的变化，当用户选择新的知识库时重新加载文件列表
watch(() => route.params.kbId, (newKbId) => {
  if (newKbId && newKbId !== kbId.value) {
    kbId.value = newKbId
    kbName.value = route.query.kbName || '未知库'
    // 重新加载文件列表
    load()
    
    // 重新连接WebSocket到新的知识库
    disconnectWebSocket()
    connectWebSocket()
  }
})

<<<<<<< HEAD
// 启动轮询
const startPolling = (fileId) => {
  // 停止之前的轮询
  stopPolling(fileId)
  
  // 启动新的轮询，无论WebSocket是否连接，都作为备选方案
  pollingIntervals.value[fileId] = setInterval(async () => {
    try {
      const response = await api.get(`/kb/files/${fileId}/status`)
      if (response.data && response.data.code === 1) {
        const statusInfo = response.data.data
        updateFileStatus(fileId, statusInfo.status, statusInfo.message)
      }
    } catch (e) {
      console.error('轮询获取文件状态失败:', e)
    }
  }, 3000) // 每3秒轮询一次
  
  console.log('启动轮询:', fileId)
}

// 停止轮询
const stopPolling = (fileId) => {
  if (pollingIntervals.value[fileId]) {
    clearInterval(pollingIntervals.value[fileId])
    delete pollingIntervals.value[fileId]
    console.log('停止轮询:', fileId)
  }
}

// 停止所有轮询
const stopAllPolling = () => {
  Object.keys(pollingIntervals.value).forEach(fileId => {
    stopPolling(fileId)
  })
}

onUnmounted(() => {
  disconnectWebSocket()
  stopAllPolling()
=======
onUnmounted(() => {
  disconnectWebSocket()
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
})
</script>

<style scoped>
.upload-section {
  margin-bottom: 20px;
}

.chunking-selector-wrapper {
  margin-bottom: 15px;
  background-color: #f8f9fa;
  border-radius: 4px;
  border: 1px solid #ebeef5;
}

.chunking-selector-header {
  padding: 10px 15px;
  border-bottom: 1px solid #ebeef5;
  display: flex;
  align-items: center;
  font-size: 14px;
  font-weight: 500;
  color: #606266;
}

.chunking-selector-header .el-icon {
  margin-right: 6px;
}

.chunking-selector-content {
  padding: 15px;
  display: flex;
  align-items: flex-start;
  gap: 20px;
}

.strategy-detail {
  flex: 1;
}

.strategy-option-custom {
  padding: 4px 0;
}

.strategy-title {
  font-weight: bold;
  font-size: 14px;
  margin-bottom: 4px;
}

.strategy-desc {
  font-size: 12px;
  color: #909399;
  line-height: 1.2;
}

.upload-component :deep(.el-upload-dragger) {
  width: 100%;
}

.upload-text {
  margin-top: 10px;
}

.upload-main-text {
  font-size: 14px;
  color: #606266;
}

.upload-sub-text {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.upload-tips {
  margin-top: 10px;
}

.file-support {
  font-size: 12px;
  color: #909399;
  margin-bottom: 8px;
}

.file-list-header {
  display: flex;
  align-items: center;
  padding: 10px 0;
  border-bottom: 1px solid #ebeef5;
  background-color: #f5f7fa;
  font-weight: bold;
  color: #606266;
  font-size: 14px;
}

.col-name {
  flex: 1;
  padding: 0 10px;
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
}

.col-actions {
  width: 280px;
  padding: 0 10px;
}

.file-list-container {
  border-bottom: 1px solid #ebeef5;
}

.virtual-list-scroll {
  height: 500px;
  overflow-y: auto;
}

/* 预览样式 */
.preview-container {
  height: 70vh;
  overflow: hidden;
}

.text-preview-wrapper {
  height: 100%;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}

.text-virtual-scroll {
  height: 100%;
  overflow-y: auto;
}

.iframe-preview-wrapper {
  height: 100%;
}

/* 上传区域整体样式 */
.upload-section {
  margin-bottom: 30px;
}

/* 分块策略选择器包装 */
.chunking-selector-wrapper {
  background: linear-gradient(135deg, #f5f7fa 0%, #ffffff 100%);
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 20px;
  margin-bottom: 20px;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.05);
}

.chunking-selector-header {
  display: flex;
  align-items: center;
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 16px;
}

.chunking-selector-header .el-icon {
  margin-right: 8px;
  color: #409eff;
}

.chunking-selector-content {
  display: flex;
  align-items: center;
  gap: 20px;
}

.strategy-detail {
  flex: 1;
}

/* 上传组件样式 */
.upload-component {
  margin-top: 10px;
}

.upload-text {
  text-align: center;
}

.upload-main-text {
  font-size: 16px;
  color: #606266;
  margin-bottom: 8px;
}

.upload-sub-text {
  font-size: 14px;
  color: #909399;
  margin-bottom: 16px;
}

.upload-tips {
  text-align: center;
}

.file-support {
  font-size: 12px;
  color: #909399;
  margin-bottom: 10px;
}

/* 策略选项自定义样式 */
.strategy-option-custom {
  padding: 8px 0;
}

.strategy-title {
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
  font-size: 14px;
}

.strategy-desc {
  font-size: 12px;
  color: #909399;
  line-height: 1.4;
}

/* Element Plus 覆盖样式 */
:deep(.el-upload-dragger) {
  background-color: #fafbfc;
  border: 2px dashed #d9d9d9;
  border-radius: 8px;
  transition: all 0.3s ease;
}

:deep(.el-upload-dragger:hover) {
  border-color: #409eff;
  background-color: #f0f9ff;
}

:deep(.el-upload-dragger.is-dragover) {
  border-color: #67c23a;
  background-color: #f0f9ff;
}

:deep(.el-select-dropdown__item) {
  height: auto;
  padding: 12px 20px;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .chunking-selector-content {
    flex-direction: column;
    align-items: stretch;
  }
  
  .chunking-selector-content .el-select {
    width: 100% !important;
  }
}
</style>
