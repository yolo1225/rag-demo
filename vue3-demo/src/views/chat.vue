<template>
  <div class="chat-wrapper">
    <div class="chat-body" ref="chatBox">
      <div v-for="(m, idx) in messages" :key="idx" :class="['msg-row', m.isBot ? 'bot' : 'user']">
        <img class="avatar" :src="m.isBot ? botAvatar : userAvatar" />
        <div class="bubble-wrapper">
          <div class="bubble" v-html="m.html || m.text"></div>
          <el-icon v-if="m.isBot" class="copy-msg" title="复制整条消息" @click="copyText(m.text)">
            <CopyDocument />
          </el-icon>
          <!-- 用户消息复制按钮 -->
          <el-icon 
            v-if="!m.isBot" 
            class="copy-user-msg" 
            title="复制消息" 
            @click="copyUserMessage(m.text)"
          >
            <CopyDocument />
          </el-icon>
          <div v-if="m.isBot && m.contexts && m.contexts.length" class="ctx-toggle" @click="m.showCtx = !m.showCtx">
            检索片段 ({{ m.contexts.length }}) {{ m.showCtx ? '▲' : '▼' }}
          </div>
          <div v-if="m.isBot && m.showCtx" class="ctx-panel">
            <div v-for="(c, ci) in m.contexts" :key="ci" class="ctx-item">
              <div class="ctx-meta">{{ c.source }} · 相似度 {{ Number(c.similarity).toFixed(2) }}</div>
              <div class="ctx-content">{{ trunc(c.content) }}</div>
            </div>
          </div>
          <div v-if="m.isBot && m.contexts && m.contexts.length" class="ctx-view-all" @click="openCtxDrawer(idx)">查看全部分段</div>
        </div>
      </div>

      <div v-if="streamingMessage" class="msg-row bot">
        <img class="avatar" :src="botAvatar" />
        <div class="bubble"><span v-html="streamingHtml"></span><span class="cursor">|</span></div>
      </div>
    </div>

    <div class="chat-footer">
      <div class="kb-selector-toggle" @click="openKbSelector">
        <el-tooltip content="点击选择知识库" placement="top">
          <el-icon class="kb-icon">
            <Folder />
          </el-icon>
        </el-tooltip>
        <span class="kb-label">{{ selectedKbLabel }}</span>
      </div>
<<<<<<< HEAD
      <div class="transform-query-toggle" @click="toggleQueryTransformation">
        <el-tooltip 
          :content="enableQueryTransformation ? '点击禁用查询转换' : '点击启用查询转换'" 
          placement="top"
        >
          <el-icon :class="['transform-icon', { 'enabled': enableQueryTransformation }]">
            <Refresh />
=======
      <div class="expand-query-toggle" @click="toggleQueryExpansion">
        <el-tooltip 
          :content="enableQueryExpansion ? '点击禁用查询扩展' : '点击启用查询扩展'" 
          placement="top"
        >
          <el-icon :class="['expand-icon', { 'enabled': enableQueryExpansion }]">
            <Expand />
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
          </el-icon>
        </el-tooltip>
      </div>
      
      <!-- 知识库选择弹窗 -->
      <el-dialog v-model="kbSelectorVisible" title="选择知识库" width="400px" class="kb-selector-dialog">
        <div class="kb-list">
          <div 
            v-for="kb in knowledgeBases" 
            :key="kb.id" 
            class="kb-item"
            :class="{ 'selected': selectedKnowledgeBase === kb.id }"
            @click="selectKnowledgeBase(kb)"
          >
            <el-icon class="kb-item-icon"><Folder /></el-icon>
            <span class="kb-item-name">{{ kb.name }}</span>
          </div>
          <div 
            class="kb-item"
            :class="{ 'selected': selectedKnowledgeBase === null }"
            @click="selectKnowledgeBase(null)"
          >
            <el-icon class="kb-item-icon"><Search /></el-icon>
            <span class="kb-item-name">不使用知识库</span>
          </div>
        </div>
      </el-dialog>
      <input v-model="inputText" placeholder="请输入您的问题..." @keyup.enter="sendText" :disabled="isStreaming" class="chat-input" />
      <button @click="sendText" :disabled="isStreaming" class="send-btn">发送</button>
      <button v-if="isStreaming" @click="stopStreaming" class="stop-btn">停止</button>
    </div>

    <el-drawer v-model="ctxDrawerVisible" title="检索片段" size="45%" direction="rtl" :append-to-body="true" class="ctx-drawer">
      <div class="ctx-drawer-bar">
        <div class="ctx-count">共 {{ sortedContexts.length }} 段</div>
        <el-select v-model="ctxSortMode" size="small" class="ctx-sort">
          <el-option label="按重排顺序" value="rank" />
          <el-option label="按相似度" value="sim" />
          <el-option label="按来源文件" value="src" />
        </el-select>
      </div>
      <div class="ctx-drawer-body">
        <div class="ctx-list">
          <div 
            v-for="(c, i) in sortedContexts" 
            :key="i" 
            :class="['ctx-list-item', i === ctxSelectedIndex ? 'active' : '']"
            @click="selectCtx(i)"
          >
            <div class="ctx-list-title">#{{ i + 1 }} · {{ c.source }}</div>
            <div class="ctx-list-sub">相似度 {{ simFmt(c.similarity) }}</div>
          </div>
        </div>
        <div class="ctx-detail" v-if="sortedContexts.length">
          <div class="ctx-detail-head">
            <div class="ctx-detail-title">#{{ ctxSelectedIndex + 1 }} · {{ sortedContexts[ctxSelectedIndex].source }}</div>
            <div class="ctx-detail-meta">相似度 {{ simFmt(sortedContexts[ctxSelectedIndex].similarity) }}</div>
          </div>
          <div class="ctx-detail-content">{{ sortedContexts[ctxSelectedIndex].content }}</div>
          <div class="ctx-detail-actions">
            <el-button size="small" @click="prevCtx" :disabled="ctxSelectedIndex <= 0">上一段</el-button>
            <el-button size="small" @click="nextCtx" :disabled="ctxSelectedIndex >= sortedContexts.length - 1">下一段</el-button>
            <el-button size="small" type="primary" @click="copyText(sortedContexts[ctxSelectedIndex].content)">复制内容</el-button>
          </div>
        </div>
      </div>
    </el-drawer>

  </div>
</template>

<script setup>
import { ref, nextTick, computed, onMounted } from 'vue'
import axios from 'axios'
import MarkdownIt from 'markdown-it'
import mdHjs from 'markdown-it-highlightjs'
import 'highlight.js/styles/github.css'
<<<<<<< HEAD
import { CopyDocument, Search, Expand, Folder, Refresh } from '@element-plus/icons-vue'
=======
import { CopyDocument, Search, Expand, Folder } from '@element-plus/icons-vue'
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
import { ElMessage, ElTooltip } from 'element-plus'
import userPng from '@/assets/avatar/user.png'
import botPng from '@/assets/avatar/bot.png'
import api from '@/utils/api'

const md = new MarkdownIt({ html: true, linkify: true }).use(mdHjs)
const userAvatar = userPng
const botAvatar = botPng

  const messages = ref([])
  const inputText = ref('')
  const chatBox = ref(null)
  const streamingMessage = ref('')
  const isStreaming = ref(false)
  const abortController = ref(null)
<<<<<<< HEAD
  const streamingTimer = ref(null)
=======
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  const streamingHtml = computed(() => md.render(streamingMessage.value))
  const lastContexts = ref([])
  const ctxDrawerVisible = ref(false)
  const ctxDrawerMsgIndex = ref(null)
  const ctxSelectedIndex = ref(0)
  const ctxSortMode = ref('rank')

// 知识库相关
const knowledgeBases = ref([])
const selectedKnowledgeBase = ref(null)
const kbSelectorVisible = ref(false)


// 计算选中的知识库标签
const selectedKbLabel = computed(() => {
  if (!selectedKnowledgeBase.value) {
    return '选择知识库'
  }
  const kb = knowledgeBases.value.find(k => k.id === selectedKnowledgeBase.value)
  return kb ? kb.name : '选择知识库'
})

<<<<<<< HEAD
// 查询转换相关
const enableQueryTransformation = ref(false)

// 切换查询转换状态
function toggleQueryTransformation() {
  enableQueryTransformation.value = !enableQueryTransformation.value
=======
// 查询扩展相关
const enableQueryExpansion = ref(true)

// 切换查询扩展状态
function toggleQueryExpansion() {
  enableQueryExpansion.value = !enableQueryExpansion.value
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
}

// 打开知识库选择器
function openKbSelector() {
  kbSelectorVisible.value = true
}

// 选择知识库
function selectKnowledgeBase(kb) {
  selectedKnowledgeBase.value = kb ? kb.id : null
  kbSelectorVisible.value = false
}

// 复制用户消息
function copyUserMessage(text) {
  if (!text) return
  
  navigator.clipboard.writeText(text).then(() => {
    ElMessage.success('已复制到剪贴板')
  }).catch(err => {
    ElMessage.error('复制失败: ' + err)
  })
}



// 获取知识库列表
async function fetchKnowledgeBases() {
  try {
    const res = await api.get('/kb')
<<<<<<< HEAD
    // 正确处理后端返回的数据格式
    knowledgeBases.value = Array.isArray(res.data.data) ? res.data.data : []
=======
    knowledgeBases.value = Array.isArray(res) ? res : (res?.data ?? [])
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  } catch (error) {
    console.error('获取知识库列表出错:', error)
    ElMessage.error('获取知识库列表出错')
  }
}

/* 复制文本 */
  function copyText(text) {
    navigator.clipboard.writeText(text).then(() => ElMessage.success('已复制'))
  }

  function trunc(t, n = 300) {
    if (!t) return ''
    return t.length > n ? t.slice(0, n) + '...' : t
  }

  const currentContexts = computed(() => {
    const m = ctxDrawerMsgIndex.value != null ? messages.value[ctxDrawerMsgIndex.value] : null
    return m && m.contexts ? m.contexts : []
  })
  const sortedContexts = computed(() => {
    const arr = [...currentContexts.value]
    if (ctxSortMode.value === 'sim') {
      arr.sort((a, b) => Number(b.similarity) - Number(a.similarity))
    } else if (ctxSortMode.value === 'src') {
      arr.sort((a, b) => (a.source || '').localeCompare(b.source || ''))
    }
    return arr
  })
  function openCtxDrawer(idx) {
    ctxDrawerMsgIndex.value = idx
    ctxSelectedIndex.value = 0
    ctxDrawerVisible.value = true
  }
  function selectCtx(i) {
    ctxSelectedIndex.value = i
  }
  function prevCtx() {
    if (ctxSelectedIndex.value > 0) ctxSelectedIndex.value--
  }
  function nextCtx() {
    if (ctxSelectedIndex.value < sortedContexts.value.length - 1) ctxSelectedIndex.value++
  }
  function simFmt(s) {
    return Number(s).toFixed(2)
  }

/* 提取富文本块（table/pre/blockquote） */
function richBlocks(html) {
  const div = document.createElement('div')
  div.innerHTML = html
  const blocks = []
  div.querySelectorAll('table, pre, blockquote').forEach((el) => {
    blocks.push({ text: el.innerText || el.textContent })
  })
  return blocks
}

/* 为富文本块添加复制按钮 */
function addRichCopyButtons() {
  nextTick(() => {
    // 为每个机器人消息中的富文本元素添加复制按钮
    document.querySelectorAll('.msg-row.bot .bubble table, .msg-row.bot .bubble pre, .msg-row.bot .bubble blockquote').forEach((el) => {
      // 检查是否已经添加了复制按钮
      if (!el.querySelector('.rich-copy-btn')) {
        const copyBtn = document.createElement('div')
        copyBtn.className = 'rich-copy-btn'
        copyBtn.title = '复制'
        copyBtn.innerHTML = '<svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2" ry="2"></rect><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"></path></svg>'
        
        // 获取文本内容
        const text = el.innerText || el.textContent
        
        copyBtn.addEventListener('click', () => {
          navigator.clipboard.writeText(text).then(() => {
            ElMessage.success('已复制到剪贴板')
          }).catch(err => {
            ElMessage.error('复制失败: ' + err)
          })
        })
        
        el.appendChild(copyBtn)
      }
    })
  })
}

/* 停止流式回复 */
function stopStreaming() {
  if (abortController.value) {
    abortController.value.abort()
<<<<<<< HEAD
  }
  if (streamingTimer.value) {
    clearInterval(streamingTimer.value)
    streamingTimer.value = null
  }
  // 保留当前已经输出的内容
  if (streamingMessage.value) {
    const html = md.render(streamingMessage.value)
    messages.value.push({ text: streamingMessage.value, html, isBot: true, contexts: [], showCtx: false })
  }
  isStreaming.value = false
  streamingMessage.value = ''
  ElMessage.info('AI 回复已停止')
=======
    isStreaming.value = false
    streamingMessage.value = ''
    ElMessage.info('AI 回复已停止')
  }
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
}

/* 发送 */
  async function sendText() {
    const text = inputText.value.trim()
    if (!text || isStreaming.value) return
    messages.value.push({ text, html: '', isBot: false })
    inputText.value = ''
    await scrollBottom()

    isStreaming.value = true
    streamingMessage.value = ''
    abortController.value = new AbortController()

    try {
<<<<<<< HEAD
      // 构建请求参数，包含知识库ID和查询转换选项
      const requestData = {
        question: text,
        format: 'deepseek_style',
        enableQueryTransformation: enableQueryTransformation.value
=======
      // 构建请求参数，包含知识库ID和查询扩展选项
      const requestData = {
        question: text,
        format: 'deepseek_style',
        enableQueryExpansion: enableQueryExpansion.value
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
      }
      
      // 如果选择了知识库，添加到请求参数
      if (selectedKnowledgeBase.value) {
        requestData.knowledgeBaseId = selectedKnowledgeBase.value
      }
<<<<<<< HEAD
      const chatPromise = api.post('/chat', requestData, {
        signal: abortController.value.signal
      })
      const chatRes = await chatPromise
      const data = chatRes?.data?.data ?? chatRes?.data
      const mdSource = data?.answer?.content || ''
      const contexts = data?.contexts || []
      lastContexts.value = contexts
      let i = 0
      streamingTimer.value = setInterval(() => {
        streamingMessage.value = mdSource.slice(0, ++i)
        scrollBottom()
        if (i >= mdSource.length) {
          clearInterval(streamingTimer.value)
          streamingTimer.value = null
          const html = md.render(mdSource)
          messages.value.push({ text: mdSource, html, isBot: true, contexts: contexts, showCtx: false })
=======
      let ctxPromise = null
      if (selectedKnowledgeBase.value) {
        ctxPromise = api.get(`/knowledge-base/${selectedKnowledgeBase.value}/search/rag`, {
          params: {
            query: text,
            limit: 6,
            threshold: 0.5,
            topK: false,
            useQueryTransform: true
          }
        }).then(res => res.data?.contexts || []).catch(() => [])
      }
      const chatPromise = api.post('/chat', requestData, {
        signal: abortController.value.signal
      })
      const [chatRes, contexts] = await Promise.all([
        chatPromise,
        ctxPromise || Promise.resolve([])
      ])
      lastContexts.value = contexts
      const data = chatRes.data
      const mdSource = data.answer.content
      let i = 0
      const timer = setInterval(() => {
        streamingMessage.value = mdSource.slice(0, ++i)
        scrollBottom()
        if (i >= mdSource.length) {
          clearInterval(timer)
          const html = md.render(mdSource)
          messages.value.push({ text: mdSource, html, isBot: true, contexts: lastContexts.value, showCtx: false })
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
          streamingMessage.value = ''
          isStreaming.value = false
          scrollBottom()
          // 添加富文本复制按钮
          addRichCopyButtons()
        }
      }, 25)
    } catch (e) {
      if (axios.isCancel(e)) {
        messages.value.push({ text: '回复已被取消', html: '回复已被取消', isBot: true })
      } else {
        messages.value.push({ text: '请求失败', html: '请求失败', isBot: true })
      }
      isStreaming.value = false
    }
  }

async function scrollBottom() {
  await nextTick()
  chatBox.value.scrollTop = chatBox.value.scrollHeight
}

// 页面加载时获取知识库列表
onMounted(() => {
  fetchKnowledgeBases()
  // 添加富文本复制按钮
  addRichCopyButtons()
})
</script>

<style scoped>

.chat-wrapper {
  height: 70vh;
  display: flex;
  flex-direction: column;
  background: rgba(255, 255, 255, 0.98);
  border-radius: 20px;
  overflow: hidden;
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.22);
  backdrop-filter: blur(10px);
}
.chat-body {
  flex: 1;
  padding: 12px 16px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.msg-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-bottom: 12px;
}
.msg-row.user {
  flex-direction: row-reverse;
}
.avatar {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  flex-shrink: 0;
}
.bubble-wrapper {
  position: relative;
  max-width: 60%;
}
.bubble {
  padding: 10px 14px;
  border-radius: 16px;
  word-break: break-word;
  line-height: 1.45;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.08);
}
.msg-row.bot .bubble {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-top-left-radius: 4px;
}

.msg-row.user .bubble {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff;
  border-top-right-radius: 4px;
}

/* 富文本复制按钮样式 */
.bubble table, .bubble pre, .bubble blockquote {
  position: relative;
}

.rich-copy-btn {
  position: absolute;
  top: 8px;
  right: 8px;
  width: 24px;
  height: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: rgba(255, 255, 255, 0.9);
  border-radius: 4px;
  cursor: pointer;
  opacity: 0;
  transition: opacity 0.2s ease;
  z-index: 10;
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.1);
}

.rich-copy-btn:hover {
  background-color: rgba(255, 255, 255, 1);
}

.bubble table:hover .rich-copy-btn,
.bubble pre:hover .rich-copy-btn,
.bubble blockquote:hover .rich-copy-btn {
  opacity: 1;
}

.chat-footer {
  display: flex;
  gap: 8px;
  padding: 10px 16px;
  background: rgba(255, 255, 255, 0.98);
  border-top: 1px solid #e2e8f0;
  align-items: center;
}
.kb-selector-toggle {
  display: flex;
  align-items: center;
  padding: 8px 12px;
  background-color: #f7fafc;
  border-radius: 20px;
  cursor: pointer;
  transition: all 0.3s ease;
  margin-right: 10px;
  border: 1px solid #e2e8f0;
}

.kb-selector-toggle:hover {
  background-color: #edf2f7;
  transform: scale(1.02);
}

.kb-icon {
  font-size: 18px;
  color: #667eea;
  margin-right: 8px;
}

.kb-label {
  font-size: 14px;
  color: #333;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 120px;
}

<<<<<<< HEAD


.transform-query-toggle {
=======
.expand-query-toggle {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background-color: #f7fafc;
  cursor: pointer;
  transition: all 0.3s ease;
  margin-right: 10px;
  border: 1px solid #e2e8f0;
}

<<<<<<< HEAD
.transform-query-toggle:hover {
=======
.expand-query-toggle:hover {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  background-color: #edf2f7;
  transform: scale(1.05);
}

<<<<<<< HEAD
.transform-icon {
=======
.expand-icon {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  font-size: 20px;
  color: #8a8a8a;
  transition: all 0.3s ease;
}

<<<<<<< HEAD
.transform-icon.enabled {
  color: #667eea;
  transform: rotate(180deg);
}

.transform-query-toggle:hover .transform-icon {
  color: #5a5a5a;
}

.transform-query-toggle:hover .transform-icon.enabled {
=======
.expand-icon.enabled {
  color: #667eea;
  transform: rotate(90deg);
}

.expand-query-toggle:hover .expand-icon {
  color: #5a5a5a;
}

.expand-query-toggle:hover .expand-icon.enabled {
>>>>>>> 142db46f85b9d605d94fbb14a3b4696f43b816b2
  color: #1a73e8;
}

/* 知识库选择弹窗样式 */
.kb-selector-dialog .el-dialog__body {
  padding: 20px;
}

.kb-list {
  max-height: 300px;
  overflow-y: auto;
}

.kb-item {
  display: flex;
  align-items: center;
  padding: 12px 16px;
  margin-bottom: 8px;
  border-radius: 8px;
  cursor: pointer;
  transition: all 0.3s ease;
  border: 1px solid #ebeef5;
}

.kb-item:hover {
  background-color: #f0f2f5;
  border-color: #dcdfe6;
}

.kb-item.selected {
  background-color: #eef2ff;
  border-color: #667eea;
}

.kb-item-icon {
  font-size: 18px;
  color: #667eea;
  margin-right: 12px;
}

.kb-item-name {
  font-size: 14px;
  color: #333;
}
.chat-input {
  flex: 1;
  padding: 10px;
  border: 1px solid #dcdfe6;
  border-radius: 20px;
  outline: none;
  font-size: 14px;
  box-shadow: inset 0 1px 3px rgba(0, 0, 0, 0.1);
  transition: border-color 0.3s;
}

.chat-input:focus {
  border-color: #667eea;
}
.send-btn {
  padding: 8px 16px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: #fff;
  border: none;
  border-radius: 20px;
  cursor: pointer;
  transition: background 0.3s;
}
  .send-btn:hover {
    background: linear-gradient(135deg, #5a6fd8 0%, #6a408e 100%);
  }
  .stop-btn {
    padding: 8px 16px;
    background: #f56c6c;
    color: #fff;
    border: none;
    border-radius: 20px;
    cursor: pointer;
    transition: background 0.3s;
  }
  .stop-btn:hover {
    background: #ff9999;
  }
  .cursor {
    animation: blink 1s steps(2) infinite;
  }
  @keyframes blink {
    50% {
      opacity: 0;
    }
  }

  .ctx-toggle {
    margin-top: 6px;
    font-size: 12px;
    color: #667eea;
    cursor: pointer;
    user-select: none;
  }
  .ctx-panel {
    margin-top: 6px;
    border: 1px dashed #dcdfe6;
    border-radius: 8px;
    padding: 8px;
    background: #fafafa;
  }
  .ctx-item {
    margin-bottom: 8px;
    padding-bottom: 8px;
    border-bottom: 1px solid #eee;
  }
  .ctx-item:last-child {
    border-bottom: none;
    margin-bottom: 0;
    padding-bottom: 0;
  }
  .ctx-meta {
    font-size: 12px;
    color: #666;
    margin-bottom: 4px;
  }
  .ctx-content {
    font-size: 13px;
    white-space: pre-wrap;
    word-break: break-word;
  }

  .ctx-view-all {
    margin-top: 4px;
    font-size: 12px;
    color: #409eff;
    cursor: pointer;
    user-select: none;
  }

  .ctx-drawer {
    padding: 0 8px;
  }
  .ctx-drawer-bar {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 8px;
  }
  .ctx-count { font-size: 12px; color: #666; }
  .ctx-sort { width: 140px; }
  .ctx-drawer-body {
    display: flex;
    gap: 12px;
    height: calc(100% - 40px);
  }
  .ctx-list {
    width: 40%;
    border-right: 1px solid #eee;
    overflow-y: auto;
  }
  .ctx-list-item {
    padding: 8px;
    cursor: pointer;
  }
  .ctx-list-item.active { background: #f5f7fa; }
  .ctx-list-title { font-size: 13px; color: #333; }
  .ctx-list-sub { font-size: 12px; color: #666; }
  .ctx-detail {
    flex: 1;
    display: flex;
    flex-direction: column;
    height: 100%;
  }
  .ctx-detail-head {
    display: flex;
    justify-content: space-between;
    align-items: baseline;
    margin-bottom: 8px;
  }
  .ctx-detail-title { font-size: 14px; font-weight: 600; }
  .ctx-detail-meta { font-size: 12px; color: #666; }
  .ctx-detail-content {
    flex: 1;
    overflow-y: auto;
    white-space: pre-wrap;
    word-break: break-word;
    padding: 8px;
    border: 1px solid #eee;
    border-radius: 6px;
    background: #fff;
  }
  .ctx-detail-actions {
    margin-top: 8px;
    display: flex;
    gap: 8px;
    justify-content: flex-end;
  }

</style>
