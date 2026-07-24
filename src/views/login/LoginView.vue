<script setup>
import { reactive, ref } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { User, Lock, Key } from '@element-plus/icons-vue'
import { login } from '@/api/auth'
import { useUserStore } from '@/store/user'
import { setUserInfo } from '@/utils/storage'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

// 表单数据
const form = reactive({
  username: '',
  password: '',
})

// 表单校验规则
const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

const formRef = ref(null)
const loading = ref(false)
const errorMsg = ref('')

/**
 * 登录提交
 */
async function handleLogin() {
  // 清除上次错误提示
  errorMsg.value = ''

  // 表单校验
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true

  try {
    const res = await login({
      username: form.username,
      password: form.password,
    })

    // 登录成功 —— res 是后端 Result.data（axios 响应拦截器已解包）
    const { token, userInfo } = res

    // 保存登录态
    userStore.login(token, userInfo)
    setUserInfo(userInfo)

    // 跳转：优先跳转登录前页面，默认去生成页
    const redirect = route.query.redirect || '/generate'
    router.replace(redirect)
  } catch (err) {
    // 登录失败 —— 后端返回的业务错误已在 axios 拦截器中弹 toast
    // 同时在表单上展示提示
    errorMsg.value = err?.message || '登录失败，请重试'
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-container">
    <div class="login-card">
      <!-- 顶部品牌区域 -->
      <div class="login-header">
        <div class="logo-wrapper">
          <span class="logo-icon">🤖</span>
        </div>
        <h1 class="login-title">AI面试题生成平台</h1>
        <p class="login-subtitle">智能生成面试题，高效准备技术面试</p>
      </div>

      <!-- 表单区域 -->
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        class="login-form"
        @keyup.enter="handleLogin"
      >
        <!-- 全局错误提示 -->
        <transition name="el-fade-in-linear">
          <div v-if="errorMsg" class="error-banner">
            <el-icon style="margin-right: 4px"><WarningFilled /></el-icon>
            {{ errorMsg }}
          </div>
        </transition>

        <!-- 账号 -->
        <el-form-item prop="username">
          <el-input
            v-model="form.username"
            placeholder="请输入账号"
            :prefix-icon="User"
            size="large"
            clearable
            maxlength="50"
          />
        </el-form-item>

        <!-- 密码 -->
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            :prefix-icon="Lock"
            size="large"
            show-password
            clearable
            maxlength="100"
          />
        </el-form-item>

        <!-- 登录按钮 -->
        <el-form-item>
          <el-button
            type="primary"
            size="large"
            class="login-btn"
            :loading="loading"
            @click="handleLogin"
          >
            {{ loading ? '登录中...' : '登 录' }}
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 底部提示 -->
      <div class="login-footer">
        <el-icon style="margin-right: 4px; color: #909399"><Key /></el-icon>
        <span>默认账号: admin / 密码: 123456</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-container {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 100vh;
  background: linear-gradient(135deg, #304156 0%, #1f2d3d 50%, #304156 100%);
  padding: 20px;
}

.login-card {
  width: 420px;
  max-width: 100%;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 8px 40px rgba(0, 0, 0, 0.2);
  padding: 40px;
  animation: fadeInUp 0.5s ease;
}

@keyframes fadeInUp {
  from {
    opacity: 0;
    transform: translateY(20px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* ========== 头部 ========== */

.login-header {
  text-align: center;
  margin-bottom: 32px;
}

.logo-wrapper {
  display: inline-flex;
  justify-content: center;
  align-items: center;
  width: 64px;
  height: 64px;
  border-radius: 16px;
  background: linear-gradient(135deg, #409eff, #337ecc);
  margin-bottom: 16px;
}

.logo-icon {
  font-size: 32px;
  line-height: 1;
}

.login-title {
  font-size: 24px;
  font-weight: 600;
  color: #303133;
  margin: 0 0 8px 0;
}

.login-subtitle {
  font-size: 14px;
  color: #909399;
  margin: 0;
}

/* ========== 表单 ========== */

.login-form {
  margin-bottom: 16px;
}

.login-form :deep(.el-input__wrapper) {
  border-radius: 8px;
  padding: 4px 12px;
}

.login-form :deep(.el-input__prefix-inner) {
  margin-right: 8px;
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 16px;
  letter-spacing: 2px;
  border-radius: 8px;
}

/* ========== 错误提示 ========== */

.error-banner {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 10px 16px;
  margin-bottom: 16px;
  background-color: #fef0f0;
  border: 1px solid #fde2e2;
  border-radius: 8px;
  color: #f56c6c;
  font-size: 13px;
  line-height: 1.4;
}

/* ========== 底部 ========== */

.login-footer {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  color: #c0c4cc;
  padding-top: 16px;
  border-top: 1px solid #f0f0f0;
}
</style>
