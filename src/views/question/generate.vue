<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Star, StarFilled, CopyDocument, Check } from '@element-plus/icons-vue'
import { generateQuestions, getModelList } from '@/api/question'
import { toggleFavorite } from '@/api/favorite'

// ==================== 用户身份（待接入登录后从 store 获取） ====================
const userId = 1

// ==================== 表单数据 ====================
const form = reactive({
  positionName: '',
  workYear: '3-5年',
  level: '中级',
  questionType: '简答题',
  questionNum: 3,
  // 【新增】选中的 AI 模型标识，页面加载时从后端获取
  modelId: '',
})

/** 【新增】AI 模型列表（从后端加载） */
const modelList = ref([])
/** 【新增】模型列表加载中 */
const modelLoading = ref(false)

// 下拉选项
const workYearOptions = [
  { label: '应届 / 1年以下', value: '应届/1年以下' },
  { label: '1-3年', value: '1-3年' },
  { label: '3-5年', value: '3-5年' },
  { label: '5-10年', value: '5-10年' },
  { label: '10年以上', value: '10年以上' },
]

const levelOptions = [
  { label: '初级', value: '初级' },
  { label: '中级', value: '中级' },
  { label: '高级', value: '高级' },
]

const typeOptions = [
  { label: '选择题', value: '选择题' },
  { label: '简答题', value: '简答题' },
  { label: '编程题', value: '编程题' },
  { label: '场景题', value: '场景题' },
]

// ==================== 状态 ====================
const generating = ref(false)
const questions = ref([])

/** 收藏状态映射表：{ [questionId]: boolean } */
const favoriteMap = reactive({})

// ==================== 计算属性 ====================
const hasResult = computed(() => questions.value.length > 0)

const formValid = computed(() => {
  return form.positionName.trim()
    && form.workYear
    && form.level
    && form.questionType
    && form.questionNum >= 1
    && form.modelId       // 【新增】模型必选
})

// ==================== 生命周期 ====================

/** 【新增】页面加载时获取可用模型列表 */
onMounted(async () => {
  modelLoading.value = true
  try {
    const models = await getModelList()
    modelList.value = models || []
    // 默认选中第一个模型
    if (modelList.value.length > 0) {
      form.modelId = modelList.value[0].id
    }
  } catch (err) {
    console.error('获取模型列表失败:', err)
    ElMessage.error('加载 AI 模型列表失败，请刷新页面重试')
  } finally {
    modelLoading.value = false
  }
})

// ==================== 接口调用 ====================

/** 生成面试题 */
async function handleGenerate() {
  if (!formValid.value) {
    ElMessage.warning('请完整填写表单')
    return
  }

  generating.value = true
  questions.value = []

  try {
    const data = await generateQuestions(userId, {
      positionName: form.positionName.trim(),
      workYear: form.workYear,
      level: form.level,
      questionType: form.questionType,
      questionNum: form.questionNum,
      modelId: form.modelId,   // 【新增】传递选中的模型标识
    })

    if (!data || data.length === 0) {
      ElMessage.warning('AI 未能生成试题，请调整参数后重试')
      return
    }

    questions.value = data
    ElMessage.success(`成功生成 ${data.length} 道面试题`)

    // 滚动到结果区
    setTimeout(() => {
      document.getElementById('result-section')?.scrollIntoView({ behavior: 'smooth' })
    }, 100)
  } catch (err) {
    // 打印完整原始错误信息到控制台
    console.error('===== 生成面试题失败 =====')
    console.error('错误对象:', err)
    console.error('错误消息:', err.message)
    if (err.response) {
      console.error('后端响应数据:', JSON.stringify(err.response.data, null, 2))
      console.error('HTTP 状态码:', err.response.status)
    } else if (err.code === 'ECONNABORTED') {
      console.error('错误类型: 请求超时')
    } else if (err.request) {
      console.error('错误类型: 网络错误（未收到响应）')
    }
    console.error('=========================')

    // 【修改原因 v2】5001 格式异常时给出更多操作建议
    if (err.message && (
        err.message.includes('格式异常') ||
        err.message.includes('5001') ||
        err.message.includes('数据格式')
    )) {
      // 请求拦截器已弹出 ElMessage.error，此处不再重复弹框
      console.info('提示: AI 返回格式异常，可尝试更换模型或输入更具体的岗位名称后重试')
    }
  } finally {
    generating.value = false
  }
}

/** 收藏 / 取消收藏 */
async function handleToggleFavorite(question) {
  try {
    const favorited = await toggleFavorite(userId, question.id)
    favoriteMap[question.id] = favorited
    ElMessage.success(favorited ? '已收藏' : '已取消收藏')
  } catch (err) {
    console.error('收藏操作失败:', err)
  }
}

/** 复制全部题目文本 */
async function handleCopyAll() {
  const text = questions.value
    .map((q, i) => {
      const lines = [
        `【第 ${i + 1} 题】`,
        `题目：${q.title}`,
        `内容：${stripHtml(q.content || '')}`,
      ]
      if (q.answer) {
        lines.push(`答案：${stripHtml(q.answer)}`)
      }
      if (q.tags) {
        lines.push(`标签：${q.tags}`)
      }
      return lines.join('\n')
    })
    .join('\n\n' + '━'.repeat(40) + '\n\n')

  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制全部题目到剪贴板')
  } catch {
    ElMessage.error('复制失败，请手动选择文本复制')
  }
}

// ==================== 工具函数 ====================

/** 去除 HTML 标签（替换 <br> 为换行） */
function stripHtml(html) {
  const div = document.createElement('div')
  div.innerHTML = html
  div.querySelectorAll('br').forEach((br) => br.replaceWith('\n'))
  return div.textContent || div.innerText || ''
}

/** 获取题型标签样式 */
function typeTagType(type) {
  const map = {
    '选择题': '',
    '简答题': 'success',
    '编程题': 'warning',
    '场景题': 'info',
  }
  return map[type] || ''
}

/** 题型中文 → 后端存储枚举 */
function typeLabel(type) {
  return type || ''
}

/** 难度中文 → 标签颜色 */
function difficultyTagType(level) {
  const map = {
    '初级': 'success',
    '中级': 'warning',
    '高级': 'danger',
  }
  return map[level] || ''
}
</script>

<template>
  <div class="generate-page">
    <!-- ============ 表单区域 ============ -->
    <el-card shadow="never" class="form-card">
      <template #header>
        <div class="card-header-title">
          <el-icon size="20"><EditPen /></el-icon>
          <span>生成面试题</span>
        </div>
      </template>

      <el-form label-width="90px" @submit.prevent="handleGenerate">
        <el-row :gutter="24">
          <!-- 岗位名称 -->
          <el-col :xs="24" :sm="12">
            <el-form-item label="岗位名称" required>
              <el-input
                v-model="form.positionName"
                placeholder="例如：Java后端开发工程师"
                maxlength="100"
                clearable
              />
            </el-form-item>
          </el-col>

          <!-- 工作年限 -->
          <el-col :xs="24" :sm="12">
            <el-form-item label="工作年限" required>
              <el-select v-model="form.workYear" style="width: 100%">
                <el-option
                  v-for="item in workYearOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="24">
          <!-- 难度 -->
          <el-col :xs="24" :sm="12">
            <el-form-item label="难度" required>
              <el-select v-model="form.level" style="width: 100%">
                <el-option
                  v-for="item in levelOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>

          <!-- 题型 -->
          <el-col :xs="24" :sm="12">
            <el-form-item label="题型" required>
              <el-select v-model="form.questionType" style="width: 100%">
                <el-option
                  v-for="item in typeOptions"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="24">
          <!-- 题目数量 -->
          <el-col :xs="24" :sm="12">
            <el-form-item label="题目数量" required>
              <el-input-number
                v-model="form.questionNum"
                :min="1"
                :max="20"
                :step="1"
                controls-position="right"
                style="width: 100%"
              />
              <div class="form-tip">1 ~ 20 道</div>
            </el-form-item>
          </el-col>

          <!-- 【新增】AI 模型选择 -->
          <el-col :xs="24" :sm="12">
            <el-form-item label="AI 模型" required>
              <el-select
                v-model="form.modelId"
                style="width: 100%"
                :loading="modelLoading"
                placeholder="请选择 AI 模型"
              >
                <el-option
                  v-for="model in modelList"
                  :key="model.id"
                  :label="model.name"
                  :value="model.id"
                />
              </el-select>
              <div class="form-tip">选择不同模型生成效果可能不同</div>
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="24">
          <el-col :xs="24" :sm="12" :offset="0" style="display: flex; align-items: flex-start; padding-top: 2px">
            <el-form-item>
              <el-button
                type="primary"
                size="large"
                :loading="generating"
                :disabled="!formValid"
                @click="handleGenerate"
                style="min-width: 160px"
              >
                <template #icon>
                  <el-icon><MagicStick /></el-icon>
                </template>
                {{ generating ? 'AI 生成中...' : '生成面试题' }}
              </el-button>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </el-card>

    <!-- ============ Loading 骨架屏 ============ -->
    <el-card v-if="generating" shadow="never" class="loading-card">
      <template #header>
        <div class="card-header-title">
          <el-icon class="is-loading"><Loading /></el-icon>
          <span>AI 正在生成试题，请稍候...</span>
        </div>
      </template>
      <el-skeleton :rows="4" animated />
      <el-divider />
      <el-skeleton :rows="4" animated />
      <el-divider />
      <el-skeleton :rows="4" animated />
    </el-card>

    <!-- ============ 结果区域 ============ -->
    <div v-if="hasResult" id="result-section">
      <!-- 操作栏 -->
      <el-card shadow="never" class="action-bar">
        <div class="action-bar-inner">
          <div class="action-bar-info">
            <el-tag type="primary" effect="plain" size="large">
              共 {{ questions.length }} 道试题
            </el-tag>
            <el-tag type="success" effect="plain" size="large">
              <el-icon style="vertical-align: -2px; margin-right: 4px"><Check /></el-icon>
              已自动保存到历史记录
            </el-tag>
          </div>
          <el-button type="primary" plain @click="handleCopyAll">
            <el-icon style="vertical-align: -2px; margin-right: 4px"><CopyDocument /></el-icon>
            复制全部
          </el-button>
        </div>
      </el-card>

      <!-- 试题卡片列表 -->
      <el-card
        v-for="(question, index) in questions"
        :key="question.id"
        shadow="never"
        class="question-card"
      >
        <template #header>
          <div class="question-header">
            <div class="question-header-left">
              <span class="question-number">第 {{ index + 1 }} 题</span>
              <el-tag size="small" :type="typeTagType(question.questionType)">
                {{ typeLabel(question.questionType) }}
              </el-tag>
              <el-tag
                v-if="question.tags"
                size="small"
                type="info"
                effect="plain"
              >
                {{ question.tags }}
              </el-tag>
            </div>
            <el-button
              :icon="favoriteMap[question.id] ? StarFilled : Star"
              :type="favoriteMap[question.id] ? 'warning' : 'default'"
              size="small"
              circle
              @click="handleToggleFavorite(question)"
              :title="favoriteMap[question.id] ? '取消收藏' : '收藏'"
            />
          </div>
        </template>

        <div class="question-title">{{ question.title }}</div>

        <div v-if="question.content" class="question-section">
          <div class="section-label">题目内容</div>
          <div class="section-content" v-html="question.content"></div>
        </div>

        <div v-if="question.answer" class="question-section">
          <div class="section-label answer-label">参考答案</div>
          <div class="section-content answer-content" v-html="question.answer"></div>
        </div>
      </el-card>
    </div>
  </div>
</template>

<style scoped>
.generate-page {
  max-width: 960px;
  margin: 0 auto;
}

.form-card {
  margin-bottom: 20px;
  border-radius: 8px;
}

.card-header-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  font-weight: 600;
}

.form-tip {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

.loading-card {
  margin-bottom: 20px;
  border-radius: 8px;
}

.action-bar {
  margin-bottom: 16px;
  border-radius: 8px;
}

.action-bar-inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.action-bar-info {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.question-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.question-card:last-child {
  margin-bottom: 0;
}

.question-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.question-header-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.question-number {
  font-weight: 700;
  font-size: 15px;
  color: #303133;
}

.question-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 16px;
  line-height: 1.6;
}

.question-section {
  margin-top: 12px;
  padding: 14px 16px;
  background-color: #fafafa;
  border-radius: 6px;
  border-left: 3px solid #e4e7ed;
}

.section-label {
  font-size: 12px;
  font-weight: 600;
  color: #909399;
  text-transform: uppercase;
  letter-spacing: 1px;
  margin-bottom: 8px;
}

.answer-label {
  color: #67c23a;
}

.section-content {
  font-size: 14px;
  line-height: 1.8;
  color: #606266;
  white-space: pre-wrap;
  word-break: break-word;
}

.answer-content {
  color: #303133;
}

:deep(.el-card__header) {
  padding: 14px 20px;
  border-bottom: 1px solid #f0f0f0;
}

:deep(.el-card__body) {
  padding: 20px;
}

@media (max-width: 768px) {
  .action-bar-inner {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
