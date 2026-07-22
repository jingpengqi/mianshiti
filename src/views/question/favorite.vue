<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getFavoritePage, toggleFavorite } from '@/api/favorite'
import QuestionDetailDialog from '@/components/QuestionDetailDialog.vue'

// ==================== 用户 ID ====================
const userId = 1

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
    const result = await getFavoritePage(userId, {
      pageNum: pagination.pageNum,
      pageSize: pagination.pageSize,
    })
    tableData.value = result.list || []
    pagination.total = result.total
  } catch (err) {
    console.error('获取收藏列表失败:', err)
    tableData.value = []
  } finally {
    loading.value = false
  }
}

// ==================== 事件处理 ====================
function handlePageChange(page) {
  pagination.pageNum = page
  fetchData()
}

function handleSizeChange(size) {
  pagination.pageSize = size
  pagination.pageNum = 1
  fetchData()
}

/** 点击行查看详情 */
function handleRowClick(row) {
  currentQuestionId.value = row.questionId
  dialogVisible.value = true
}

/** 单行取消收藏 */
async function handleUnfavorite(row, event) {
  // 阻止行点击事件冒泡
  event.stopPropagation()

  try {
    await ElMessageBox.confirm('确定取消收藏该试题吗？', '取消收藏', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })

    await toggleFavorite(userId, row.questionId)
    ElMessage.success('已取消收藏')
    // 刷新列表
    fetchData()
  } catch (err) {
    // 用户取消对话框不做处理
    if (err !== 'cancel') {
      console.error('取消收藏失败:', err)
    }
  }
}

/** 详情弹窗中收藏状态变化后的回调 */
function handleFavChanged({ questionId, favorited }) {
  if (!favorited) {
    // 如果在弹窗中取消收藏，移除该行并刷新
    ElMessage.success('已取消收藏')
    fetchData()
  }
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

// ==================== 初始化 ====================
onMounted(() => {
  fetchData()
})
</script>

<template>
  <div class="favorite-page">
    <!-- 页面标题 -->
    <div class="page-header">
      <h2>⭐ 我的收藏</h2>
      <span class="page-desc">收藏的优质面试题，方便复习回顾</span>
    </div>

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

        <el-table-column
          prop="title"
          label="题目标题"
          min-width="260"
          show-overflow-tooltip
        />

        <el-table-column label="题型" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">
              {{ formatType(row.questionType) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column label="标签" width="160" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.tags" class="cell-tags">{{ row.tags }}</span>
            <span v-else class="cell-empty">-</span>
          </template>
        </el-table-column>

        <el-table-column label="收藏时间" width="170" align="center">
          <template #default="{ row }">
            {{ row.createTime?.replace('T', ' ') || '-' }}
          </template>
        </el-table-column>

        <!-- 操作列 -->
        <el-table-column label="操作" width="110" align="center" fixed="right">
          <template #default="{ row }">
            <el-button
              type="danger"
              size="small"
              plain
              @click="handleUnfavorite(row, $event)"
            >
              <el-icon><StarOff /></el-icon>
              取消收藏
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 空状态 -->
      <el-empty
        v-if="!loading && tableData.length === 0"
        description="暂无收藏试题，去生成页面收藏感兴趣的吧"
      >
        <template #image>
          <el-icon :size="60" style="color: #c0c4cc"><Star /></el-icon>
        </template>
      </el-empty>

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
.favorite-page {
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

.table-card {
  border-radius: 8px;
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
