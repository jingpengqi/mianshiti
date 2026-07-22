<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { getQuestionDetail } from '@/api/question'
import { toggleFavorite } from '@/api/favorite'

// ==================== Props & Emit ====================
const props = defineProps({
  /** v-model 控制弹窗显隐 */
  modelValue: Boolean,
  /** 试题 ID */
  questionId: {
    type: [Number, null],
    default: null,
  },
})

const emit = defineEmits(['update:modelValue', 'favorite-changed'])

// ==================== 用户 ID（待接入登录） ====================
const userId = 1

// ==================== 状态 ====================
const detail = ref(null)
const loading = ref(false)
const favorited = ref(false)

// ==================== 监听弹窗打开 ====================
watch(
  () => props.modelValue,
  async (val) => {
    if (val && props.questionId) {
      await fetchDetail()
    }
  }
)

// 监听 questionId 变化（同一条目重新打开时重新拉取）
watch(
  () => props.questionId,
  (newId) => {
    if (props.modelValue && newId) {
      fetchDetail()
    }
  }
)

// ==================== 数据加载 ====================
async function fetchDetail() {
  loading.value = true
  detail.value = null
  favorited.value = false

  try {
    const data = await getQuestionDetail(props.questionId, userId)
    detail.value = data
    // 初始化收藏状态（从后端获取详情时不返回收藏状态，保持 false）
  } catch (err) {
    console.error('获取试题详情失败:', err)
  } finally {
    loading.value = false
  }
}

// ==================== 操作 ====================
function handleClose() {
  emit('update:modelValue', false)
}

async function handleToggleFav() {
  try {
    const result = await toggleFavorite(userId, detail.value.id)
    favorited.value = result
    ElMessage.success(result ? '已收藏' : '已取消收藏')
    emit('favorite-changed', { questionId: detail.value.id, favorited: result })
  } catch (err) {
    console.error('收藏操作失败:', err)
  }
}

// ==================== 工具函数 ====================
function typeTagType(type) {
  const map = { '选择题': '', '简答题': 'success', '编程题': 'warning', '场景题': 'info' }
  return map[type] || ''
}

function difficultyTagType(level) {
  const map = { 'easy': 'success', 'medium': 'warning', 'hard': 'danger' }
  return map[level] || map[level] || ''
}

function formatDifficulty(val) {
  const map = { 'easy': '初级', 'medium': '中级', 'hard': '高级' }
  return map[val] || val
}

function formatType(val) {
  const map = { 'multiple-choice': '选择题', 'short-answer': '简答题', 'coding': '编程题', 'scenario': '场景题' }
  return map[val] || val
}
</script>

<template>
  <el-dialog
    :model-value="props.modelValue"
    @close="handleClose"
    width="720px"
    top="5vh"
    :close-on-click-modal="false"
    destroy-on-close
  >
    <template #header>
      <div style="display: flex; align-items: center; gap: 8px">
        <el-icon size="20"><Reading /></el-icon>
        <span>试题详情</span>
      </div>
    </template>

    <!-- Loading -->
    <div v-if="loading" style="padding: 40px 0; text-align: center">
      <el-skeleton :rows="6" animated />
    </div>

    <!-- 空状态 -->
    <el-empty v-else-if="!detail" description="暂无数据" />

    <!-- 详情内容 -->
    <div v-else class="detail-body">
      <!-- 标签行 -->
      <div class="detail-tags">
        <el-tag :type="typeTagType(formatType(detail.questionType))" effect="plain">
          {{ formatType(detail.questionType) }}
        </el-tag>
        <el-tag :type="difficultyTagType(detail.difficulty)" effect="plain">
          {{ formatDifficulty(detail.difficulty) }}
        </el-tag>
        <el-tag
          v-if="detail.tags"
          type="info"
          effect="plain"
        >
          {{ detail.tags }}
        </el-tag>
      </div>

      <!-- 标题 -->
      <div class="detail-title">{{ detail.title }}</div>
      <el-divider style="margin: 16px 0" />

      <!-- 题目内容 -->
      <div v-if="detail.content" class="detail-section">
        <div class="section-label">📝 题目内容</div>
        <div class="section-content" v-html="detail.content"></div>
      </div>

      <!-- 参考答案 -->
      <div v-if="detail.answer" class="detail-section">
        <div class="section-label answer-label">📖 参考答案</div>
        <div class="section-content answer-content" v-html="detail.answer"></div>
      </div>

      <!-- 元信息 -->
      <el-divider style="margin: 16px 0" />
      <div class="detail-meta">
        <span>岗位：{{ detail.jobTitle }}</span>
        <span>年限：{{ detail.yearsOfExp }}</span>
        <span>生成时间：{{ detail.createTime }}</span>
      </div>
    </div>

    <!-- 底部按钮 -->
    <template #footer>
      <div class="dialog-footer">
        <el-button
          v-if="detail"
          :icon="favorited ? 'StarFilled' : 'Star'"
          :type="favorited ? 'warning' : 'default'"
          @click="handleToggleFav"
        >
          {{ favorited ? '取消收藏' : '收藏' }}
        </el-button>
        <el-button type="primary" @click="handleClose">关闭</el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped>
.detail-body {
  padding: 0 4px;
}

.detail-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 16px;
}

.detail-title {
  font-size: 17px;
  font-weight: 600;
  color: #303133;
  line-height: 1.6;
}

.detail-section {
  margin-top: 16px;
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

.detail-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  font-size: 13px;
  color: #909399;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}
</style>
