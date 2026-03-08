<template>
  <div>
    <!-- 知识库管理区域 -->
    <el-card>
      <template #header>
        <span>知识库管理</span>
        <el-button type="primary" size="small" style="float: right" @click="openAdd">新建知识库</el-button>
      </template>

      <!-- 搜索和筛选区域 -->
      <el-row :gutter="20" style="margin-bottom: 20px;">
        <el-col :span="8">
          <el-input
            v-model="searchText"
<<<<<<< HEAD
            placeholder="搜索知识库名称"
=======
            placeholder="搜索知识库名称或描述"
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
            clearable
            @input="filterKnowledgeBases"
            size="small"
          >
            <template #prefix>
              <el-icon><Search /></el-icon>
            </template>
          </el-input>
        </el-col>
        <el-col :span="6">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            size="small"
            @change="filterKnowledgeBases"
            style="width: 100%;"
          />
        </el-col>
        <el-col :span="4">
          <el-button @click="resetFilters" size="small">重置筛选</el-button>
        </el-col>
      </el-row>

      <el-table :data="filteredKbs" size="small" stripe empty-text="暂无数据">
<<<<<<< HEAD
=======
        <el-table-column prop="id" label="ID" width="80" />
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
        <el-table-column prop="name" label="名称" />
        <el-table-column prop="description" label="描述" />   <!-- ✅ 正确字段 -->
        <el-table-column label="创建者" width="140">
          <template #default="{ row }">
            <el-tag size="small" type="info">{{ row.creatorName || '未知创建者' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" />
        <el-table-column label="操作" width="200">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="selectKnowledgeBase(row)">管理文件</el-button>
            <el-popconfirm title="确定删除？" @confirm="delKb(row.id)">
              <template #reference>
                <el-button link type="danger">删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新建 / 编辑弹窗 -->
    <el-dialog v-model="show" :title="isAdd ? '新建知识库' : '编辑知识库'" width="420" @closed="resetForm">
      <el-form :model="form" label-width="90">
        <el-form-item label="名称" required>
          <el-input v-model="form.name" placeholder="请输入知识库名称" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请输入描述" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="show = false">取 消</el-button>
        <el-button type="primary" @click="save">确 定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Search, UploadFilled, Loading } from '@element-plus/icons-vue'
import { io } from 'socket.io-client'
import api from '@/utils/api'

const router = useRouter()
const route = useRoute()

// 知识库管理相关状态
const kbs = ref([])
const filteredKbs = ref([])
const show = ref(false)
const isAdd = ref(true)
const form = reactive({ id: null, name: '', description: '' })
const searchText = ref('')
const dateRange = ref([])

// 加载知识库列表
const loadKnowledgeBases = async () => {
  try {
<<<<<<< HEAD
    console.log('开始加载知识库列表...')
    
    // 构建查询参数
    const kbQueryParam = {}
    if (searchText.value) kbQueryParam.search = searchText.value
    if (dateRange.value && dateRange.value.length === 2) {
      // 检查日期格式并转换为yyyy-MM-dd格式的字符串
      console.log('原始日期范围:', dateRange.value)
      // 转换日期格式为yyyy-MM-dd
      const startDate = new Date(dateRange.value[0])
      const endDate = new Date(dateRange.value[1])
      kbQueryParam.startDate = startDate.toISOString().split('T')[0]
      kbQueryParam.endDate = endDate.toISOString().split('T')[0]
    }
    console.log('传递的查询参数:', kbQueryParam)
    const res = await api.get('/kb', { params: kbQueryParam })
    console.log('知识库列表API响应:', res)
    
    // 检查API响应
    if (!res) {
      console.error('API返回空')
      ElMessage.error('获取知识库失败：API无响应')
      kbs.value = []
      filteredKbs.value = []
      return
    }
    
    // 检查响应数据
    if (!res.data) {
      console.error('API返回无data字段')
      ElMessage.error('获取知识库失败：无数据返回')
      kbs.value = []
      filteredKbs.value = []
      return
    }
    
    console.log('后端返回的数据:', res.data)
    
    // 检查后端返回状态
    if (res.data.code === 1) {
      // 成功获取数据
      const kbList = res.data.data || []
      console.log('解析出的知识库列表:', kbList)
      console.log('知识库数量:', kbList.length)
      
      // 确保是数组
      if (Array.isArray(kbList)) {
        kbs.value = kbList
        filteredKbs.value = kbList
        ElMessage.success(`成功加载 ${kbList.length} 个知识库`)
      } else {
        console.error('后端返回的data不是数组:', kbList)
        ElMessage.error('获取知识库失败：数据格式错误')
        kbs.value = []
        filteredKbs.value = []
      }
    } else {
      // 后端返回错误
      console.error('后端返回错误:', res.data.msg)
      ElMessage.error('获取知识库失败：' + (res.data.msg || '未知错误'))
      kbs.value = []
      filteredKbs.value = []
    }
  } catch (e) {
    console.error('加载知识库列表异常:', e)
    ElMessage.error('加载知识库列表失败：' + (e.message || e))
=======
    const res = await api.get('/kb')
    kbs.value = Array.isArray(res) ? res : (res?.data ?? [])
    filterKnowledgeBases() // 初始化筛选
  } catch (e) {
    ElMessage.error('加载知识库列表失败：' + e)
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
    kbs.value = []
    filteredKbs.value = []
  }
}

// 知识库筛选函数
const filterKnowledgeBases = () => {
<<<<<<< HEAD
  // 直接调用loadKnowledgeBases，由后端处理筛选
  loadKnowledgeBases()
=======
  let filtered = kbs.value

  // 按搜索文本筛选
  if (searchText.value) {
    const search = searchText.value.toLowerCase()
    filtered = filtered.filter(kb => 
      (kb.name || '').toLowerCase().includes(search) || 
      (kb.description || '').toLowerCase().includes(search)
    )
  }

  // 按日期范围筛选
  if (dateRange.value && dateRange.value.length === 2) {
    const [startDate, endDate] = dateRange.value
    const start = new Date(startDate).getTime()
    const end = new Date(endDate).getTime()
    
    filtered = filtered.filter(kb => {
      const kbDate = new Date(kb.createdAt).getTime()
      return kbDate >= start && kbDate <= end
    })
  }

  filteredKbs.value = filtered
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
}

// 重置知识库筛选条件
const resetFilters = () => {
  searchText.value = ''
  dateRange.value = []
  filterKnowledgeBases()
}

// 重置表单
const resetForm = () => Object.assign(form, { id: null, name: '', description: '' })

// 打开新建知识库弹窗
const openAdd = () => { isAdd.value = true; resetForm(); show.value = true }

// 打开编辑知识库弹窗
const openEdit = row => { isAdd.value = false; Object.assign(form, row); show.value = true }

// 保存知识库
const save = async () => {
  if (!form.name) return ElMessage.warning('请输入名称')
  try {
    isAdd.value ? await api.post('/kb', form) : await api.put(`/kb/${form.id}`, form)
    ElMessage.success(isAdd.value ? '已创建' : '已修改')
    show.value = false
    await loadKnowledgeBases()
  } catch (e) {
    ElMessage.error('保存失败：' + e)
  }
}

// 删除知识库
const delKb = async id => {
  try {
    await api.delete(`/kb/${id}`)
    ElMessage.success('已删除')
    await loadKnowledgeBases()
  } catch (e) {
    ElMessage.error('删除失败：' + e)
  }
}

// 选择知识库并跳转到文件管理页面
const selectKnowledgeBase = (kb) => {
  // 存储选中的知识库ID到localStorage
  localStorage.setItem('selectedKbId', kb.id)
  localStorage.setItem('selectedKbName', kb.name)
  // 跳转到文件管理页面
  router.push({ 
    name: 'KbFiles', 
    params: { kbId: kb.id }, 
    query: { kbName: kb.name } 
  })
}

// 页面挂载时加载知识库列表
onMounted(() => {
  loadKnowledgeBases()
})
</script>

<style scoped>
/* 知识库管理区域样式 */
.kb-management-area {
  margin-bottom: 30px;
}

.kb-management-area .el-card__header {
  padding: 15px 20px;
}

/* 标签样式 */
.el-tag {
  margin-left: 10px;
}

/* 分页样式 */
.pagination {
  margin-top: 20px;
  text-align: right;
}

/* 筛选区域样式 */
.filter-area {
  margin-bottom: 20px;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

/* 操作按钮样式 */
.action-buttons {
  display: flex;
  gap: 5px;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .filter-area {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>
