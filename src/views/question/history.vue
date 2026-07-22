<script setup>
import { ref, reactive, onMounted } from 'vue'
import { getQuestionPage } from '@/api/question'
import QuestionDetailDialog from '@/components/QuestionDetailDialog.vue'

// ==================== 用户 ID ====================
const userId = 1

// ==================== 筛选条件 ====================
const filter = reactive({
  jobTitle: '',
  difficulty: '',
})

const difficultyOptions = [
  { label: '全部', value: '' },
  { label: '初级', value: 'easy' },
  { label: '中级', value: 'medium' },
  { label: '高级', value: 'hard' },
]

// ==================== 分页数据 ====================
const loading = ref(false)
const tableData = ref([])
const pagination = reactive({
  total: 0,
  pageNum: 1,
  pageSize: 10,
})

// ==================== 详情弹窗 ====================
const dialogVisible = ref(false)
const currentQuestionId = ref(null)

// ==================== 加载数据 ====================
async function fetchData() {
  loading.value = true
  try {
    const params = {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
    }
    if (filter.jobTitle.trim()) params.jobTitle = filter.jobTitle.trim()
    if (filter.difficulty) params.difficulty = filter.difficulty

    const result = await getQuestionPage(userId, params)
    tableData.value = result.list || []
    pagination.total = result.total
  } catch (err) {
    console.error('获取历史试题失败:', err)
    tableData.value = []
  } finally {
    loading.value = false
  }
}

// ==================== 事件处理 ====================
function handleSearch() {
  pagination.pageNum = 1
  fetchData()
}

function handleReset() {
  filter.jobTitle = ''
  filter.difficulty = ''
  handleSearch()
}

function handlePageChange(page) {
  pagination.pageNum = page
  fetchData()
}

function handleSizeChange(size) {
  pagination.pageSize = size
  pagination.pageNum = 1
  fetchData()
}

function handleRowClick(row) {
  currentQuestionId.value = row.id
  dialogVisible.value = true
}

function handleFavChanged({ questionId, favorited }) {
  // 收藏状态变化后，不做列表刷新（用户可在收藏页查看）
}

// ==================== 工具函数 ====================
function formatDifficulty(val) {
  const map = { easy: '初级', medium: '中级', hard: '高级' }
  return map[val] || val
}

function difficultyTagType(val) {
  const map = { easy: 'success', medium: 'warning', hard: 'danger' }
  return map[val] || ''
}

function formatType(val) {
  const map = {
    'multiple-choice': '选择题',
    'short-answer': '简答题',
    'coding': '编程题',
    'scenario': '场景题',
  }
  return map[val] || val
}

function typeTagType(val) {
  const map = {
    'multiple-choice': '',
    'short-answer': 'success',
    'coding': 'warning',
    'scenario': 'info',
  }
  return map[val] || ''
}

// ==================== 初始化 ====================
onMounted(() => {
  fetchData()
})
</script>

<template>
  <div class="history-page">
    <!-- 页面标题 -->
    <div class="page-header">
      <h2>📋 历史试题</h2>
      <span class="page-desc">查看所有通过 AI 生成的面试题</span>
    </div>

    <!-- 筛选栏 -->
    <el-card shadow="never" class="filter-card">
      <el-form :model="filter" inline @submit.prevent="handleSearch">
        <el-form-item label="岗位名称">
          <el-input
            v-model="filter.jobTitle"
            placeholder="按岗位模糊搜索"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="难度">
          <el-select
            v-model="filter.difficulty"
            style="width: 120px"
            @change="handleSearch"
          >
            <el-option
              v-for="item in difficultyOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">
            <el-icon><Search /></el-icon>
            搜索
          </el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 数据表格 -->
    <el-card shadow="never" class="table-card">
      <el-table
        :data="tableData"
        v-loading="loading"
        stripe
        highlight-current-row
        @row-click="handleRowClick"
        style="cursor: pointer"
      >
        <el-table-column type="index" label="#" width="60" align="center" />

        <el-table-column prop="jobTitle" label="岗位" min-width="140" show-overflow-tooltip />

        <el-table-column label="难度" width="90" align="center">
          <template #default="{ row }">
            <el-tag
              :type="difficultyTagType(row.difficulty)"
              size="small"
              effect="plain"
            >
              {{ formatDifficulty(row.difficulty) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="题型" width="100" align="center">
          <template #default="{ row }">
            <el-tag
              :type="typeTagType(row.questionType)"
              size="small"
              effect="plain"
            >
              {{ formatType(row.questionType) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column
          prop="title"
          label="题目标题"
          min-width="240"
          show-overflow-tooltip
        />

        <el-table-column label="标签" width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.tags" class="cell-tags">{{ row.tags }}</span>
            <span v-else class="cell-empty">-</span>
          </template>
        </el-table-column>

        <el-table-column label="生成时间" width="170" align="center">
          <template #default="{ row }">
            {{ row.createTime?.replace('T', ' ') || '-' }}
          </template>
        </el-table-column>
      </el-table>

      <!-- 空状态 -->
      <el-empty v-if="!loading && tableData.length === 0" description="暂无历史试题，去生成第一道吧" />

      <!-- 分页 -->
      <div v-if="pagination.total > 0" class="pagination-wrapper">
        <el-pagination
          v-model:current-page="pagination.pageNum"
          v-model:page-size="pagination.pageSize"
          :total="pagination.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 详情弹窗 -->
    <QuestionDetailDialog
      v-model="dialogVisible"
      :question-id="currentQuestionId"
      @favorite-changed="handleFavChanged"
    />
  </div>
</template>

<style scoped>
.history-page {
  max-width: 1100px;
  margin: 0 auto;
}

.page-header {
  margin-bottom: 20px;
}

.page-header h2 {
  font-size: 20px;
  font-weight: 600;
  color: #303133;
  margin: 0 0 4px;
}

.page-desc {
  font-size: 13px;
  color: #909399;
}

.filter-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.filter-card :deep(.el-form--inline .el-form-item) {
  margin-right: 16px;
}

.table-card {
  border-radius: 8px;
}

.table-card :deep(.el-table__row) {
  transition: background-color 0.2s;
}

.cell-tags {
  font-size: 12px;
  color: #606266;
}

.cell-empty {
  color: #c0c4cc;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  padding: 20px 0 4px;
}
</style>
