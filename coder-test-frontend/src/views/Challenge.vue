<template>
  <div class="challenge-container">
    <!-- 全局导航栏 -->
    <GlobalNavbar />

    <div class="main-content">
      <!-- 生成关卡区域 -->
      <div v-if="!currentLevel" class="generate-section">
        <el-card class="generate-card">
          <div class="generate-content">
            <h2>准备开始新的挑战</h2>
            <p>选择你的学习方向，系统将根据你当前的薪资水平生成适合的技术关卡</p>
            
            <!-- 学习方向选择 -->
            <div class="direction-selector">
              <h3>选择学习方向</h3>
              <el-select 
                v-model="selectedDirection" 
                placeholder="请选择学习方向"
                size="large"
                style="width: 300px; margin-bottom: 20px;"
              >
                <el-option 
                  v-for="direction in directionOptions" 
                  :key="direction.value" 
                  :label="direction.label" 
                  :value="direction.value"
                >
                  <span style="float: left">{{ direction.label }}</span>
                  <span style="float: right; color: var(--text-muted); font-size: 13px">
                    {{ direction.desc }}
                  </span>
                </el-option>
              </el-select>
            </div>
            
            <el-button
              type="primary"
              size="large"
              :disabled="generating || !selectedDirection"
              @click="generateLevel"
            >
              <el-icon><MagicStick /></el-icon>
              生成关卡
            </el-button>

            <el-button
              v-if="generating"
              size="large"
              @click="cancelGenerate"
              style="margin-left: 12px;"
            >
              取消
            </el-button>

            <el-button
              type="success"
              size="large"
              :disabled="streaming || !selectedDirection"
              @click="startStream"
              style="margin-left: 12px;"
            >
              <el-icon><VideoPlay /></el-icon>
              AI 实时讲解（流式）
            </el-button>
            <el-button
              v-if="streaming"
              type="danger"
              size="large"
              @click="stopStream('stopped')"
              style="margin-left: 12px;"
            >
              停止
            </el-button>

            <div v-if="streaming || streamText" class="stream-panel">
              <div class="stream-title">
                <span class="stream-title-text">
                  AI 实时讲解
                  <span v-if="streaming" class="stream-state streaming">
                    输出中… {{ streamCharCount }} 字 · {{ streamElapsed }}s
                  </span>
                  <span v-else-if="streamStatus === 'done'" class="stream-state done">
                    已完成 · {{ streamCharCount }} 字 · {{ streamElapsed }}s
                  </span>
                  <span v-else-if="streamStatus === 'error'" class="stream-state error">
                    已中断，可能未输出完整
                  </span>
                  <span v-else-if="streamStatus === 'stopped'" class="stream-state">
                    已手动停止 · {{ streamCharCount }} 字
                  </span>
                </span>
                <el-button
                  v-if="!streaming && streamText"
                  size="small"
                  :disabled="!selectedDirection"
                  @click="startStream"
                >
                  重新讲解
                </el-button>
              </div>
              <!-- 标题栏固定，只有正文滚动；ref 绑在正文容器上，自动滚底才准确 -->
              <div ref="streamPanel" class="stream-body">
                <!-- markdown-it html:false 已转义原生 HTML，可安全 v-html -->
                <div class="stream-text" v-html="streamHtml"></div>
              </div>
            </div>

            <!-- 加载提示：spinner + 文案 + 已等待时长（AI 生成可能几十秒，需要知道还在跑） -->
            <!-- 文案会区分"按讲解生成"与"随机生成"，讲解没被带上时一眼可见 -->
            <div v-if="generating" class="loading-row" role="status" aria-live="polite">
              <span class="spinner" aria-hidden="true"></span>
              <span class="loading-text">{{ generateHint }} 已等待 {{ generateElapsed }}s</span>
            </div>
          </div>
        </el-card>

        <!-- 精选关卡选择区域 -->
        <el-card class="featured-levels-card">
          <template #header>
            <div class="card-header">
              <h3>或选择精选关卡</h3>
              <el-icon class="star-icon"><Star /></el-icon>
            </div>
          </template>
          
          <div v-loading="featuredLoading" class="featured-content">
            <div v-if="featuredLevels.length === 0 && !featuredLoading" class="no-featured">
              <el-empty description="暂无精选关卡" />
            </div>
            
            <div v-else class="featured-grid">
              <div
                v-for="level in featuredLevels"
                :key="level.id"
                class="featured-item"
                @click="selectFeaturedLevel(level)"
              >
                <div class="featured-header">
                  <h4 class="featured-title">{{ level.levelName }}</h4>
                  <div class="featured-tags">
                    <el-tag 
                      v-if="level.direction" 
                      type="primary" 
                      size="small"
                    >
                      {{ level.direction }}
                    </el-tag>
                    <el-tag 
                      v-if="level.priority >= 9999" 
                      type="danger" 
                      size="small"
                    >
                      置顶
                    </el-tag>
                    <el-tag 
                      v-else-if="level.priority >= 999" 
                      type="warning" 
                      size="small"
                    >
                      精选
                    </el-tag>
                    <el-tag 
                      :type="getDifficultyType(level.difficulty)" 
                      size="small"
                    >
                      {{ level.difficulty }}
                    </el-tag>
                  </div>
                </div>
                
                <div class="featured-desc">
                  {{ truncateText(level.levelDesc, 80) }}
                </div>
                
                <div class="featured-meta">
                  <span class="target-salary">
                    ¥{{ level.targetSalary?.toLocaleString() || 0 }}/月
                  </span>
                  <span class="create-time">
                    {{ formatTime(level.createTime) }}
                  </span>
                </div>
              </div>
            </div>

            <!-- 分页 -->
            <div v-if="featuredTotal > 0" class="featured-pagination">
              <el-pagination
                v-model:current-page="featuredCurrent"
                v-model:page-size="featuredPageSize"
                :total="featuredTotal"
                :page-sizes="[6, 12, 18]"
                layout="prev, pager, next, sizes"
                @current-change="loadFeaturedLevels"
                @size-change="loadFeaturedLevels"
              />
            </div>
          </div>
        </el-card>
      </div>

      <!-- 关卡内容区域 -->
      <div v-if="currentLevel" class="level-section">
        <!-- 关卡信息 -->
        <el-card class="level-info-card">
          <div class="level-header">
            <h2 class="level-name">{{ currentLevel.levelName }}</h2>
            <div class="level-meta">
              <el-tag 
                v-if="currentLevel.direction" 
                type="primary" 
                size="large"
              >
                {{ currentLevel.direction }}
              </el-tag>
              <el-tag :type="getDifficultyType(currentLevel.difficulty)">
                {{ currentLevel.difficulty }}
              </el-tag>
              <span class="target-salary">
                目标薪资：¥{{ currentLevel.targetSalary?.toLocaleString() || 0 }}/月
              </span>
            </div>
          </div>
          
          <div class="level-desc">
            <h3>需求描述：</h3>
            <div class="desc-content">{{ currentLevel.levelDesc }}</div>
          </div>
        </el-card>

        <!-- 答题区域 -->
        <div class="answer-section">
          <div class="options-area">
            <h3>
              可选项（拖拽到右侧答题区）
              <!-- 列表始终展示全部选项（已选项保留并打勾），所以这里说"共"而不是"剩余" -->
              <span class="area-count">共 {{ availableOptions.length }} 项</span>
            </h3>
            <p class="area-hint">提示：正确选项约占全部选项的三成，选出所有你认为可行的方案即可。</p>
            <div class="options-grid">
              <div
                v-for="option in availableOptions"
                :key="option.optionName"
                class="option-item"
                :class="{ 'selected': selectedOptions.includes(option.optionName) }"
                draggable="true"
                role="button"
                tabindex="0"
                :aria-pressed="selectedOptions.includes(option.optionName)"
                @dragstart="handleDragStart($event, option)"
                @click="toggleOption(option)"
                @keydown.enter.prevent="toggleOption(option)"
                @keydown.space.prevent="toggleOption(option)"
              >
                <!-- 已选不只靠颜色表达：加对勾角标，色弱用户也能分辨 -->
                <el-icon v-if="selectedOptions.includes(option.optionName)" class="option-check">
                  <Check />
                </el-icon>
                <span class="option-name">{{ option.optionName }}</span>
              </div>
            </div>
          </div>

          <div class="answer-area">
            <h3>
              你的答案
              <span class="area-count" :class="{ 'has-value': selectedOptions.length > 0 }">
                已选 {{ selectedOptions.length }} 项
              </span>
            </h3>
            <div
              class="answer-box"
              @drop="handleDrop"
              @dragover="handleDragOver"
              @dragenter="handleDragEnter"
              @dragleave="handleDragLeave"
            >
              <div v-if="selectedOptions.length === 0" class="answer-placeholder">
                将选项拖拽到这里，或者点击左侧选项添加到答案中
              </div>
              
              <!-- 整条可点即移除：命中区远大于原先 24px 的圆形按钮 -->
              <div
                v-for="(optionName, index) in selectedOptions"
                :key="index"
                class="selected-option"
                role="button"
                tabindex="0"
                :title="`点击移除：${optionName}`"
                :aria-label="`移除 ${optionName}`"
                @click="removeOption(optionName)"
                @keydown.enter.prevent="removeOption(optionName)"
                @keydown.space.prevent="removeOption(optionName)"
              >
                <span class="selected-name">{{ optionName }}</span>
                <el-icon class="remove-icon"><Close /></el-icon>
              </div>
            </div>

            <div class="submit-area">
              <div class="button-row">
                <el-button
                  type="primary"
                  size="large"
                  :disabled="submitting || selectedOptions.length === 0"
                  @click="submitAnswer"
                >
                  <el-icon><Check /></el-icon>
                  提交答案
                </el-button>
                
                <el-button
                  size="large"
                  :disabled="submitting"
                  @click="resetLevel"
                >
                  <el-icon><Refresh /></el-icon>
                  重新选择
                </el-button>

                <el-button
                  v-if="submitting"
                  size="large"
                  @click="cancelSubmit"
                >
                  取消等待
                </el-button>
              </div>
              
              <!-- 提交答案加载提示 -->
              <div v-if="submitting" class="loading-row submit-loading" role="status" aria-live="polite">
                <span class="spinner" aria-hidden="true"></span>
                <span class="loading-text">正在提交答案… 已等待 {{ submitElapsed }}s</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, shallowRef, computed, onMounted, watch, onUnmounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { generateLevel as generateLevelAPI, getFeaturedLevels } from '../api/level'
import { submitAnswer as submitAnswerAPI } from '../api/userLevel'
import { ElMessage } from 'element-plus'
import { isCanceledError } from '../utils/request'
import { getCsrfToken } from '../utils/csrf'
import {
  MagicStick,
  Check,
  Refresh,
  Close,
  Star,
  VideoPlay
} from '@element-plus/icons-vue'
import GlobalNavbar from '../components/GlobalNavbar.vue'

const router = useRouter()
const userStore = useUserStore()

const user = computed(() => userStore.user)
const generating = ref(false)
const submitting = ref(false)
const currentLevel = ref(null)
const selectedOptions = ref([])
const draggedOption = ref(null)

// 长耗时请求的取消控制器（生成关卡 / 提交答案）
let generateController = null
let submitController = null
// 组件卸载后触发的 abort 不再弹提示
let isUnmounted = false

// 精选关卡相关数据
const featuredLevels = ref([])
const featuredLoading = ref(false)
const featuredCurrent = ref(1)
const featuredPageSize = ref(6)
const featuredTotal = ref(0)

// 学习方向相关数据
const selectedDirection = ref('')
const directionOptions = [
  { value: '全栈开发', label: '全栈开发', desc: '前后端通吃' },
  { value: '前端开发', label: '前端开发', desc: 'Web界面开发' },
  { value: 'Java后端开发', label: 'Java后端开发', desc: '企业级后端' },
  { value: 'Python后端开发', label: 'Python后端开发', desc: '快速开发' },
  { value: '软件测试', label: '软件测试', desc: '质量保障' },
  { value: 'AI算法', label: 'AI算法', desc: '人工智能' },
  { value: '网络运维', label: '网络运维', desc: '系统运维' },
  { value: '数据分析', label: '数据分析', desc: '数据洞察' },
  { value: '移动端开发', label: '移动端开发', desc: 'App开发' },
  { value: 'DevOps运维', label: 'DevOps运维', desc: '自动化运维' },
  { value: '网络安全', label: '网络安全', desc: '安全防护' },
  { value: '游戏开发', label: '游戏开发', desc: '游戏制作' }
]

// 加载耗时读数（秒）：AI 生成/评分可能几十秒，给用户"还在跑"的确定感
const generateElapsed = ref(0)
const submitElapsed = ref(0)
let generateTimer = null
let submitTimer = null

// ===== AI 实时讲解（流式 SSE）=====
// 后端在流末尾补终止标记：[[STREAM_END]] 完整输出，[[STREAM_INCOMPLETE]] 达到长度上限被截断，
// [[STREAM_ERROR]] 生成失败；有了终止标记，前端才能区分"完整输出"和"连接被中途掐断"。
const STREAM_END_MARK = '[[STREAM_END]]'
const STREAM_INCOMPLETE_MARK = '[[STREAM_INCOMPLETE]]'
const STREAM_ERROR_MARK = '[[STREAM_ERROR]]'
// 空闲超时：超过该时长没有新分片，判定为中断（默认 20s）
const STREAM_IDLE_TIMEOUT = 20000

const streamText = ref('')
const streaming = ref(false)
// idle | streaming | done | error | stopped
const streamStatus = ref('idle')
const streamCharCount = ref(0)
const streamElapsed = ref(0)
let streamAbortController = null
let streamStartTime = 0
let streamLastDataTime = 0
let streamTickTimer = null
const streamPanel = ref(null)

/**
 * 生成关卡时是否会带上讲解。
 * 只有讲解"完整输出"时才带：被中断或手动停止的讲解是半截内容，
 * 拿它约束生成的关卡，反而会让题目跟着残缺的预告跑偏。
 */
const willFollowExplanation = computed(() => streamStatus.value === 'done' && !!streamText.value)

// 加载文案区分两种情况：讲解有没有真的被带上，看一眼就知道
const generateHint = computed(() =>
  willFollowExplanation.value ? '正在按讲解生成关卡…' : '正在生成关卡…'
)

// markdown-it 体积较大（约 100KB），改为首次点击"AI 实时讲解"时动态加载
// 必须用 ref：md 是异步就绪的，普通变量不会触发 computed 重算
const md = shallowRef(null)
const streamHtml = computed(() => {
  // 注意：必须先读 streamText 再判断 md。
  // 若写成 md ? md.render(streamText) : ''，md 为空时会短路，streamText 根本没被读取，
  // computed 不会注册任何依赖 → 之后文本变化也不重算，表现为"有字数但正文空白"。
  const text = streamText.value || ''
  return md.value ? md.value.render(text) : ''
})

// 流式分片节流：SSE 可能高频推送，50ms 合并渲染一次，避免逐片全量重排
const STREAM_FLUSH_INTERVAL = 50
let streamBuffer = ''
let streamFlushTimer = null

const flushStream = () => {
  streamFlushTimer = null
  if (!streamBuffer) return
  streamText.value += streamBuffer
  streamBuffer = ''
  streamCharCount.value = streamText.value.length
  nextTick(() => {
    if (streamPanel.value) streamPanel.value.scrollTop = streamPanel.value.scrollHeight
  })
}

const appendStream = (chunk) => {
  streamBuffer += chunk
  if (!streamFlushTimer) {
    streamFlushTimer = setTimeout(flushStream, STREAM_FLUSH_INTERVAL)
  }
}

// 每秒刷新耗时，并做空闲检测
const stopStreamTick = () => {
  if (streamTickTimer) {
    clearInterval(streamTickTimer)
    streamTickTimer = null
  }
}

const startStreamTick = () => {
  stopStreamTick()
  streamTickTimer = setInterval(() => {
    const now = Date.now()
    streamElapsed.value = Math.floor((now - streamStartTime) / 1000)
    if (now - streamLastDataTime > STREAM_IDLE_TIMEOUT) {
      ElMessage.warning(`AI 讲解已 ${STREAM_IDLE_TIMEOUT / 1000} 秒无新内容，已中断，可点"重新讲解"重试`)
      stopStream('error')
    }
  }, 1000)
}

// status: 'done' 完整结束 | 'error' 中断/失败 | 'stopped' 用户手动停止 | 不传则不改状态
const stopStream = (status) => {
  // 关闭前冲刷残留分片，避免丢掉最后一段内容
  if (streamFlushTimer) {
    clearTimeout(streamFlushTimer)
    streamFlushTimer = null
  }
  flushStream()
  const controller = streamAbortController
  streamAbortController = null
  controller?.abort()
  stopStreamTick()
  streaming.value = false
  if (status) streamStatus.value = status
}

// 请求失败但尚未开始输出时，统一提示（区分无内容与已输出部分）
const warnStreamInterrupted = () => {
  if (!streamText.value && !streamBuffer) {
    ElMessage.warning('AI 讲解中断，请稍后重试')
  } else {
    ElMessage.warning('连接中断，讲解可能未输出完整，可点"重新讲解"重试')
  }
}

const startStream = async () => {
  if (!user.value) {
    ElMessage.error('用户未登录，请先登录')
    router.push('/login')
    return
  }
  if (!selectedDirection.value) {
    ElMessage.warning('请先选择学习方向')
    return
  }
  stopStream()
  streamText.value = ''
  streamBuffer = ''
  streamCharCount.value = 0
  streamElapsed.value = 0
  streaming.value = true
  streamStatus.value = 'streaming'

  if (!md.value) {
    try {
      const [{ default: MarkdownIt }, { cjkEmphasisPlugin }] = await Promise.all([
        import('markdown-it'),
        import('../utils/cjkEmphasis')
      ])
      md.value = new MarkdownIt({ html: false, linkify: true, breaks: true })
      // 中文两侧的 ** 紧贴标点时会被 CommonMark 的 flanking 规则判为非法，
      // 不修就会满屏星号（见 cjkEmphasis.js 顶部说明）
      md.value.use(cjkEmphasisPlugin)
    } catch (error) {
      console.error('加载 markdown-it 失败:', error)
      streaming.value = false
      streamStatus.value = 'error'
      ElMessage.error('讲解渲染组件加载失败，请刷新页面重试')
      return
    }
    // 加载期间用户可能已点"停止"或组件已卸载
    if (!streaming.value) return
  }

  streamStartTime = Date.now()
  streamLastDataTime = Date.now()
  startStreamTick()

  // 用 fetch 而非 EventSource：EventSource 读不到非 SSE 错误响应的正文，
  // 未登录/限流/非法方向等流开始前的业务错误只能显示成笼统的"中断"
  const direction = selectedDirection.value
  const controller = new AbortController()
  streamAbortController = controller

  try {
    const response = await fetch('/api/level/generate/stream', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'text/event-stream, application/json',
        'X-CSRF-Token': getCsrfToken()
      },
      credentials: 'same-origin',
      body: JSON.stringify({ direction }),
      signal: controller.signal
    })
    if (!streaming.value) return

    const contentType = response.headers.get('content-type') || ''
    if (!response.ok || !contentType.includes('text/event-stream')) {
      // 流开始前抛出的业务错误走全局异常处理器，返回 { code, message }
      let code = null
      let message = 'AI 讲解生成失败，请稍后重试'
      try {
        const data = await response.json()
        code = data?.code
        if (data?.message) message = data.message
      } catch {
        // 非 JSON 响应（如网关错误）沿用默认文案
      }
      if (code === 40100 || response.status === 401) {
        ElMessage.warning('登录已过期，请重新登录')
        userStore.user = null
        userStore.isLoggedIn = false
        router.push('/login')
      } else if (code === 40300) {
        ElMessage.error(message)
        // Token 失效（如会话被刷新）时重新拉取，便于用户直接重试
        userStore.refreshCsrfToken?.()
      } else {
        ElMessage.error(message)
      }
      stopStream('error')
      return
    }
    if (!response.body) {
      throw new Error('响应体为空')
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder('utf-8')
    let buffer = ''
    let ended = false

    while (!ended) {
      const { value, done } = await reader.read()
      if (!streaming.value) return
      if (done) break
      buffer += decoder.decode(value, { stream: true })

      // SSE 事件以空行分隔；data 行可能有多行（如正文含换行）
      let sep
      while ((sep = buffer.match(/\r?\n\r?\n/))) {
        const rawEvent = buffer.slice(0, sep.index)
        buffer = buffer.slice(sep.index + sep[0].length)
        const dataLines = rawEvent
          .split(/\r?\n/)
          .filter((line) => line.startsWith('data:'))
          .map((line) => line.slice(5).replace(/^ /, ''))
        if (dataLines.length === 0) continue
        const chunk = dataLines.join('\n')
        streamLastDataTime = Date.now()
        if (chunk === STREAM_END_MARK) {
          stopStream('done')
          ended = true
          break
        }
        if (chunk === STREAM_INCOMPLETE_MARK) {
          ElMessage.warning('AI 讲解达到长度上限，输出可能不完整，可点"重新讲解"重试')
          stopStream('error')
          ended = true
          break
        }
        if (chunk === STREAM_ERROR_MARK) {
          ElMessage.error('AI 讲解生成失败，请稍后重试')
          stopStream('error')
          ended = true
          break
        }
        appendStream(chunk)
      }
    }

    // 流自然结束却未收到结束标记：视为连接被中途掐断
    if (!ended && streaming.value) {
      warnStreamInterrupted()
      stopStream('error')
    }
  } catch (error) {
    // 用户手动停止 / 组件卸载触发的 abort，不提示
    if (error?.name === 'AbortError' || !streaming.value) return
    console.error('AI 讲解流式请求失败:', error)
    warnStreamInterrupted()
    stopStream('error')
  }
}

onUnmounted(stopStream)

// 全部选项。已选项不从列表移除，而是留在原位并打勾（见模板里的 option-check），
// 这样用户能随时取消选择，不必去右侧答案区找
const availableOptions = computed(() => {
  if (!currentLevel.value?.options) return []
  
  try {
    const options = typeof currentLevel.value.options === 'string' 
      ? JSON.parse(currentLevel.value.options) 
      : currentLevel.value.options
    return options || []
  } catch (error) {
    console.error('解析选项失败:', error)
    return []
  }
})


const getDifficultyType = (difficulty) => {
  switch (difficulty) {
    case '简单': return 'success'
    case '中等': return 'warning'
    case '困难': return 'danger'
    default: return 'info'
  }
}

// 生成关卡
const generateLevel = async () => {

  if (!user.value) {
    ElMessage.error('用户未登录，请先登录')
    router.push('/login')
    return
  }
  if (!selectedDirection.value) {
    ElMessage.warning('请先选择学习方向')
    return
  }

  generating.value = true
  generateController = new AbortController()

  try {
    // 薪资由服务端按当前登录用户读取，前端不再传递
    const requestData = {
      direction: selectedDirection.value
    }
    // 只有讲解"完整输出"时才带上：被中断或手动停止的讲解是半截内容，
    // 拿它去约束生成的关卡，反而会让题目跟着残缺的预告跑偏
    if (willFollowExplanation.value) {
      requestData.explanation = streamText.value
    }
    const levelData = await generateLevelAPI(requestData, { signal: generateController.signal })
    currentLevel.value = levelData
    selectedOptions.value = []

    ElMessage.success('关卡生成成功！')
  } catch (error) {
    if (isCanceledError(error)) {
      // 仅在用户主动取消时提示；组件卸载触发的 abort 不提示
      if (!isUnmounted) ElMessage.info('已取消生成')
    } else {
      // 其余错误提示已由 request.js 拦截器统一弹出
      console.error('生成关卡失败:', error)
    }
  } finally {
    generating.value = false
    generateController = null
  }
}

// 取消生成关卡（AI 生成耗时长，允许中途放弃）
const cancelGenerate = () => {
  generateController?.abort()
}

// 拖拽开始
const handleDragStart = (event, option) => {
  draggedOption.value = option
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', option.optionName)
}

// 拖拽悬停
const handleDragOver = (event) => {
  event.preventDefault()
  event.dataTransfer.dropEffect = 'move'
}

const handleDragEnter = (event) => {
  event.preventDefault()
  event.target.closest('.answer-box')?.classList.add('drag-over')
}

const handleDragLeave = (event) => {
  event.preventDefault()
  if (!event.target.closest('.answer-box')?.contains(event.relatedTarget)) {
    event.target.closest('.answer-box')?.classList.remove('drag-over')
  }
}

// 拖拽放下
const handleDrop = (event) => {
  event.preventDefault()
  event.target.closest('.answer-box')?.classList.remove('drag-over')
  
  if (draggedOption.value) {
    toggleOption(draggedOption.value)
    draggedOption.value = null
  }
}

// 切换选项（添加或移除）
const toggleOption = (option) => {
  const optionName = option.optionName
  const index = selectedOptions.value.indexOf(optionName)
  
  if (index > -1) {
    selectedOptions.value.splice(index, 1)
  } else {
    selectedOptions.value.push(optionName)
  }
}

// 移除选项
const removeOption = (optionName) => {
  const index = selectedOptions.value.indexOf(optionName)
  if (index > -1) {
    selectedOptions.value.splice(index, 1)
  }
}

// 提交答案
const submitAnswer = async () => {
  if (selectedOptions.value.length === 0) {
    ElMessage.warning('请至少选择一个选项')
    return
  }

  submitting.value = true
  submitController = new AbortController()

  try {
    const submitData = {
      levelId: currentLevel.value.id,
      userOptions: selectedOptions.value
    }
    
    const result = await submitAnswerAPI(submitData, { signal: submitController.signal })
    
    // 薪资以后端为准：后端已原子更新，刷新当前用户同步到界面
    await userStore.getCurrentUser()
    
    // 把提交返回的完整结果带到结果页，避免结果页再请求一次详情
    router.push({ path: `/result/${result.id}`, state: { result } })
  } catch (error) {
    if (isCanceledError(error)) {
      // 取消只是断开等待，后端可能已经完成评分并落库，需要明确告知
      if (!isUnmounted) {
        ElMessage.warning('已取消等待，本次作答可能已被记录，可在"闯关历史"中查看')
      }
    } else {
      // 其余错误提示已由 request.js 拦截器统一弹出
      console.error('提交答案失败:', error)
    }
    submitting.value = false
  } finally {
    submitController = null
  }
}

// 取消等待评分（注意：后端可能已完成评分并落库）
const cancelSubmit = () => {
  submitController?.abort()
}

// 重置关卡
const resetLevel = () => {
  currentLevel.value = null
  selectedOptions.value = []
}

// 加载精选关卡列表
const loadFeaturedLevels = async () => {
  featuredLoading.value = true
  try {
    const response = await getFeaturedLevels(featuredCurrent.value, featuredPageSize.value)
    featuredLevels.value = response.records || []
    featuredTotal.value = response.total || 0
  } catch (error) {
    console.error('获取精选关卡失败:', error)
  } finally {
    featuredLoading.value = false
  }
}

// 选择精选关卡
const selectFeaturedLevel = (level) => {
  currentLevel.value = level
  selectedOptions.value = []
  ElMessage.success(`已选择关卡：${level.levelName}`)
}

// 文本截断
const truncateText = (text, maxLength) => {
  if (!text) return ''
  if (text.length <= maxLength) return text
  return text.substring(0, maxLength) + '...'
}

// 格式化时间
const formatTime = (time) => {
  if (!time) return ''
  return new Date(time).toLocaleDateString('zh-CN')
}

// 切换学习方向后旧方向的讲解不再适用：清空讲解，避免拿旧讲解约束新方向生成的关卡
watch(selectedDirection, (newVal, oldVal) => {
  if (!newVal || newVal === oldVal) return
  if (!streaming.value && !streamText.value) return
  stopStream('idle')
  streamText.value = ''
  streamBuffer = ''
  streamCharCount.value = 0
  streamElapsed.value = 0
  streamStatus.value = 'idle'
  if (oldVal) ElMessage.info('学习方向已切换，请重新生成讲解')
})

// 监听生成状态变化：维护"已等待 N 秒"读数
watch(generating, (newVal) => {
  if (newVal) {
    generateElapsed.value = 0
    generateTimer = setInterval(() => {
      generateElapsed.value += 1
    }, 1000)
  } else if (generateTimer) {
    clearInterval(generateTimer)
    generateTimer = null
  }
})

// 监听提交状态变化：维护"已等待 N 秒"读数
watch(submitting, (newVal) => {
  if (newVal) {
    submitElapsed.value = 0
    submitTimer = setInterval(() => {
      submitElapsed.value += 1
    }, 1000)
  } else if (submitTimer) {
    clearInterval(submitTimer)
    submitTimer = null
  }
})

onMounted(() => {
  // 页面加载时检查用户登录状态
  if (!user.value) {
    router.push('/login')
  } else {
    // 加载精选关卡列表
    loadFeaturedLevels()
  }
})

onUnmounted(() => {
  isUnmounted = true
  // 组件销毁时清理所有定时器，并中断未完成的长耗时请求
  if (generateTimer) clearInterval(generateTimer)
  if (submitTimer) clearInterval(submitTimer)
  generateController?.abort()
  submitController?.abort()
})
</script>

<style scoped>
.stream-panel {
  margin-top: 24px;
  text-align: left;
  background: var(--bg-card);
  border: 1px solid var(--border-light);
  border-radius: 12px;
  padding: 16px;
}
.stream-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: 10px;
}
.stream-title-text {
  min-width: 0;
}
/* 只有正文滚动，标题栏与"重新讲解"按钮始终可见 */
.stream-body {
  max-height: 260px;
  overflow-y: auto;
}
.stream-state {
  margin-left: 8px;
  font-weight: 400;
  font-size: 13px;
  color: var(--text-muted);
}
.stream-state.streaming {
  color: var(--accent-gold-text);
}
.stream-state.done {
  color: var(--salary-down);
}
.stream-state.error {
  color: var(--salary-up);
}
.stream-text {
  word-break: break-word;
  color: var(--text-secondary);
  font-family: inherit;
  line-height: 1.7;
}
.stream-text :deep(p) {
  margin: 0 0 8px;
}
.stream-text :deep(ul),
.stream-text :deep(ol) {
  padding-left: 20px;
  margin: 0 0 8px;
}
.stream-text :deep(h1),
.stream-text :deep(h2),
.stream-text :deep(h3) {
  font-size: 16px;
  margin: 0 0 8px;
}
.stream-text :deep(code) {
  background: var(--bg-secondary);
  padding: 1px 4px;
  border-radius: 4px;
}
.challenge-container {
  min-height: 100vh;
  background: linear-gradient(135deg, var(--bg-primary) 0%, var(--bg-secondary) 100%);
  background-image: 
    radial-gradient(circle at 20% 80%, rgba(210, 180, 140, 0.1) 0%, transparent 50%),
    radial-gradient(circle at 80% 20%, rgba(139, 115, 85, 0.1) 0%, transparent 50%);
}

.main-content {
  max-width: 1400px;
  margin: 0 auto;
  padding: 40px 30px;
}

.generate-section {
  display: flex;
  flex-direction: column;
  gap: 30px;
  align-items: center;
  min-height: 400px;
}

.generate-card {
  max-width: 500px;
  width: 100%;
}

.featured-levels-card {
  width: 100%;
  max-width: 1200px;
  box-shadow: 0 8px 32px var(--shadow-heavy);
  border-radius: 20px;
  border: 1px solid var(--border-light);
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.card-header h3 {
  margin: 0;
  color: var(--primary-brown);
  font-size: 20px;
  font-weight: 600;
}

.star-icon {
  font-size: 24px;
  color: var(--accent-gold-text);
}

.featured-content {
  min-height: 200px;
}

.no-featured {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 200px;
}

.featured-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
  gap: 20px;
  margin-bottom: 20px;
}

.featured-item {
  background: var(--bg-card);
  border: 2px solid var(--border-light);
  border-radius: 12px;
  padding: 20px;
  cursor: pointer;
  transition: all 0.3s ease;
  position: relative;
  overflow: hidden;
}

.featured-item::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 4px;
  background: linear-gradient(90deg, var(--accent-gold) 0%, var(--accent-copper) 100%);
  opacity: 0;
  transition: opacity 0.3s ease;
}

.featured-item:hover {
  border-color: var(--accent-gold);
  transform: translateY(-2px);
  box-shadow: 0 8px 24px var(--shadow-medium);
}

.featured-item:hover::before {
  opacity: 1;
}

.featured-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 12px;
  gap: 10px;
}

.featured-title {
  margin: 0;
  color: var(--primary-brown);
  font-size: 16px;
  font-weight: 600;
  line-height: 1.4;
  flex: 1;
}

.featured-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
  align-items: flex-start;
}

.featured-desc {
  color: var(--text-secondary);
  font-size: 14px;
  line-height: 1.5;
  margin-bottom: 16px;
  min-height: 42px;
}

.featured-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12px;
  color: var(--text-muted);
}

.target-salary {
  color: var(--accent-gold-text);
  font-weight: 600;
}

.create-time {
  color: var(--text-muted);
}

.featured-pagination {
  display: flex;
  justify-content: center;
  margin-top: 20px;
  padding-top: 20px;
  border-top: 1px solid var(--border-light);
}

.generate-content {
  text-align: center;
  padding: 40px 20px;
}

.generate-content h2 {
  margin-bottom: 20px;
  color: var(--text-primary);
  font-size: 28px;
  font-weight: 700;
  letter-spacing: 1px;
}

.generate-content p {
  margin-bottom: 35px;
  color: var(--text-secondary);
  line-height: 1.8;
  font-size: 16px;
}

.direction-selector {
  margin-bottom: 30px;
}

.direction-selector h3 {
  margin-bottom: 15px;
  color: var(--text-primary);
  font-size: 18px;
  font-weight: 600;
}

.level-section {
  display: flex;
  flex-direction: column;
  gap: 30px;
}

.level-info-card {
  width: 100%;
}

.level-header {
  margin-bottom: 20px;
}

.level-name {
  color: var(--text-primary);
  margin-bottom: 12px;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: 1px;
}

.level-meta {
  display: flex;
  align-items: center;
  gap: 15px;
}

.target-salary {
  color: var(--text-secondary);
  font-size: 15px;
  font-weight: 600;
}

.level-desc h3 {
  color: var(--text-primary);
  margin-bottom: 15px;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.5px;
}

.desc-content {
  color: var(--text-secondary);
  line-height: 1.8;
  white-space: pre-wrap;
  background: var(--bg-secondary);
  padding: 25px;
  border-radius: 12px;
  border-left: 4px solid var(--accent-gold);
  border: 2px solid var(--border-light);
  font-size: 15px;
}

.answer-section {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 30px;
}

.options-area h3,
.answer-area h3 {
  color: var(--text-primary);
  margin-bottom: 20px;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.5px;
}

/* 选项数量提示：让用户知道自己选了多少、还剩多少，避免盲选 */
.area-count {
  margin-left: 10px;
  font-size: 13px;
  font-weight: 500;
  letter-spacing: 0;
  color: var(--text-muted);
}

.area-count.has-value {
  color: var(--secondary-brown);
}

.options-area h3 {
  margin-bottom: 8px;
}

.area-hint {
  margin: 0 0 16px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-muted);
}

.options-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 15px;
}

.option-item {
  position: relative;
  background: var(--bg-card);
  border: 2px solid var(--border-light);
  border-radius: 12px;
  padding: 18px 12px;
  text-align: center;
  cursor: pointer;
  transition: all 0.3s ease;
  user-select: none;
  color: var(--text-primary);
  font-weight: 500;
  /* 选项区文字最密集，用系统无衬线：全局衬线在 Windows 上落到 SimSun，
     拉丁字形等宽，与中文混排观感差 */
  font-family: var(--font-ui);
  /* 多行均衡，避免末行只剩一两个字；长英文 token 允许断行防溢出 */
  text-wrap: balance;
  overflow-wrap: anywhere;
}

.option-check {
  position: absolute;
  top: 8px;
  right: 8px;
  font-size: 18px;
  color: var(--text-primary);
}

.option-item:focus-visible,
.selected-option:focus-visible {
  outline: 2px solid var(--secondary-brown);
  outline-offset: 2px;
}

.option-item:hover {
  border-color: var(--primary-brown);
  transform: translateY(-3px);
  box-shadow: 0 6px 20px var(--shadow-medium);
}

.option-item.selected {
  background: linear-gradient(135deg, var(--accent-gold) 0%, var(--accent-copper) 100%);
  border-color: var(--accent-gold);
  color: var(--text-primary);
  font-weight: 600;
}

.answer-box {
  min-height: 220px;
  border: 2px dashed var(--border-medium);
  border-radius: 12px;
  padding: 25px;
  background: var(--bg-card);
  transition: all 0.3s ease;
}

.answer-box.drag-over {
  border-color: var(--accent-gold);
  background: var(--secondary-sand);
  border-style: solid;
}

.answer-placeholder {
  text-align: center;
  color: var(--text-muted);
  font-style: italic;
  padding: 70px 20px;
  font-size: 15px;
}

.selected-option {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  background: linear-gradient(135deg, var(--primary-brown) 0%, var(--secondary-brown) 100%);
  color: var(--bg-card);
  padding: 10px 14px 10px 18px;
  border-radius: 25px;
  margin: 6px;
  font-size: 14px;
  font-weight: 500;
  font-family: var(--font-ui);
  box-shadow: 0 4px 12px var(--shadow-medium);
  cursor: pointer;
  user-select: none;
  transition: all 0.2s ease;
}

.selected-option:hover {
  transform: translateY(-1px);
  box-shadow: 0 6px 16px var(--shadow-heavy);
}

.selected-option .remove-icon {
  font-size: 16px;
  opacity: 0.85;
  flex-shrink: 0;
}

.selected-option:hover .remove-icon {
  opacity: 1;
}

.submit-area {
  margin-top: 30px;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.submit-area .button-row {
  display: flex;
  gap: 15px;
  justify-content: center;
  margin-bottom: 10px;
}

/* 加载提示条：spinner + 文案 + 已等待时长 */
.loading-row {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  max-width: 420px;
  margin: 20px auto 0;
  padding: 12px 20px;
  background: var(--bg-secondary);
  border: 1px solid var(--border-light);
  border-radius: 999px;
}

.spinner {
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  border: 2px solid var(--border-medium);
  border-top-color: var(--accent-gold-text);
  border-radius: 50%;
  animation: spinner-rotate 0.8s linear infinite;
}

.loading-row .loading-text {
  color: var(--text-secondary);
  font-size: 14px;
  font-weight: 500;
}

@keyframes spinner-rotate {
  to {
    transform: rotate(360deg);
  }
}

/* 尊重系统"减少动态效果"设置 */
@media (prefers-reduced-motion: reduce) {
  .spinner {
    animation-duration: 2.4s;
  }
}

.submit-loading {
  margin-top: 15px;
}

@media (max-width: 768px) {
  .main-content {
    padding: 30px 20px;
  }
  
  .answer-section {
    grid-template-columns: 1fr;
  }
  
  .options-grid {
    grid-template-columns: 1fr;
  }
  
  .submit-area .button-row {
    flex-direction: column;
    gap: 10px;
  }
  
  .featured-grid {
    grid-template-columns: 1fr;
    gap: 15px;
  }
  
  .featured-item {
    padding: 15px;
  }
  
  .featured-title {
    font-size: 15px;
  }
  
  .featured-desc {
    font-size: 13px;
    min-height: 36px;
  }
}
</style>
