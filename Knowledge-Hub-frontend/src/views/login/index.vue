<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { message } from 'ant-design-vue'
import type { FormInstance } from 'ant-design-vue'
import { useUserStore } from '@/stores'
import * as userApi from '@/api'
import type { AccountLoginRequest, EmailLoginRequest } from '@/types'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

onMounted(() => {
  if (route.query.autoFill === 'true' && route.query.account) {
    accountFormState.userAccount = route.query.account as string
    accountFormState.userPassword = route.query.password as string
  }
})

const activeTab = ref('account')
const loading = ref(false)
const sendCodeLoading = ref(false)
const countdown = ref(0)
let countdownTimer: ReturnType<typeof setInterval> | null = null

const accountFormRef = ref<FormInstance>()
const emailFormRef = ref<FormInstance>()

const accountFormState = reactive<AccountLoginRequest>({
  userAccount: '',
  userPassword: ''
})

const emailFormState = reactive<EmailLoginRequest>({
  email: '',
  code: ''
})

const accountRules = {
  userAccount: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 4, message: '账号至少4个字符', trigger: 'blur' }
  ],
  userPassword: [
    { required: true, message: '请输入密码', trigger: 'blur' }
  ]
}

const emailRules = {
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    { len: 6, message: '验证码为6位数字', trigger: 'blur' }
  ]
}

async function handleAccountLogin() {
  try {
    await accountFormRef.value?.validate()
  } catch {
    return
  }
  
  loading.value = true
  try {
    const res = await userApi.loginByAccount(accountFormState)
    userStore.handleLogin(res.data.data)
    message.success('登录成功')
    
    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '登录失败')
  } finally {
    loading.value = false
  }
}

async function handleEmailLogin() {
  try {
    await emailFormRef.value?.validate()
  } catch {
    return
  }
  
  loading.value = true
  try {
    const res = await userApi.loginByEmail(emailFormState)
    userStore.handleLogin(res.data.data)
    message.success('登录成功')
    
    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '登录失败')
  } finally {
    loading.value = false
  }
}

async function handleSendCode() {
  if (!emailFormState.email) {
    message.warning('请先输入邮箱')
    return
  }
  
  try {
    await emailFormRef.value?.validateFields(['email'])
  } catch {
    return
  }
  
  sendCodeLoading.value = true
  try {
    await userApi.sendCode({
      email: emailFormState.email,
      type: 'login'
    })
    message.success('验证码已发送，请查收邮件')
    
    countdown.value = 60
    countdownTimer = setInterval(() => {
      countdown.value--
      if (countdown.value <= 0 && countdownTimer) {
        clearInterval(countdownTimer)
        countdownTimer = null
      }
    }, 1000)
  } catch (error: unknown) {
    message.error(error instanceof Error ? error.message : '发送验证码失败')
  } finally {
    sendCodeLoading.value = false
  }
}

function goToRegister() {
  router.push('/register')
}

function goToForgotPassword() {
  router.push('/forgot-password')
}
</script>

<template>
  <div class="login-page">
    <div class="login-container">
      <div class="login-card">
        <div class="login-header">
          <div class="logo">
            <div class="logo-icon">知</div>
            <span class="logo-text">知学</span>
          </div>
          <h1 class="login-title">欢迎回来</h1>
          <p class="login-subtitle">登录到您的智能学习平台</p>
        </div>
        
        <a-tabs v-model:activeKey="activeTab" class="login-tabs" centered>
          <a-tab-pane key="account" tab="账号密码登录">
            <a-form
              ref="accountFormRef"
              :model="accountFormState"
              :rules="accountRules"
              layout="vertical"
              @finish="handleAccountLogin"
            >
              <a-form-item name="userAccount" label="账号">
                <a-input
                  v-model:value="accountFormState.userAccount"
                  placeholder="请输入账号"
                  size="large"
                  :maxlength="50"
                >
                  <template #prefix>
                    <UserOutlined style="color: #8A919C" />
                  </template>
                </a-input>
              </a-form-item>
              
              <a-form-item name="userPassword" label="密码">
                <a-input-password
                  v-model:value="accountFormState.userPassword"
                  placeholder="请输入密码"
                  size="large"
                  :maxlength="32"
                >
                  <template #prefix>
                    <LockOutlined style="color: #8A919C" />
                  </template>
                </a-input-password>
              </a-form-item>

              <div class="forgot-password-row">
                <a @click="goToForgotPassword" class="forgot-password-link">忘记密码？找回密码</a>
              </div>
              
              <a-form-item>
                <a-button
                  type="primary"
                  html-type="submit"
                  size="large"
                  block
                  :loading="loading"
                  class="login-btn"
                >
                  登录
                </a-button>
              </a-form-item>
            </a-form>
          </a-tab-pane>
          
          <a-tab-pane key="email" tab="邮箱验证码登录">
            <a-form
              ref="emailFormRef"
              :model="emailFormState"
              :rules="emailRules"
              layout="vertical"
              @finish="handleEmailLogin"
            >
              <a-form-item name="email" label="邮箱">
                <a-input
                  v-model:value="emailFormState.email"
                  placeholder="请输入邮箱"
                  size="large"
                  :maxlength="100"
                >
                  <template #prefix>
                    <MailOutlined style="color: #8A919C" />
                  </template>
                </a-input>
              </a-form-item>
              
              <a-form-item name="code" label="验证码">
                <div class="code-input-wrapper">
                  <a-input
                    v-model:value="emailFormState.code"
                    placeholder="请输入验证码"
                    size="large"
                    :maxlength="6"
                    style="flex: 1"
                  >
                    <template #prefix>
                      <SafetyOutlined style="color: #8A919C" />
                    </template>
                  </a-input>
                  <a-button
                    size="large"
                    :loading="sendCodeLoading"
                    :disabled="countdown > 0"
                    @click="handleSendCode"
                    class="send-code-btn"
                  >
                    {{ countdown > 0 ? `${countdown}s后重试` : '获取验证码' }}
                  </a-button>
                </div>
              </a-form-item>
              
              <a-form-item>
                <a-button
                  type="primary"
                  html-type="submit"
                  size="large"
                  block
                  :loading="loading"
                  class="login-btn"
                >
                  登录
                </a-button>
              </a-form-item>
            </a-form>
          </a-tab-pane>
        </a-tabs>
        
        <div class="login-footer">
          <span class="footer-text">还没有账号？</span>
          <a @click="goToRegister" class="register-link">立即注册</a>
        </div>
      </div>
      
      <div class="login-decoration">
        <div class="decoration-content">
          <h2>开启智能学习之旅</h2>
          <p>探索知识的海洋，让学习更高效</p>
          <div class="decoration-icons">
            <div class="icon-item">AI 智能</div>
            <div class="icon-item">个性化</div>
            <div class="icon-item">高效学习</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script lang="ts">
import { UserOutlined, LockOutlined, MailOutlined, SafetyOutlined } from '@ant-design/icons-vue'

export default {
  components: {
    UserOutlined,
    LockOutlined,
    MailOutlined,
    SafetyOutlined
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #f5f7fa 0%, #e4e8f0 100%);
  padding: 20px;
}

.login-container {
  display: flex;
  width: 100%;
  max-width: 960px;
  background: var(--color-bg-white);
  border-radius: 16px;
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  min-height: 560px;
}

.login-card {
  flex: 1;
  padding: 48px 40px;
}

.login-header {
  text-align: center;
  margin-bottom: 32px;
}

.logo {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 24px;
}

.logo-icon {
  width: 44px;
  height: 44px;
  background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-secondary) 100%);
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
  font-weight: 700;
  font-size: 22px;
}

.logo-text {
  font-size: 24px;
  font-weight: 700;
  color: var(--color-text-primary);
  letter-spacing: 4px;
}

.login-title {
  font-size: 28px;
  font-weight: 600;
  color: var(--color-text-primary);
  margin-bottom: 8px;
}

.login-subtitle {
  font-size: 14px;
  color: var(--color-text-secondary);
}

.login-tabs {
  margin-bottom: 24px;
}

.forgot-password-row {
  text-align: right;
  margin: -10px 0 16px;
}

.forgot-password-link {
  color: var(--color-primary);
  font-size: 14px;
  cursor: pointer;
}

.forgot-password-link:hover {
  text-decoration: underline;
}

.code-input-wrapper {
  display: flex;
  gap: 12px;
}

.send-code-btn {
  flex-shrink: 0;
  min-width: 120px;
  border-radius: var(--radius-md) !important;
}

.login-btn {
  height: 48px;
  font-size: 16px;
  font-weight: 500;
  border-radius: var(--radius-pill) !important;
  box-shadow: var(--shadow-primary);
}

.login-footer {
  text-align: center;
  margin-top: 24px;
}

.footer-text {
  color: var(--color-text-secondary);
}

.register-link {
  color: var(--color-primary);
  font-weight: 500;
  margin-left: 4px;
  cursor: pointer;
}

.register-link:hover {
  text-decoration: underline;
}

.login-decoration {
  flex: 1;
  background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-secondary) 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
  color: white;
}

.decoration-content {
  text-align: center;
}

.decoration-content h2 {
  font-size: 28px;
  font-weight: 600;
  margin-bottom: 12px;
}

.decoration-content p {
  font-size: 16px;
  opacity: 0.9;
  margin-bottom: 32px;
}

.decoration-icons {
  display: flex;
  gap: 16px;
  justify-content: center;
}

.icon-item {
  padding: 8px 20px;
  background: rgba(255, 255, 255, 0.2);
  border-radius: 20px;
  font-size: 14px;
  font-weight: 500;
}

@media (max-width: 768px) {
  .login-decoration {
    display: none;
  }
  
  .login-card {
    padding: 32px 24px;
  }
}
</style>
