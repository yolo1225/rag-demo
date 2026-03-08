<template>
  <div class="segments-container">
    <!-- 页面头部 -->
    <div class="page-header">
      <div class="header-left">
        <el-button type="primary" :icon="ArrowLeft" @click="goBack" size="small">
          返回文件列表
        </el-button>
        <el-button 
          v-if="showChildrenView" 
          type="info" 
          :icon="ArrowLeft" 
          @click="backToParents" 
          size="small"
        >
          返回父块列表
        </el-button>
      </div>
      <h2>{{ supportsParentChildMode ? (showChildrenView ? '子块详情' : '父块列表') : '分段列表' }}</h2>
      <div class="file-info">
        <el-tag type="info">{{ fileName }}</el-tag>
        <el-tag type="success">
          {{ showChildrenView ? `父块 #${currentParent?.id} 的子块` : `共 ${totalSegments} 个分段` }}
        </el-tag>
      </div>
    </div>

    <!-- 视图切换与信息区 -->
    <div class="view-controls" v-if="hasParentChildSegments || supportsParentChildMode">
      <div class="view-info" v-if="supportsParentChildMode">
        <el-icon><InfoFilled /></el-icon>
        <span>当前展示模式：{{ showChildrenView ? '子块详情' : (viewMode === 'list' ? '全部列表' : '只看父块') }}</span>
      </div>
      <el-button-group v-if="supportsParentChildMode && !showChildrenView">
        <el-button 
          :type="viewMode === 'list' ? 'primary' : 'default'" 
          size="small"
          @click="switchView('list')"
        >
          全部列表
        </el-button>
        <el-button 
          :type="viewMode === 'parent' ? 'primary' : 'default'" 
          size="small"
          @click="switchView('parent')"
        >
          只看父块
        </el-button>
      </el-button-group>
    </div>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-row :gutter="20">
        <el-col :span="12">
          <el-input
            v-model="searchText"
            placeholder="搜索分段内容..."
            clearable
            @clear="loadSegments"
            @keyup.enter="loadSegments"
            size="small"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="loadSegments" size="small">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="resetSearch" size="small">
            <el-icon><Refresh /></el-icon>
            重置
          </el-button>
        </el-col>
      </el-row>
    </div>

    <!-- 分段列表 -->
    <div class="segments-list" v-loading="loading">
      <el-empty v-if="segments.length === 0" description="暂无分段数据" />
      
      <!-- 父块列表为空时的提示 -->
      <div v-else-if="viewMode === 'parent' && filteredSegments.length === 0" class="empty-parents">
        <el-empty description="该文件暂无父块数据">
          <el-button type="primary" size="small" @click="viewMode = 'list'">
            查看全部分段
          </el-button>
        </el-empty>
      </div>
      
      <!-- 子块列表为空时的提示 -->
      <div v-else-if="viewMode === 'children' && filteredSegments.length === 0" class="empty-children">
        <el-empty :description="`父块 #${currentParent?.id} 暂无子块`">
          <el-button type="primary" size="small" @click="backToParents">
            返回父块列表
          </el-button>
        </el-empty>
      </div>
      
      <div v-else class="segments-grid">
        <!-- 父块列表头部 -->
        <div class="view-controls" v-if="!showChildrenView && hasParentChildSegments">
          <div class="view-info">
            <el-icon><InfoFilled /></el-icon>
            <span>点击父块查看包含的子块，点击子块查看详细内容</span>
          </div>
        </div>
        
        <!-- 子块列表头部 -->
        <div class="view-controls" v-if="showChildrenView">
          <div class="parent-info">
            <h3>父块内容预览</h3>
            <div class="parent-content-preview">
              {{ truncateContent(currentParent?.content, 200) }}
            </div>
            <div class="parent-actions">
              <el-button type="primary" size="small" @click="backToParents">
                返回父块列表
              </el-button>
            </div>
          </div>
        </div>
        <!-- 父块卡片 -->
        <el-card 
          v-for="segment in filteredSegments" 
          :key="segment.id"
          class="segment-card"
          shadow="hover"
          :class="getSegmentCardClass(segment)"
          @click="handleSegmentClick(segment)"
          style="cursor: pointer;"
          v-if="!showChildrenView"
        >
          <template #header>
            <div class="segment-header">
              <span class="segment-id">#{{ segment.id }}</span>
              <div class="segment-actions">
                <el-button 
                  type="primary" 
                  link 
                  size="small"
                  @click.stop="viewSegmentDetail(segment)"
                >
                  查看详情
                </el-button>
                <el-button 
                  type="primary" 
                  link 
                  size="small"
                  @click.stop="viewParentChildren(segment)"
                  v-if="segment.chunkType === 'parent' && (segment.childCount > 0 || getChildCount(segment.id) > 0)"
                >
                  查看子块 ({{ segment.childCount || getChildCount(segment.id) }})
                </el-button>
                <el-popconfirm
                  title="确定要删除这个分段吗？"
                  @confirm="deleteSegment(segment.id)"
                >
                  <template #reference>
                    <el-button type="danger" link size="small">删除</el-button>
                  </template>
                </el-popconfirm>
              </div>
            </div>
          </template>
          
          <div class="segment-content">
            <div class="content-text">{{ truncateContent(segment.content) }}</div>
            <div class="segment-stats">
              <el-tag size="small" type="info">
                长度: {{ segment.contentLength }} 字符
              </el-tag>
              <el-tag size="small" type="info">
                词数: {{ segment.wordCount }} 词
              </el-tag>
              <el-tag size="small" type="info">
                {{ formatDate(segment.createdAt) }}
              </el-tag>
            </div>
          </div>
        </el-card>
        
        <!-- 子块卡片 -->
        <template v-if="showChildrenView" v-for="segment in filteredSegments" :key="segment.id">
          <el-card 
            class="segment-card child-card"
            shadow="hover"
            @click="handleChildClick(segment)"
            style="cursor: pointer;"
          >
            <template #header>
              <div class="segment-header">
                <div class="header-left">
                  <span class="segment-id">#{{ segment.id }}</span>
                  <el-tag type="success" size="small">子块</el-tag>
                  <span class="parent-ref">父块 #{{ segment.parent?.id || segment.parentId }}</span>
                </div>
                <div class="segment-actions">
                  <el-button 
                    type="primary" 
                    link 
                    size="small"
                    @click.stop="viewSegmentDetail(segment)"
                  >
                    查看详情
                  </el-button>
                </div>
              </div>
            </template>
            
            <div class="segment-content">
              <div class="content-text">{{ truncateContent(segment.content) }}</div>
              <div class="segment-stats">
                <el-tag size="small" type="info">
                  长度: {{ segment.contentLength }} 字符
                </el-tag>
                <el-tag size="small" type="info">
                  词数: {{ segment.wordCount }} 词
                </el-tag>
                <el-tag size="small" type="info">
                  {{ formatDate(segment.createdAt) }}
                </el-tag>
              </div>
            </div>
          </el-card>
        </template>
      </div>

      <!-- 分页 -->
      <div class="pagination-container">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :total="totalSegments"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handleCurrentChange"
        />
      </div>
    </div>

    <!-- 分段详情对话框 -->
    <el-dialog
      v-model="detailDialogVisible"
      title="分段详情"
      width="60%"
      top="5vh"
    >
      <div v-if="selectedSegment" class="segment-detail">
        <div class="detail-header">
          <h3>分段 #{{ selectedSegment.id }}</h3>
          <div class="detail-stats">
            <el-tag :type="getChunkTypeTag(selectedSegment.chunkType)">
              {{ getChunkTypeLabel(selectedSegment.chunkType) }}
            </el-tag>
            <el-tag type="info">{{ selectedSegment.contentLength }} 字符</el-tag>
            <el-tag type="info">{{ selectedSegment.wordCount }} 词</el-tag>
            <el-tag type="info">{{ formatDate(selectedSegment.createdAt) }}</el-tag>
          </div>
        </div>
        
        <div class="detail-content">
          <h4>完整内容：</h4>
          <el-input
            type="textarea"
            v-model="selectedSegment.content"
            :rows="15"
            readonly
            class="content-textarea"
          />
        </div>
      </div>
      
      <template #footer>
        <el-button @click="detailDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Search, Refresh, InfoFilled } from '@element-plus/icons-vue'
import api from '@/utils/api'

const router = useRouter()
const route = useRoute()

// 路由参数
const kbId = route.params.kbId
const fileId = route.params.fileId
const fileName = ref(route.query.fileName || '未知文件')

// 数据相关
const segments = ref([])
const loading = ref(false)
const searchText = ref('')
const currentPage = ref(1)
const pageSize = ref(20)
const totalSegments = ref(0)

// 详情对话框
const detailDialogVisible = ref(false)
const selectedSegment = ref(null)

// 视图模式
const viewMode = ref('parent') // 默认只显示父块
const selectedParentId = ref(null)
const currentParent = ref(null)
const showChildrenView = ref(false)
const supportsParentChildMode = ref(false) // 是否支持父子模式

// 返回文件列表
const goBack = () => {
  // 从localStorage获取知识库名称，如果不存在则使用默认值
  const kbName = localStorage.getItem('selectedKbName') || '知识库'
  
  router.push({
    name: 'KbFiles',
    params: { kbId },
    query: { kbName }
  })
}

// 切换视图模式
const switchView = (mode) => {
  if (viewMode.value === mode) return
  viewMode.value = mode
  currentPage.value = 1
<<<<<<< HEAD
  // 切换视图时需要重新加载数据，因为不同视图需要不同的数据
=======
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  loadSegments()
}

// 加载分段数据
const loadSegments = async () => {
  loading.value = true
  try {
<<<<<<< HEAD
    // 如果当前在子块视图，不需要重新加载数据
    if (showChildrenView.value && currentParent.value) {
      loading.value = false
      return
    }
    
    // 根据视图模式决定查询参数
    let chunkTypeParam = ''
    
    // 根据视图模式使用不同的API端点
    if (viewMode.value === 'parent') {
      chunkTypeParam = 'parent'
    }
    const response = await api.get(
      `/kb/${kbId}/files/${fileId}/segments`,
=======
    // 根据视图模式决定是否添加类型过滤
    let chunkTypeParam = ''
    if (viewMode.value === 'parent') {
      chunkTypeParam = 'parent'
    }
    
    const response = await api.get(
      `/knowledge-base/${kbId}/files/${fileId}/segments`,
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      {
        params: {
          page: currentPage.value - 1,
          size: pageSize.value,
          search: searchText.value,
          chunkType: chunkTypeParam
        }
      }
    )
    
<<<<<<< HEAD
    if (response.data.code === 1) {
      const segmentsData = response.data.data.data
      
      // 从文件信息中获取分块策略
      const chunkingMethod = response.data.data.file?.chunkingMethod
=======
    if (response.data.success) {
      const allSegments = response.data.data
      
      // 从文件信息中获取分块策略
      const chunkingMethod = response.data.file?.chunkingMethod
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      const isParentChild = chunkingMethod === 'PARENT_CHILD'
      supportsParentChildMode.value = isParentChild
      
      // 如果不是父子模式，强制切换到列表视图
      if (!isParentChild && viewMode.value === 'parent') {
        viewMode.value = 'list'
<<<<<<< HEAD
      }
      
      segments.value = segmentsData
      totalSegments.value = response.data.data.total
      
      console.log('加载的分段数据:', segmentsData)
      console.log('当前页父块数量:', segmentsData.filter(s => s.chunkType === 'parent').length)
      console.log('当前页子块数量:', segmentsData.filter(s => s.chunkType === 'child').length)
      console.log('总分段数量:', totalSegments.value)
      
      // 显示加载成功提示
      if (segmentsData.length > 0) {
        ElMessage.success(`成功加载 ${segmentsData.length} 个分段`)
      }
    } else {
      ElMessage.error(response.data.msg || '获取分段数据失败')
=======
        loadSegments() // 重新加载以获取所有分块
        return
      }
      
      segments.value = allSegments
      totalSegments.value = response.data.total
    } else {
      ElMessage.error(response.data.message || '获取分段数据失败')
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    }
  } catch (error) {
    console.error('加载分段数据失败:', error)
    ElMessage.error('加载分段数据失败: ' + error.message)
  } finally {
    loading.value = false
  }
}

// 重置搜索
const resetSearch = () => {
  searchText.value = ''
  currentPage.value = 1
  loadSegments()
}

// 分页处理
const handleSizeChange = (val) => {
  pageSize.value = val
  currentPage.value = 1
  loadSegments()
}

const handleCurrentChange = (val) => {
  currentPage.value = val
  loadSegments()
}

// 查看分段详情
const viewSegmentDetail = (segment) => {
  selectedSegment.value = segment
  detailDialogVisible.value = true
}

// 删除分段
const deleteSegment = async (segmentId) => {
  try {
    const response = await api.delete(
<<<<<<< HEAD
      `/kb/${kbId}/files/${fileId}/segments/${segmentId}`
    )
    
    if (response.data.code === 1) {
      ElMessage.success('分段删除成功')
      loadSegments() // 重新加载数据
    } else {
      ElMessage.error(response.data.msg || '删除分段失败')
=======
      `/knowledge-base/${kbId}/files/${fileId}/segments/${segmentId}`
    )
    
    if (response.data.success) {
      ElMessage.success('分段删除成功')
      loadSegments() // 重新加载数据
    } else {
      ElMessage.error(response.data.message || '删除分段失败')
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    }
  } catch (error) {
    console.error('删除分段失败:', error)
    ElMessage.error('删除分段失败: ' + error.message)
  }
}

// 计算属性：过滤后的分段
const filteredSegments = computed(() => {
<<<<<<< HEAD
  // 当前在后端已经根据viewMode过滤了数据，这里主要是处理子块视图
  if (viewMode.value === 'children' && currentParent.value) {
=======
  if (viewMode.value === 'parent') {
    return segments.value.filter(segment => segment.chunkType === 'parent')
  } else if (viewMode.value === 'children' && currentParent.value) {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    // 优先使用父块对象中携带的子块数据
    if (currentParent.value.children && currentParent.value.children.length > 0) {
      // 确保子块也有parent引用（为了UI显示）
      return currentParent.value.children.map(child => ({
        ...child,
        parent: currentParent.value
      }))
    }
    
<<<<<<< HEAD
    // 从当前分段数据中过滤出当前父块的子块
    const childSegments = segments.value.filter(segment => {
=======
    return segments.value.filter(segment => {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      // 检查是否为子块且父块ID匹配
      if (segment.chunkType === 'child') {
        // 优先使用parent字段中的id，其次使用parentId字段
        const segmentParentId = segment.parent?.id || segment.parentId;
        return segmentParentId === currentParent.value.id;
      }
      return false;
    })
<<<<<<< HEAD
    
    // 为子块添加父块引用
    return childSegments.map(child => ({
      ...child,
      parent: currentParent.value
    }))
  }
  
  // 父块视图和全部列表视图，直接使用后端分页数据
=======
  }
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  return segments.value
})

// 计算属性：是否存在父子分段
const hasParentChildSegments = computed(() => {
  return segments.value.some(segment => segment.chunkType === 'parent' || segment.chunkType === 'child')
})

// 处理分段点击
const handleSegmentClick = (segment) => {
  if (segment.chunkType === 'parent') {
    viewParentChildren(segment)
  } else {
    viewSegmentDetail(segment)
  }
}

// 在子块视图中点击子块
const handleChildClick = (child) => {
  viewSegmentDetail(child)
}

// 查看父块的子块 - 切换到子块视图
<<<<<<< HEAD
const viewParentChildren = async (parentSegment) => {
  try {
    // 保存当前父块
    currentParent.value = parentSegment
    
    // 如果父块已经有子块数据，直接显示
    if (parentSegment.children && parentSegment.children.length > 0) {
      // 切换到子块视图
      viewMode.value = 'children'
      showChildrenView.value = true
      
      console.log('使用已有子块数据，父块ID:', parentSegment.id)
      console.log('父块包含的子块数量:', parentSegment.children.length)
      return
    }
    
    // 如果当前没有子块数据，直接从后端API获取
    try {
      loading.value = true
      const response = await api.get(`/kb/${kbId}/files/${fileId}/segments/${parentSegment.id}/children`, {
        params: {
          page: 0,
          size: 100
        }
      })
      
      if (response.data.code === 1) {
        const childSegments = response.data.data.data
        
        if (childSegments.length > 0) {
          // 将获取到的子块添加到segments数组中，避免重复
          const existingChildIds = new Set(segments.value.map(s => s.id))
          const newChildSegments = childSegments.filter(child => !existingChildIds.has(child.id))
          
          if (newChildSegments.length > 0) {
            segments.value = [...segments.value, ...newChildSegments]
          }
          
          // 切换到子块视图
          viewMode.value = 'children'
          showChildrenView.value = true
          
          console.log('从API获取子块数据，父块ID:', parentSegment.id)
          console.log('父块包含的子块数量:', childSegments.length)
        } else {
          ElMessage.info('该父块暂无子块数据')
        }
      } else {
        ElMessage.error(response.data.msg || '获取子块数据失败')
      }
    } catch (apiError) {
      console.error('API获取子块失败:', apiError)
      ElMessage.error('获取子块数据失败: ' + (apiError.message || '未知错误'))
    } finally {
      loading.value = false
    }
    
  } catch (error) {
    console.error('切换到子块视图失败:', error)
    ElMessage.error('切换到子块视图失败: ' + error.message)
  }
=======
const viewParentChildren = (parentSegment) => {
  currentParent.value = parentSegment
  viewMode.value = 'children'
  showChildrenView.value = true
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
}

// 返回父块列表
const backToParents = () => {
  viewMode.value = 'parent'
  currentParent.value = null
  showChildrenView.value = false
}

// 获取分块类型标签样式
const getChunkTypeTag = (chunkType) => {
  switch (chunkType) {
    case 'parent': return 'warning'
    case 'child': return 'success'
    default: return 'info'
  }
}

// 获取分块类型标签文本
const getChunkTypeLabel = (chunkType) => {
  switch (chunkType) {
    case 'parent': return '父块'
    case 'child': return '子块'
    default: return '普通'
  }
}

// 获取卡片样式类
const getSegmentCardClass = (segment) => {
  return {
    'parent-card': segment.chunkType === 'parent',
    'child-card': segment.chunkType === 'child'
  }
}

// 获取子块数量
const getChildCount = (parentId) => {
<<<<<<< HEAD
  // 首先检查父块对象本身是否有childCount字段
  const parentSegment = segments.value.find(segment => segment.id === parentId)
  if (parentSegment && parentSegment.childCount !== undefined) {
    return parentSegment.childCount
  }
  
  // 如果没有，则从所有分段中计算
=======
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  return segments.value.filter(segment => {
    if (segment.chunkType === 'child') {
      // 优先使用parent字段中的id，其次使用parentId字段
      const segmentParentId = segment.parent?.id || segment.parentId;
      return segmentParentId === parentId;
    }
    return false;
  }).length
}

// 工具函数
const truncateContent = (content, maxLength = 200) => {
  if (!content) return ''
  return content.length > maxLength ? content.substring(0, maxLength) + '...' : content
}

const formatDate = (dateString) => {
  if (!dateString) return ''
  const date = new Date(dateString)
  return date.toLocaleString('zh-CN')
}

// 生命周期
onMounted(() => {
  loadSegments()
})
</script>

<style scoped>
.segments-container {
  padding: 20px;
  background-color: #f5f5f5;
  min-height: 100vh;
}

.page-header {
  display: flex;
  align-items: center;
  gap: 20px;
  margin-bottom: 20px;
  padding: 20px;
  background: white;
  border-radius: 8px;
  box-shadow: 0 2px 4px rgba(0,0,0,0.1);
}

.page-header h2 {
  margin: 0;
  color: #333;
}

.file-info {
  display: flex;
  gap: 10px;
  margin-left: auto;
}

.search-bar {
  margin-bottom: 20px;
  padding: 20px;
  background: white;
  border-radius: 8px;
  box-shadow: 0 2px 4px rgba(0,0,0,0.1);
}

.segments-list {
  background: white;
  border-radius: 8px;
  box-shadow: 0 2px 4px rgba(0,0,0,0.1);
  padding: 20px;
}

.segments-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(400px, 1fr));
  gap: 20px;
  margin-bottom: 20px;
}

.segment-card {
  transition: transform 0.2s;
}

.segment-card:hover {
  transform: translateY(-2px);
}

.segment-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.segment-id {
  font-weight: bold;
  color: #409EFF;
}

.segment-actions {
  display: flex;
  gap: 10px;
}

.segment-content {
  padding: 10px 0;
}

.content-text {
  color: #666;
  line-height: 1.6;
  margin-bottom: 15px;
  max-height: 100px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.segment-stats {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.pagination-container {
  display: flex;
  justify-content: center;
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid #eee;
}

/* 视图控制区域样式 */
.view-controls {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
  padding: 15px 20px;
  background: white;
  border-radius: 8px;
  box-shadow: 0 2px 4px rgba(0,0,0,0.1);
}

.view-info {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #666;
  font-size: 14px;
}

/* 父块预览区样式 */
.parent-info {
  background: #f8f9fa;
  border: 1px solid #e9ecef;
  border-radius: 8px;
  padding: 20px;
  margin-bottom: 20px;
}

.parent-info h3 {
  margin: 0 0 15px 0;
  color: #495057;
  font-size: 16px;
  font-weight: 600;
}

.parent-content-preview {
  background: white;
  border: 1px solid #dee2e6;
  border-radius: 6px;
  padding: 15px;
  margin-bottom: 15px;
  font-size: 14px;
  line-height: 1.6;
  color: #495057;
  max-height: 120px;
  overflow-y: auto;
}

.parent-actions {
  display: flex;
  gap: 10px;
}

.segment-detail {
  padding: 20px;
}

.detail-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
  padding-bottom: 15px;
  border-bottom: 1px solid #eee;
}

.detail-stats {
  display: flex;
  gap: 10px;
}

.detail-content h4 {
  margin-bottom: 10px;
  color: #333;
}

.content-textarea {
  font-family: 'Consolas', 'Monaco', monospace;
  font-size: 14px;
  line-height: 1.6;
}

/* 父块和子块视觉区分 */
.parent-card {
  border: 2px solid #f9c74f;
  background: linear-gradient(135deg, #fff7e6 0%, #fffaf0 100%);
  cursor: pointer;
  transition: all 0.3s ease;
}

.parent-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(249, 199, 79, 0.3);
}

.child-card {
  border: 2px solid #4dabf7;
  background: linear-gradient(135deg, #f0f9ff 0%, #f8fbff 100%);
  cursor: pointer;
  transition: all 0.3s ease;
}

.child-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(77, 171, 247, 0.3);
}

.parent-card .segment-header {
  border-bottom: 2px solid #f9c74f;
}

.child-card .segment-header {
  border-bottom: 2px solid #4dabf7;
}

@media (max-width: 768px) {
  .segments-grid {
    grid-template-columns: 1fr;
  }
  
  .page-header {
    flex-direction: column;
    align-items: flex-start;
    gap: 15px;
  }
  
  .file-info {
    margin-left: 0;
  }
}

/* 父块子块关系对话框样式 */
:deep(.parent-children-dialog) {
  width: 70%;
  max-width: 800px;
}

:deep(.parent-children-dialog .el-message-box__content) {
  max-height: 500px;
  overflow-y: auto;
}

/* 父子模式特定样式 */
.view-mode-indicator {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  background: #f0f9ff;
  border: 1px solid #b3d8ff;
  border-radius: 6px;
  color: #409eff;
  font-size: 14px;
  margin-bottom: 15px;
}

.child-count-badge {
  background: #52c41a;
  color: white;
  padding: 2px 6px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: bold;
}

/* 响应式调整 */
@media (max-width: 768px) {
  :deep(.parent-children-dialog) {
    width: 95%;
  }
  
  .segments-grid {
    grid-template-columns: 1fr;
  }
  
  .segment-header {
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
  }
  
  .segment-actions {
    align-self: flex-end;
  }
}

/* 空状态样式 */
.empty-parents, .empty-children {
  padding: 40px 20px;
  text-align: center;
}
</style>
